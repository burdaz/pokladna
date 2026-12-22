package cz.ok3nko.pokladna.core.zarizeni

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.PripravaObnovy
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje

/**
 * Stav značky instalace po kroku 7 (docs/24 kap. 2.3, 7.1).
 * - [ZAPSANA]: značka odpovídá instalaci (nebo se v PG zapsat nepodařilo a nic neblokuje – viz [CEKA_NEBLOKUJE]);
 * - [CEKA_NEBLOKUJE]: ř. 9 (a PG) – zápis selhal, jen se opakuje;
 * - [CEKA_BLOKUJE]: ř. 7/8 (první konfigurace stojí), po vyřešení rozhodnutí a u potlačení – prodej stojí;
 * - [NEZJISTENO]: detekce přeskočena (ř. 2, 11) nebo trvá rozhodnutí – značka se **nezapisuje**
 *   (zápis by obešel detekci klonu); neblokuje sám o sobě (rozhodnutí ano, K5 po > 72 h).
 */
internal enum class StavZnacky { ZAPSANA, CEKA_NEBLOKUJE, CEKA_BLOKUJE, NEZJISTENO }

/**
 * Výsledek kroku 7 (docs/24 kap. 2.3).
 *
 * @param trezorNedostupny kód první nedostupné operace čtení trezoru (značka, alias, stavy); `null` = dostupný
 * @param uplny `false` = některé čtení trezoru selhalo; instance z registru krok 7 zopakuje (kap. 8)
 * @param dlouhodobe [K5 A]: čtení trezoru selhává > 72 h (≥ 4 záznamy téhož detailu za 96 h)
 * @param k5BlokujeCteni [K5 A]: [dlouhodobe], evidence neprázdná a kód není známý přechodný → prodej stojí
 * @param znackaDlouhodobe [K5 A]: zápis značky selhává > 72 h a evidence je neprázdná → prodej stojí
 * @param auditZnacky audit při opakovaném zápisu čekající značky (ř. 8, 9, potlačení); `null` = bez auditu
 * @param vyreseno značka čeká po vyřešení rozhodnutí v běžícím procesu (potvrzení, PR 5 „nové Z“)
 */
internal class VysledekKroku7(
    val rozhodnuti: RozhodnutiZarizeni?,
    val trezorNedostupny: Int?,
    val znacka: StavZnacky,
    val uplny: Boolean,
    val dlouhodobe: Boolean = false,
    val k5BlokujeCteni: Boolean = false,
    val znackaDlouhodobe: Boolean = false,
    val auditZnacky: DuvodObnovy? = null,
    val vyreseno: Boolean = false,
) {
    /** [K5 A]: prodej stojí (fronta běží). */
    val k5Blokuje: Boolean get() = k5BlokujeCteni || znackaDlouhodobe

    /**
     * Stav po vyřešení rozhodnutí (potvrzení, potlačení `CIZI_ZNACKA`): opakování z registru jen zapíše značku
     * a celou detekci nepřepočítává (op 2). U ř. 7–9 se po neúplném běhu opakuje celý krok 7.
     */
    val poVyreseni: Boolean get() = vyreseno || auditZnacky == DuvodObnovy.PO_ROZHODNUTI

    /**
     * Kopie bez příznaků čtení trezoru (po opravě vadného souboru, docs/32 kap. 3.4): bez K5 ze čtení a bez kódu
     * nedostupnosti. [uplny] zůstává – po zapsání čekající značky se celý krok 7 zopakuje. Volat jen při
     * `trezorNedostupny == KOD_TREZOR_VADNY`; chyby čtení jiného původu (značka, alias) se tím nesmí zahodit.
     */
    fun bezCteniTrezoru() = VysledekKroku7(
        rozhodnuti, null, znacka, uplny = uplny, dlouhodobe = false, k5BlokujeCteni = false,
        znackaDlouhodobe = znackaDlouhodobe, auditZnacky = auditZnacky, vyreseno = vyreseno,
    )

    /** Kopie po vyřešení rozhodnutí: bez rozhodnutí, s novým stavem značky (příznaky čtení zůstanou). */
    fun sZnackou(stav: StavZnacky, audit: DuvodObnovy?) = VysledekKroku7(
        null, trezorNedostupny, stav, uplny, dlouhodobe, k5BlokujeCteni, znackaDlouhodobe, audit, vyreseno = true,
    )

    override fun toString() = "VysledekKroku7($rozhodnuti, trezor=$trezorNedostupny, $znacka, uplny=$uplny, " +
        "dlouhodobe=$dlouhodobe, k5=$k5Blokuje)"

    companion object {
        val PLAYGROUND_OK = VysledekKroku7(null, null, StavZnacky.ZAPSANA, uplny = true)
    }
}

