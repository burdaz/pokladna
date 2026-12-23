package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** Odstup 2 h od odchodu z aplikace (připomínka, docs/52 kap. 4.2, Q7 A). */
internal val ODSTUP_PRIPOMINKY: Duration = 2.hours

/** „Lhůta končí“ = nejstarší čekající tržba + 40 h (8 h před hranicí 48 h, docs/52 Q7 A). */
internal val ODSTUP_LHUTY: Duration = 40.hours

/** Naplánovaný plán pozadí se při `naplanuj(p, d)` se zkrácenou prodlevou doplní ještě o zpracování se sítí. */
private val PRAH_ZPRACOVANI_SIT: Duration = 60.seconds

/**
 * [PlanovacPozadi] nad `BGTaskScheduler` a místními oznámeními (docs/52 kap. 4.3). Plánuje **jen pro prostředí
 * z [povolene]** (jediná PLNY DB, a jen když ji platforma smí otevřít; v release s `produkcePovolena = false` je
 * množina prázdná a nic se neplánuje – E8). Žádná metoda nehází.
 *
 * Oznámení jsou jen v PRODUKCI (v PG nic) a nenesou částky ani čísla.
 */
@Suppress("TooManyFunctions") // rozhraní PlanovacPozadi (5) + pomocné metody odchodu, dávky a znovuplánování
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

    override fun naplanuj(p: EetEnvironment, nejdrive: Duration) {
        if (p !in povolene) return
        val zaS = nejdrive.inWholeSeconds.coerceAtLeast(0)
        bezpecne("naplanuj") {
            ulohy.odesli(DruhUlohy.OBNOVA, zaS)
            if (nejdrive <= PRAH_ZPRACOVANI_SIT) ulohy.odesli(DruhUlohy.ZPRACOVANI, zaS)
        }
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
        if (nove) bezpecne("R7") { oznameni.naplanuj(p, DruhOznameni.R7, casS - tedS()) }
    }

    override fun zrusUpozorneni(p: EetEnvironment) {
        if (!jeProdukce(p)) return
        zamek.pod { posledniR7.remove(p) }
        bezpecne("zrus") { DruhOznameni.entries.forEach { oznameni.zrus(p, it) } }
    }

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
     * Úloha na pozadí DB neotevřela (sonda `false`, `NedostupnaDoOdemceni`, `ChybaIo`): iOS požadavek spotřeboval a
     * `core` bez otevřené DB nic nenaplánuje, proto se obě úlohy zadají znovu (docs/52 kap. 4.5, K1).
     */
    fun znovuPoNeotevreni(p: EetEnvironment) {
        if (p !in povolene) return
        val zaS = ODSTUP_ZNOVU_PO_NEOTEVRENI.inWholeSeconds
        bezpecne("znovuPoNeotevreni") {
            ulohy.odesli(DruhUlohy.OBNOVA, zaS)
            ulohy.odesli(DruhUlohy.ZPRACOVANI, zaS)
        }
    }

    /**
     * Po dávce a při odchodu z aplikace (P8, K2): bez čekajících tržeb `CEKA` se připomínky zruší (i po restartu
     * procesu); jinak se „lhůta končí“ přepočítá z nejstarší `dat_trzby` mezi všemi `CEKA` (i blokovanými) + 40 h,
     * v minulosti → hned. Jen PRODUKCE.
     */
    fun poDavce(p: EetEnvironment, stav: StavFronty) {
        if (!jeProdukce(p)) return
        val nejstarsi = stav.nejstarsiCeka
        bezpecne("poDavce") {
            if (nejstarsi == null) {
                oznameni.zrus(p, DruhOznameni.PRIPOMINKA)
                oznameni.zrus(p, DruhOznameni.LHUTA)
            } else {
                val zaS = (nejstarsi + ODSTUP_LHUTY.inWholeSeconds - tedS()).coerceAtLeast(0)
                oznameni.naplanuj(p, DruhOznameni.LHUTA, zaS)
            }
        }
    }

    /** Odchod z aplikace: připomínka za 2 h jen pro tržby `CEKA` bez blokace, pak přepočet „lhůta končí“. */
    fun priOdchodu(p: EetEnvironment, stav: StavFronty) {
        if (!jeProdukce(p)) return
        bezpecne("priOdchodu") {
            if (stav.cekajici > 0 && stav.blokace.isEmpty()) {
                oznameni.naplanuj(p, DruhOznameni.PRIPOMINKA, ODSTUP_PRIPOMINKY.inWholeSeconds)
            } else {
                oznameni.zrus(p, DruhOznameni.PRIPOMINKA)
            }
        }
        poDavce(p, stav)
    }

    /** Návrat do popředí: připomínka „otevřete Pokladnu“ už nedává smysl. */
    fun priNavratu(p: EetEnvironment) {
        if (!jeProdukce(p)) return
        bezpecne("priNavratu") { oznameni.zrus(p, DruhOznameni.PRIPOMINKA) }
    }

    private fun jeProdukce(p: EetEnvironment) = p == EetEnvironment.PRODUKCE && p in povolene

    @Suppress("TooGenericExceptionCaught") // plánovač nikdy nehází; log jen typ chyby
    private inline fun bezpecne(co: String, blok: () -> Unit) {
        try {
            blok()
        } catch (e: Exception) {
            logger?.w(tag = TAG_POZADI) { "bgplan.$co: ${e::class.simpleName}" }
        }
    }
}
