package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** Odstup 2 h od odchodu z aplikace (připomínka, docs/52 kap. 4.2, Q7 A). */
internal val ODSTUP_PRIPOMINKY: Duration = 2.hours

/** „Lhůta končí“ = nejstarší čekající tržba + 40 h (8 h před hranicí 48 h, docs/52 Q7 A). */
internal val ODSTUP_LHUTY: Duration = 40.hours

/** Hranice § 20 (48 h): po ní text „lhůta brzy vyprší“ neplatí a „lhůta končí“ se už nezadává (O7; R7 zůstává). */
internal val HRANICE_LHUTY: Duration = 48.hours

/** Naplánovaný plán pozadí se při `naplanuj(p, d)` se zkrácenou prodlevou doplní ještě o zpracování se sítí. */
private val PRAH_ZPRACOVANI_SIT: Duration = 60.seconds

/** Výzva k aktualizaci termín nemá: stálá hodnota, aby se čekající ani doručené oznámení nezadalo podruhé. */
internal const val TERMIN_AKTUALIZACE = 0L

/** Nejdelší čekání na zadání oznámení před dokončením úlohy na pozadí (O1). */
internal val STROP_OZNAMENI: Duration = 3.seconds

/**
 * Časovače `core`, které běží jen v procesu (`PrepocetStavu`): automatický pokus N14 při samotné blokaci `PODPIS`
 * a konec backoffu tržby bez blokace (docs/52 kap. 4.5, O2). Vrací dobu do nejbližšího z nich v budoucnu, jinak
 * `null` (prošlý termín vyřeší dávka sama; před prvním přepočtem se nic neví).
 */
internal fun casovacJadra(stav: StavFronty, tedS: Long): Duration? {
    if (!stav.prepocteno) return null
    val n14 = stav.podpisAutomatPo?.takeIf { stav.blokace == setOf(Blokace.PODPIS) && it > tedS }
    val backoff = stav.konecBackoffuTrzeb?.takeIf { stav.blokace.isEmpty() && it > tedS }
    return listOfNotNull(n14, backoff).minOrNull()?.let { (it - tedS).seconds }
}

/**
 * [PlanovacPozadi] nad `BGTaskScheduler` a místními oznámeními (docs/52 kap. 4.3). Plánuje **jen pro prostředí
 * z [povolene]** (jediná PLNY DB, a jen když ji platforma smí otevřít; s prázdnou množinou se nic
 * neplánuje – E8). Žádná metoda nehází.
 *
 * Oznámení jsou jen v PRODUKCI (v PG nic) a nenesou částky ani čísla.
 */