/** Úzká fasáda nad DB pro detekci (docs/24 kap. 2.3, bz N6): jen čtení kap. 2.4. */
internal interface ZdrojDetekce {
    fun instalace(): String
    fun evidencePrazdna(): Boolean
    fun cisloZarizeni(): Int?
    fun aktivniAlias(): String?
    fun radyOd(rok: Int): List<Triple<Int, Int, Long>>
    fun nevyresenyKlon(): Boolean
    fun potlaceno(situace: String): Boolean

    /** Čeká volba Z po obnově ze zálohy (`nastaveni` `obnova.ceka_volba`, docs/43 kap. 2.4). */
    fun obnovaCeka(): Boolean = false

    /** Poslední rok smazaný ročním mazáním (docs/48 kap. 6); `null` = nemazalo se. */
    fun smazanyRok(): Int? = null
}

/** [ZdrojDetekce] nad [PokladnaDb]; čtení přes [BranaDb.hlidej] (CORRUPT → poškození). */
internal class ZdrojDetekceDb(private val db: PokladnaDb, private val brana: BranaDb) : ZdrojDetekce {
    override fun instalace(): String = brana.hlidej { db.dbInfoQueries.nacist().executeAsOne().instalace }
    override fun evidencePrazdna(): Boolean = brana.hlidej { db.ciselnaRadaQueries.evidencePrazdna().executeAsOne() }
    override fun cisloZarizeni(): Int? =
        brana.hlidej { db.konfiguraceQueries.cisloZarizeni().executeAsOneOrNull()?.toInt() }
    override fun aktivniAlias(): String? = brana.hlidej { db.certifikatQueries.aktivni().executeAsOneOrNull()?.alias }
    override fun radyOd(rok: Int): List<Triple<Int, Int, Long>> = brana.hlidej {
        db.ciselnaRadaQueries.radyOd(rok.toLong()).executeAsList()
            .map { Triple(it.rok.toInt(), it.zarizeni.toInt(), it.posledni) }
    }
    override fun nevyresenyKlon(): Boolean = brana.hlidej { db.udalostQueries.nevyresenyKlon().executeAsOne() }
    override fun potlaceno(situace: String): Boolean =
        brana.hlidej { db.udalostQueries.rozhodnutiSituace(Situace.prefix(situace)).executeAsOne() > 0 }

    override fun obnovaCeka(): Boolean =
        brana.hlidej { db.konfiguraceQueries.nastaveni(PripravaObnovy.KLIC_CEKA_VOLBA).executeAsOneOrNull() != null }

    override fun smazanyRok(): Int? = brana.hlidej { db.udalostQueries.smazanyRok().executeAsOne().rok?.toInt() }
}

/** `situace` rozhodnutí [DuvodRozhodnuti.OBNOVA]: konstantní, rozhodnutí nezávisí na žádném vstupu detekce. */
internal const val SITUACE_OBNOVA = "0000000000000000"

/**
 * Krok 7 otevření (docs/24 kap. 3): detekce klonu instalace a restartu řady. Zjistí jen důvod a `situace`;
 * **nikdy** nemění data evidence, `pokladna`, `db_info` ani stav řady v trezoru. Do `udalost` zapisuje jen
 * `TREZOR_*` a [K2 A] `KLON_INSTALACE(zjisteno)`. Odložené DB jen vypíše (nikdy neotevře, bz S3).
 * Zápisy přímo přes [ZapisDb.zapisovaTransakce] (volá se pod zámkem záznamu, resp. na `zapis.dispatcher`).
 * Logy jen důvod, kód a `simpleName` (bz N1).
 */
internal class KrokZarizeni(
    private val prostredi: EetEnvironment,
    private val trezor: BezpecnyTrezor,
    private val odkladani: Odkladani,
    private val zdroj: ZdrojDetekce,
    private val zapis: ZapisDb,
    private val ted: () -> Long,
    private val jeIos: Boolean,
    private val log: Logger?,
) {
    private val chyby = mutableListOf<Pair<OperaceTrezoru, Int>>()

    /**
     * PLAYGROUND (Z = 0, po obnově se nevolí: příznak `obnova.ceka_volba` se smaže při otevření) a obnova ze zálohy v
     * PRODUKCI (vyhodnocuje se jako první, před značkou i trezorem: vždy nové Z, docs/43 kap. 2.4) mají vlastní
     * výsledek; jinak `null` a běží běžná detekce.
     */
    private fun predDetekci(znacka: Trezor<String>): VysledekKroku7? {
        if (prostredi == EetEnvironment.PLAYGROUND) {
            if (zdroj.obnovaCeka()) {
                zapis.zapisovaTransakce { konfiguraceQueries.smazatNastaveni(PripravaObnovy.KLIC_CEKA_VOLBA) }
            }
            return playground(znacka)
        }
        chyby.clear()
        return if (zdroj.obnovaCeka()) obnova(ted()) else null
    }

    fun proved(znacka: Trezor<String>, zalozeno: Boolean): VysledekKroku7 {
        predDetekci(znacka)?.let { return it }
        val inst = zdroj.instalace()
        val ted = ted()
        val rok = rokZ(ted)
        val odl = odkladani.odlozene() // jen výpis disku
        val ev = zdroj.evidencePrazdna()
        val z = zdroj.cisloZarizeni()
        val aktivni = zdroj.aktivniAlias()
        val klon = zdroj.nevyresenyKlon()
        val alias = if (DetekceZarizeni.zjistovatAlias(znacka, zalozeno, z != null, ev, klon, aktivni != null)) {
            trezor.existujeAlias(checkNotNull(aktivni), inst)
        } else {
            null
        }
        val v = VstupyZarizeni(znacka, inst, zalozeno, odl, ev, z != null, alias, aktivni != null, klon, jeIos)
        val zaver = DetekceZarizeni.vyhodnot(v)
        var stav = StavZnacky.ZAPSANA
        var rozhodnuti: RozhodnutiZarizeni? = null
        var audit: DuvodObnovy? = null
        when (zaver) {
            is ZaverZarizeni.Rozhodnuti -> {
                val situace = Situace.spocti(zaver.podklad)
                if (zaver.podklad.potlacitelny && zdroj.potlaceno(situace)) {
                    // potlačená situace ukončí vyhodnocení, zbývá jen opakovaný zápis značky (kap. 3.3)
                    audit = DuvodObnovy.PO_ROZHODNUTI
                    stav = if (zapisZnacku(inst, DuvodObnovy.PO_ROZHODNUTI, ted)) {
                        StavZnacky.ZAPSANA
                    } else {
                        StavZnacky.CEKA_BLOKUJE
                    }
                } else {
                    if (zaver.zapsatZjisteni && !klon) {
                        zapis.zapisovaTransakce {
                            udalostQueries.zapsat(ted, TypUdalosti.KLON_INSTALACE, "zjisteno;duvod=${zaver.duvod}")
                        }
                    }
                    if (znacka is Trezor.Nedostupny) auditNedostupny(OperaceTrezoru.ZNACKA, znacka.kod, ted)
                    rozhodnuti = RozhodnutiZarizeni(
                        zaver.duvod,
                        rok,
                        z,
                        emptyList(),
                        znacka is Trezor.Nedostupny,
                        zaver.duvod == DuvodRozhodnuti.ZNACKA_CHYBI && !jeIos,
                        situace,
                    )
                    stav = StavZnacky.NEZJISTENO
                }
            }

            is ZaverZarizeni.ZapsatZnacku -> {
                audit = zaver.audit
                stav = when {
                    zapisZnacku(inst, zaver.audit, ted) -> StavZnacky.ZAPSANA

                    // ř. 9: jen opakovat (op N-S1)
                    zaver.audit == DuvodObnovy.ALIAS -> StavZnacky.CEKA_NEBLOKUJE

                    else -> StavZnacky.CEKA_BLOKUJE // ř. 7/8: první konfigurace stojí (op S2)
                }
                if (zaver.kontrolaRady) rozhodnuti = kontrolaRady(inst, z, rok, ted)
            }

            is ZaverZarizeni.Preskoceno -> {
                auditNedostupny(zaver.operace, zaver.kod, ted)
                stav = StavZnacky.NEZJISTENO
            }

            ZaverZarizeni.Ok -> rozhodnuti = kontrolaRady(inst, z, rok, ted)
        }
        log?.i {
            "Krok 7: ${zaver::class.simpleName}, rozhodnutí ${rozhodnuti?.duvod}, značka $stav, " +
                "chyby trezoru ${chyby.size}"
        }
        return vysledek(rozhodnuti, stav, ev, ted, audit)
    }

    /**
     * Čerstvé vyhodnocení pro potvrzení (docs/24 kap. 7.2, op S7) – bez zápisů. Trezor přečetl volající
     * předem ([znacka], [alias] pro [aktivniPred]); změnil-li se mezitím aktivní certifikát, vrátí `null`.
     * @return důvod a `situace`, nebo `null` = rozhodnutí by nevzniklo (→ `Neaktualni`)
     */
    fun znovu(znacka: Trezor<String>, aktivniPred: String?, alias: Trezor<Boolean>?): Pair<DuvodRozhodnuti, String>? {
        if (prostredi == EetEnvironment.PRODUKCE && zdroj.obnovaCeka()) return DuvodRozhodnuti.OBNOVA to SITUACE_OBNOVA
        val inst = zdroj.instalace()
        val ev = zdroj.evidencePrazdna()
        val z = zdroj.cisloZarizeni()
        val aktivni = zdroj.aktivniAlias()
        val klon = zdroj.nevyresenyKlon()
        if (aktivni != aktivniPred) return null
        val a = if (DetekceZarizeni.zjistovatAlias(znacka, false, z != null, ev, klon, aktivni != null)) {
            alias ?: return null
        } else {
            null
        }
        val odl = odkladani.odlozene()
        val v = VstupyZarizeni(znacka, inst, false, odl, ev, z != null, a, aktivni != null, klon, jeIos)
        val zaver = DetekceZarizeni.vyhodnot(v) as? ZaverZarizeni.Rozhodnuti ?: return null
        return zaver.duvod to Situace.spocti(zaver.podklad)
    }

    /** Opakovaný zápis značky (registr, `zapisZnackuInterne`; docs/24 kap. 7.1): audit jen při [audit] ≠ `null`. */
    fun zapisZnackuZnovu(audit: DuvodObnovy?): Boolean {
        chyby.clear()
        val inst = zdroj.instalace()
        if (prostredi == EetEnvironment.PLAYGROUND) return trezor.ulozZnackuInstalace(prostredi, inst).ok
        return zapisZnacku(inst, audit, ted())
    }

    /** Rozhodnutí [DuvodRozhodnuti.OBNOVA]: nezáleží na značce, aliasu ani trezoru; značka se zapíše až po volbě Z. */
    private fun obnova(ted: Long): VysledekKroku7 {
        val rozhodnuti = RozhodnutiZarizeni(
            DuvodRozhodnuti.OBNOVA,
            rokZ(ted),
            zdroj.cisloZarizeni(),
            emptyList(),
            trezorNedostupny = false,
            puvodniTelefonPovolen = false,
            situace = SITUACE_OBNOVA,
        )
        return VysledekKroku7(rozhodnuti, null, StavZnacky.NEZJISTENO, uplny = true)
    }

    /** PG a `JEN_OVERENI` (docs/24 kap. 9): bez rozhodnutí a bez zápisu do DB, jen doplnit značku. */
    private fun playground(znacka: Trezor<String>): VysledekKroku7 {
        val inst = zdroj.instalace()
        if (znacka is Trezor.Nedostupny || (znacka is Trezor.Nalezeno && znacka.hodnota == inst)) {
            return VysledekKroku7.PLAYGROUND_OK
        }
        val ok = trezor.ulozZnackuInstalace(prostredi, inst).ok // selhání se ignoruje
        return VysledekKroku7(null, null, if (ok) StavZnacky.ZAPSANA else StavZnacky.CEKA_NEBLOKUJE, uplny = true)
    }

    /** Restart řady (docs/24 kap. 6.2): jen s podporou stavů, nastaveným Z a věrohodným rokem. */
    private fun kontrolaRady(inst: String, z: Int?, rok: Int?, ted: Long): RozhodnutiZarizeni? {
        if (z == null || rok == null) return null
        when (trezor.podporujeStavRady) {
            false -> return null

            null -> { // výjimka (bz 5): neúplný běh, ne tiché „bez podpory“
                auditNedostupny(OperaceTrezoru.STAVY, KOD_VYJIMKA_TREZORU, ted)
                return null
            }

            true -> Unit
        }
        val stavy = when (val s = trezor.stavyRady(prostredi)) {
            is Trezor.Nalezeno -> s.hodnota

            Trezor.Chybi -> emptyList()

            is Trezor.Nedostupny -> {
                auditNedostupny(OperaceTrezoru.STAVY, s.kod, ted)
                return null
            }
        }
        val radyDb = zdroj.radyOd(rok).associate { (r, zz, posledni) -> (r to zz) to posledni }
        // řady smazaného roku trezor zná a DB ne: není to restart řady, prodej v něm zastaví kontrola hodin
        val smazany = zdroj.smazanyRok()
        val porovnavane = if (smazany == null) stavy else stavy.filter { it.rok > smazany }
        val rozdily = DetekceZarizeni.porovnejRadu(porovnavane, radyDb, z, rok)
        if (rozdily.isEmpty()) return null
        return RozhodnutiZarizeni(
            DuvodRozhodnuti.RESTART_RADY,
            rok,
            z,
            rozdily,
            trezorNedostupny = false,
            puvodniTelefonPovolen = false,
            situace = Situace.spocti(Podklad.RestartRady(inst, z, rozdily)),
        )
    }

    /** Zápis značky „napřed“ (ř. 7–9) nebo po vyřešení; audit `TREZOR_ZNACKA_OBNOVENA` jen po úspěchu. */
    private fun zapisZnacku(inst: String, audit: DuvodObnovy?, ted: Long): Boolean {
        val w = trezor.ulozZnackuInstalace(prostredi, inst)
        if (!w.ok) {
            auditNedostupny(OperaceTrezoru.ZAPIS, w.kod, ted)
            return false
        }
        if (audit != null) {
            zapis.zapisovaTransakce { udalostQueries.zapsat(ted, TypUdalosti.TREZOR_ZNACKA_OBNOVENA, "duvod=$audit") }
        }
        return true
    }

    /**
     * `TREZOR_NEDOSTUPNY("op=…;kod=…")` nejvýš 1× za 24 h na detail: zapsat, když poslední stejný chybí,
     * je starší nebo rovno `teď − 86 400`, **nebo je v budoucnosti** (hodiny zpět; bz N2, op N1).
     */
    private fun auditNedostupny(op: OperaceTrezoru, kod: Int, ted: Long) {
        chyby += op to kod
        val detail = detail(op, kod)
        zapis.zapisovaTransakce {
            val posledni = udalostQueries.posledniTypuSDetailem(TypUdalosti.TREZOR_NEDOSTUPNY, detail)
                .executeAsOneOrNull()
            if (posledni == null || posledni <= ted - DEN_S || posledni > ted) {
                udalostQueries.zapsat(ted, TypUdalosti.TREZOR_NEDOSTUPNY, detail)
            }
        }
        log?.w { "Trezor nedostupný: $op, kód $kod" }
    }

    /**
     * [K5 A]: chyba trvá > 72 h = ≥ [K5_POCET] záznamů téhož detailu za posledních [K5_OKNO_S] (budoucí
     * čas se počítá do okna). Blokuje jen s neprázdnou evidencí; u čtení jen kód mimo známé přechodné.
     */
    private fun vysledek(
        rozhodnuti: RozhodnutiZarizeni?,
        stav: StavZnacky,
        evidencePrazdna: Boolean,
        ted: Long,
        audit: DuvodObnovy?,
    ): VysledekKroku7 {
        val cteni = chyby.filter { it.first != OperaceTrezoru.ZAPIS }
        val prechodne = if (chyby.isEmpty()) emptySet() else trezor.prechodneKody
        var dlouhodobe = false
        var blokujeCteni = false
        var znackaDlouhodobe = false
        for ((op, kod) in chyby) {
            val trva = zapis.zapisovaTransakce {
                udalostQueries.pocetTypuSDetailemOd(TypUdalosti.TREZOR_NEDOSTUPNY, detail(op, kod), ted - K5_OKNO_S)
                    .executeAsOne()
            } >= K5_POCET
            if (!trva) continue
            if (op == OperaceTrezoru.ZAPIS) {
                if (!evidencePrazdna) znackaDlouhodobe = true
            } else {
                dlouhodobe = true
                if (!evidencePrazdna && kod !in prechodne) blokujeCteni = true
            }
        }
        if (blokujeCteni || znackaDlouhodobe) log?.e { "Trezor nedostupný > 72 h: prodej stojí (K5)" }
        return VysledekKroku7(
            rozhodnuti,
            cteni.firstOrNull()?.second,
            stav,
            uplny = cteni.isEmpty(),
            dlouhodobe = dlouhodobe,
            k5BlokujeCteni = blokujeCteni,
            znackaDlouhodobe = znackaDlouhodobe,
            auditZnacky = audit,
        )
    }

    /**
     * Výsledek po opakovaném zápisu značky (ke N1): příznaky čtení trezoru (`uplny`, `trezorNedostupny`,
     * `dlouhodobe`, `k5BlokujeCteni`) a rozhodnutí se převezmou z [predchozi]; přepočítá se jen část zápisu
     * (stav značky a [K5 A] trvale nezapsaná značka).
     */
    fun poZapisu(predchozi: VysledekKroku7, stav: StavZnacky): VysledekKroku7 {
        if (prostredi == EetEnvironment.PLAYGROUND) return VysledekKroku7(null, null, stav, uplny = true)
        val zapisovy = vysledek(null, stav, zdroj.evidencePrazdna(), ted(), predchozi.auditZnacky)
        return VysledekKroku7(
            null, // značka se zapisuje jen bez rozhodnutí; vyřešené rozhodnutí se nesmí vrátit (op 2)
            predchozi.trezorNedostupny,
            stav,
            uplny = predchozi.uplny,
            dlouhodobe = predchozi.dlouhodobe,
            k5BlokujeCteni = predchozi.k5BlokujeCteni,
            znackaDlouhodobe = zapisovy.znackaDlouhodobe,
            auditZnacky = predchozi.auditZnacky,
            vyreseno = predchozi.vyreseno,
        )
    }

    companion object {
        const val DEN_S = 86_400L

        /** [K5 A]: > 72 h = ≥ 4 záznamy za 96 h (záznam nejvýš 1× za 24 h). */
        const val K5_POCET = 4L
        const val K5_OKNO_S = 96L * 3_600

        fun detail(op: OperaceTrezoru, kod: Int) = "op=$op;kod=$kod"

        /** Rok podle hodin, `null` mimo 2026–2099 (nevěrohodné hodiny). */
        fun rokZ(ted: Long): Int? = PragueTime.rok(ted).takeIf { it in 2026..2099 }
    }
}

/** PR 5: prodej (přidělení čísla) v PRODUKCI stojí do vyřešení rozhodnutí o zařízení (docs/24 kap. 14). */
internal class ZarizeniNeovereneException(val duvod: DuvodBlokaceProdeje) :
    IllegalStateException("Zařízení neověřeno: prodej stojí ($duvod)")