@Suppress("TooManyFunctions") // rozhraní PlanovacPozadi (6) + pomocné metody odchodu, dávky a znovuplánování
internal class PlanovacBgTask(
    private val ulohy: PlanovacUlohIos,
    private val oznameni: OznameniEvidenceIos,
    val povolene: Set<EetEnvironment>,
    private val tedS: () -> Long,
    private val ceka: (EetEnvironment) -> Boolean,
    private val logger: Logger?,
) : PlanovacPozadi {
    private val zamek = ZamekIos()
    private val posledniR7 = HashMap<EetEnvironment, Long>()
    private val posledniLhuta = HashMap<EetEnvironment, Long>()

    /** Prostředí, kde se má výzva k aktualizaci zadat znovu při nejbližším odchodu z aplikace. */
    private val vyzvaPriOdchodu = HashSet<EetEnvironment>()

    /** Poslední zadání úlohy: (čas zadání, termín) v s od epochy – pro [naplanujNejvyse] (O9). */
    private val naposledy = HashMap<DruhUlohy, Pair<Long, Long>>()

    /** Čas plánovače (s od epochy): začátek dávky pro [poDavceNaPozadi]. */
    fun ted(): Long = tedS()

    override fun naplanuj(p: EetEnvironment, nejdrive: Duration) {
        if (p !in povolene) return
        val zaS = nejdrive.inWholeSeconds.coerceAtLeast(0)
        bezpecne("naplanuj") {
            odesli(DruhUlohy.OBNOVA, zaS)
            if (nejdrive <= PRAH_ZPRACOVANI_SIT) odesli(DruhUlohy.ZPRACOVANI, zaS)
        }
    }

    /**
     * Plán nejvýš za [nejdrive] (po dávce na pozadí): druh úlohy, pro který `core` nebo jiný plán od [zacatekS]
     * zadal kratší (nebo stejný) termín, se nepřepíše (obdoba Android `naplanujNejvyse`, O9). `BGTaskScheduler`
     * nahrazuje čekající požadavek téhož identifikátoru, takže by delší plán kratší zrušil.
     */
    fun naplanujNejvyse(p: EetEnvironment, nejdrive: Duration, zacatekS: Long) =
        nejvyse(p, nejdrive, zacatekS, "naplanujNejvyse", obaDruhy = false)

    /**
     * Výjimka po dávce (O4): obě úlohy za [ODSTUP_ZNOVU_PO_NEOTEVRENI] jako [znovuPoNeotevreni], ale druh, pro který
     * `core` během dávky (od [zacatekS]) zadal kratší nebo stejný termín, se nepřepíše (O9).
     */
    fun znovuPoVyjimce(p: EetEnvironment, zacatekS: Long) =
        nejvyse(p, ODSTUP_ZNOVU_PO_NEOTEVRENI, zacatekS, "znovuPoVyjimce", obaDruhy = true)

    private fun nejvyse(p: EetEnvironment, nejdrive: Duration, zacatekS: Long, co: String, obaDruhy: Boolean) {
        if (p !in povolene) return
        val zaS = nejdrive.inWholeSeconds.coerceAtLeast(0)
        val termin = tedS() + zaS
        bezpecne(co) {
            for (druh in DruhUlohy.entries) {
                if (!obaDruhy && druh == DruhUlohy.ZPRACOVANI && nejdrive > PRAH_ZPRACOVANI_SIT) continue
                val kratsi = zamek.pod { naposledy[druh] }?.let { (zadano, t) -> zadano >= zacatekS && t <= termin }
                if (kratsi != true) odesli(druh, zaS)
            }
        }
    }

    private fun odesli(druh: DruhUlohy, zaS: Long) {
        val ted = tedS()
        zamek.pod { naposledy[druh] = ted to ted + zaS }
        ulohy.odesli(druh, zaS)
    }

    override fun naplanujUpozorneni(p: EetEnvironment, casS: Long) {
        if (!jeProdukce(p)) return
        val nove = zamek.pod {
            if (posledniR7[p] == casS) {
                false
            } else {
                posledniR7[p] = casS
                true
            }
        }
        if (nove) bezpecne("R7") { oznameni.naplanuj(p, DruhOznameni.R7, casS - tedS(), casS) }
    }

    override fun zrusUpozorneni(p: EetEnvironment) {
        if (!jeProdukce(p)) return
        // zařazení pod zámkem (neblokuje): odchod z aplikace nesmí R7 zadat až za tímto zrušením
        zamek.pod {
            posledniR7.remove(p)
            posledniLhuta.remove(p)
            // výzvu k aktualizaci řídí jen vyzvaAktualizace
            bezpecne("zrus") { (DruhOznameni.entries - DruhOznameni.AKTUALIZACE).forEach { oznameni.zrus(p, it) } }
        }
    }

    /**
     * Výzva k aktualizaci (docs/49 kap. 13), jen PRODUKCE. V popředí ji systém nezobrazí (tam je pruh), proto se
     * zadá ještě jednou při nejbližším odchodu z aplikace ([priOdchodu]).
     */
    override fun vyzvaAktualizace(p: EetEnvironment, plati: Boolean) {
        if (!jeProdukce(p)) return
        zamek.pod { if (plati) vyzvaPriOdchodu.add(p) else vyzvaPriOdchodu.remove(p) }
        bezpecne("vyzvaAktualizace") {
            if (plati) zadejVyzvu(p) else oznameni.zrus(p, DruhOznameni.AKTUALIZACE)
        }
    }

    private fun zadejVyzvu(p: EetEnvironment) = oznameni.naplanuj(p, DruhOznameni.AKTUALIZACE, 0, TERMIN_AKTUALIZACE)

    /** Jen start procesu a jen při čekajících tržbách; při startu DB ještě není otevřená, takže zpravidla nic. */
    override fun poStartu(povolene: Set<PovolenaDb>) {
        for (db in povolene) {
            if (db.rezim == RezimDb.PLNY && db.prostredi in this.povolene && ceka(db.prostredi)) {
                naplanuj(db.prostredi, ODSTUP_ZNOVU_PO_NEOTEVRENI)
            }
        }
    }

    /** iOS: obnovení sítě řeší `SitIos` v popředí. */
    override fun poObnoveSite(p: EetEnvironment) = Unit

    /**
     * Úloha na pozadí DB neotevřela (sonda `false`, `NedostupnaDoOdemceni`, `ChybaIo`, vypršení před dávkou,
     * výjimka): iOS požadavek spotřeboval a `core` bez otevřené DB nic nenaplánuje, proto se obě úlohy zadají znovu
     * (docs/52 kap. 4.5, K1, O3, O4).
     */
    fun znovuPoNeotevreni(p: EetEnvironment) {
        if (p !in povolene) return
        val zaS = ODSTUP_ZNOVU_PO_NEOTEVRENI.inWholeSeconds
        bezpecne("znovuPoNeotevreni") {
            odesli(DruhUlohy.OBNOVA, zaS)
            odesli(DruhUlohy.ZPRACOVANI, zaS)
        }
    }

    /**
     * Po dávce na pozadí (obsluha úlohy [vysledek], odchod z aplikace bez něj): další průchod nejvýš za
     * nejbližší z plánu po výsledku (`Limit`, `Chyba`) a z [casovacJadra] (N14, konec backoffu tržby; O2), bez
     * přepsání kratšího plánu od [zacatekS] (O9); pak oznámení podle [stav] ([poDavce]).
     */
    fun poDavceNaPozadi(p: EetEnvironment, vysledek: VysledekDavky?, stav: StavFronty, zacatekS: Long) {
        val plan = listOfNotNull(vysledek?.let(::planPoDavce), casovacJadra(stav, tedS())).minOrNull()
        plan?.let { naplanujNejvyse(p, it, zacatekS) }
        poDavce(p, stav)
    }

    /**
     * Oznámení po dávce (P8, K2, K-D2): [stav] musí být **přepočtený po dávce** (`aktualniStav`); bez přepočtu
     * (`prepocteno = false`) se nic neruší ani neplánuje (O1). Bez čekajících tržeb `CEKA` se připomínky zruší (i po
     * restartu procesu); s blokací se zruší připomínka 2 h („až budete mít signál“ nepomůže). „Lhůta končí“ viz
     * [lhuta]. Jen PRODUKCE.
     */
    fun poDavce(p: EetEnvironment, stav: StavFronty) {
        if (!jeProdukce(p) || !stav.prepocteno) return
        bezpecne("poDavce") {
            if (stav.nejstarsiCeka == null || stav.blokace.isNotEmpty()) oznameni.zrus(p, DruhOznameni.PRIPOMINKA)
        }
        lhuta(p, stav)
    }

    /**
     * Odchod z aplikace: připomínka za 2 h jen pro tržby `CEKA` bez blokace, pak R7 a „lhůta končí“. Oba **budoucí**
     * termíny se zadají znovu i při nezměněném čase: bez oprávnění je systém zahodil a obsluha ho mohla povolit až teď
     * (platný termín se nezdvojí, viz [OznameniEvidenceIos.naplanuj]). Prošlé ne, opakovaly by se při každém odchodu.
     */
    fun priOdchodu(p: EetEnvironment, stav: StavFronty) {
        if (!jeProdukce(p) || !stav.prepocteno) return
        bezpecne("priOdchodu") {
            if (stav.cekajici > 0 && stav.blokace.isEmpty()) {
                val zaS = ODSTUP_PRIPOMINKY.inWholeSeconds
                oznameni.naplanuj(p, DruhOznameni.PRIPOMINKA, zaS, tedS() + zaS)
            } else {
                oznameni.zrus(p, DruhOznameni.PRIPOMINKA)
            }
        }
        if (zamek.pod { vyzvaPriOdchodu.remove(p) }) bezpecne("vyzvaPriOdchodu") { zadejVyzvu(p) }
        val ted = tedS()
        zamek.pod {
            val casS = posledniR7[p]
            if (casS != null && casS > ted) {
                bezpecne("R7.znovu") { oznameni.naplanuj(p, DruhOznameni.R7, casS - ted, casS) }
            }
        }
        lhuta(p, stav, znovu = true)
    }

    /**
     * „Lhůta končí“ (K2, O7): termín = nejstarší `dat_trzby` mezi všemi `CEKA` (i blokovanými) + 40 h, v minulosti
     * → hned; **jen do hranice 48 h** (po ní text neplatí, R7 zůstává). Stejný termín se znovu nezadává (v paměti
     * i podle čekajících a doručených oznámení, [OznameniEvidenceIos.naplanuj]). Bez čekajících se zruší.
     * [znovu] = budoucí termín zadat i podruhé ([priOdchodu]).
     */
    private fun lhuta(p: EetEnvironment, stav: StavFronty, znovu: Boolean = false) {
        val nejstarsi = stav.nejstarsiCeka
        if (nejstarsi == null) {
            zamek.pod { posledniLhuta.remove(p) }
            bezpecne("lhuta.zrus") { oznameni.zrus(p, DruhOznameni.LHUTA) }
            return
        }
        val ted = tedS()
        if (ted >= nejstarsi + HRANICE_LHUTY.inWholeSeconds) return
        val termin = nejstarsi + ODSTUP_LHUTY.inWholeSeconds
        val nove = zamek.pod { (posledniLhuta.put(p, termin) != termin) }
        val zaS = (termin - ted).coerceAtLeast(0)
        if (nove || (znovu && zaS > 0)) bezpecne("lhuta") { oznameni.naplanuj(p, DruhOznameni.LHUTA, zaS, termin) }
    }

    /** Návrat do popředí: připomínka „otevřete Pokladnu“ už nedává smysl. */
    fun priNavratu(p: EetEnvironment) {
        if (!jeProdukce(p)) return
        bezpecne("priNavratu") { oznameni.zrus(p, DruhOznameni.PRIPOMINKA) }
    }

    /** Plánuje se pro [p] nějaké oznámení (jen PRODUKCE)? */
    fun oznamuje(p: EetEnvironment): Boolean = jeProdukce(p)

    /** Počká nejvýš [STROP_OZNAMENI], až se zadaná oznámení provedou (před dokončením úlohy na pozadí, O1). */
    suspend fun pockejNaOznameni() {
        try {
            withTimeoutOrNull(STROP_OZNAMENI) { oznameni.pockejNaZadane() }
                ?: logger?.w(tag = TAG_POZADI) { "bgplan.oznameni: nedokončeno do stropu" }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "bgplan.oznameni: ${e::class.simpleName}" }
        }
    }

    private fun jeProdukce(p: EetEnvironment) = p == EetEnvironment.PRODUKCE && p in povolene

    /** Po dávce se v [p] čeká na zadání oznámení ([pockejNaOznameni]): do rozpočtu dávky se musí vejít. */
    fun cekaNaOznameni(p: EetEnvironment): Boolean = jeProdukce(p)

    @Suppress("TooGenericExceptionCaught") // plánovač nikdy nehází; log jen typ chyby
    private inline fun bezpecne(co: String, blok: () -> Unit) {
        try {
            blok()
        } catch (e: Exception) {
            logger?.w(tag = TAG_POZADI) { "bgplan.$co: ${e::class.simpleName}" }
        }
    }
}
