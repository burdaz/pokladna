package cz.ok3nko.pokladna.core.cas

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

/**
 * Hlídání času (docs/28 kap. 13.4 PR 6; docs/29 PR 8). Instance patří jedné `PokladnaCore` (jedna DB, jedno prostředí).
 *
 * **PR 6**
 * - (a) **čas FS:** `ulozitCasFs = PRODUKCE ∧ platné měření ∧ |o| + n ≤ 300 s` (`ZapisCasuFs.poPrijeti` znovu ověří
 *   proti `ted`). Do fáze 5 se v PRODUKCI fakticky nezapíše (`podpisOveren` je `null`);
 * - (b) **`zdroj=POTVRZENI`:** po potvrzení času obsluhou (allowlist důvodů [DOH-8], bez `;zdroj=FS`) první přijaté
 *   první zaslání s platným měřením ověří hodiny; `|o| + n > 600 s` → `ODCHYLKA_CASU("zdroj=POTVRZENI;odchylka=<s>")`
 *   jednou a trvalé upozornění ([odchylkaPoPotvrzeni]), dokud nepřijde shodné přijetí.
 *
 * **PR 8:** měření z prvního zaslání, kotva a odhad času FS z monotónních hodin, pásma, [stav], audity, signály tržeb.
 * Paměť ([pamet]) čte a mění jen zápisový dispečer [dispatcher] (kap. 3.2): `kontext`/`vyhodnot` v T5, `poZapisu`
 * (přepne se sem), `odhadProKontrolu` v prodejní transakci a [prepocitej]. Selhání hlídání času nikdy nemění výsledek
 * pokusu ani tržby.
 */
@Suppress("TooManyFunctions") // rozhraní fronty (3) + rozhraní prodeje a paměť na jednom místě (jediný vlastník stavu)
internal class HlidaniCasuZaklad(
    private val zapisCasuFs: ZapisCasuFs,
    private val log: Logger?,
    /** Prostředí instance; přijetí jiného prostředí se zahodí (`PROSTREDI`). */
    private val prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
    /** `null` = jen testy čistých částí: bez odhadu z kotvy a bez emise stavu. */
    private val hodiny: Hodiny? = null,
    /** Zápisový dispečer `PokladnaCore` (vlastník stavu). */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
    /** Po zápisu události času (přepočet trvalého upozornění). */
    private val poZmeneUpozorneni: suspend () -> Unit = {},
) : HlidaniCasu {
    @Volatile
    private var pamet = SnimekPameti()

    private val _stav = MutableStateFlow(StavCasu.NEOVERENO)

    /** Stav hodin proti FS (kap. 3.2); mění se po měření, po [prepocitej] a při kontrole hodin v prodeji. */
    val stav: StateFlow<StavCasu> = _stav.asStateFlow()

    /** Monotónní čas pro kontrolu hodin v prodeji (čte se jednou spolu s `ted`). */
    fun monoMs(): Long = hodiny?.monotonicMs() ?: 0L

    // ------------------------------------------------------------------------------------------ rozhraní fronty

    override fun kontext(db: PokladnaDb): KontextCasu {
        val mono = monoMs()
        val pam = pamet
        val a = AuditCasu.pasmoZDetailu(
            db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.ODCHYLKA_CASU, AuditCasu.PREFIX_FS_PASMO)
                .executeAsOneOrNull()?.detail,
        )
        val spanek = hodiny?.monotonicVcetneSpanku == true
        // potvrzení 2a se čte z DB (autorita, i když se nepodařilo načíst paměť při otevření); paměť doplní spotřebu
        // surové potvrzení z DB: spotřebu zapsanou jen v paměti musí T5 s dobrým pásmem vynutit do DB
        val p2a = potvrzeniZDb(db)
        val pot = db.udalostQueries.posledniPotvrzeniCasu(PREFIXY[0], PREFIXY[1], PREFIXY[2]).executeAsOneOrNull()
            ?.let { PotvrzeniCasu(it.id, it.cas) }
            ?: return KontextCasu(null, uzVyhodnoceno = false, a, pam, mono, spanek, p2a)
        // kontext se čte před ukončením právě zapisovaného pokusu (T5) – žádný pokus vynechávat netřeba
        val uz = db.pokusQueries.prvniPrijatoPo(pot.cas, KROME_ZADNY).executeAsOne() ||
            db.udalostQueries.odchylkaCasuPo(pot.id, PREFIX_POTVRZENI).executeAsOneOrNull() != null
        return KontextCasu(pot, uz, a, pam, mono, spanek, p2a)
    }

    @Suppress("CyclomaticComplexMethod") // sestavení událostí podle kap. 5 a 7 v jednom místě
    override fun vyhodnot(p: PrijetiFs, k: KontextCasu): ZaverCasu {
        val m = VypocetCasu.zmer(p, prostredi)
        val platne = m as? Mereni.Platne
        val pam = k.pamet
        // spánek se kontroluje jen s příznakem `monotonicVcetneSpanku` (jinak by každé uspání dalo falešný nesoulad)
        val nesoulad = platne?.takeIf { k.monoSpankuPocita }
            ?.let { n -> pam.kotva?.let { VypocetCasu.nesouladSpanku(it, n.kotva) } }
        val nespolehlive = pam.monoNespolehlive || nesoulad != null
        val pasmo = platne?.let { VypocetCasu.pasmo(it.odchylkaMs, it.nejistotaMs, pam.pasmo) }
        val napred = AuditCasu.napred(p)?.takeIf { p.prostredi == prostredi && overenyPodpis(p) }
        val udalosti = buildList {
            if (platne != null && pasmo != null) {
                val nespotrebovane = (k.potvrzeniOdchylky ?: pam.potvrzeni)?.spotrebovano == false
                if (AuditCasu.zapsatPasmo(pasmo, k.posledniAuditFsPasmo, nespotrebovane, pam, k.monoMs)) {
                    val d = AuditCasu.fsDetail(pasmo, platne.odchylkaMs, platne.nejistotaMs, p.pokusId)
                    add(UdalostCasu(TypUdalosti.ODCHYLKA_CASU, d, DruhAuditu.FS_PASMO))
                }
            }
            (m as? Mereni.Zahozene)?.let { AuditCasu.zahozeni(it, pam, k.monoMs) }?.let(::add)
            if (nesoulad != null && !pam.monoNespolehlive) {
                add(UdalostCasu(TypUdalosti.ODCHYLKA_CASU, AuditCasu.monoDetail(nesoulad), DruhAuditu.MONO))
            }
            if (napred != null) AuditCasu.trzba(p, napred, pam, k.monoMs)?.let(::add)
            potvrzeniUdalost(p, k, platne)?.let(::add)
        }
        return ZaverCasu(
            udalosti = udalosti,
            ulozitCasFs = prostredi == EetEnvironment.PRODUKCE && platne != null &&
                VypocetCasu.jisteDo300(platne.odchylkaMs, platne.nejistotaMs),
            odchylkaPokusuS = platne?.let { VypocetCasu.divZ(it.odchylkaMs, MS) },
            mereni = m,
            pasmo = pasmo,
            monoNespolehlive = nespolehlive,
            trzbaNapredS = napred,
            varovaniPlatna = p.prostredi == prostredi && overenyPodpis(p),
        )
    }

    private fun overenyPodpis(p: PrijetiFs) = prostredi != EetEnvironment.PRODUKCE || p.podpisOveren == true

    /** PR 6 (b) s měřením PR 8: porovnání `|o| + n > 600 s` z platného měření (docs/29 kap. 10.1 bod 9). */
    private fun potvrzeniUdalost(p: PrijetiFs, k: KontextCasu, platne: Mereni.Platne?): UdalostCasu? {
        val ceka = p.fsNemohlVidet && k.potvrzeni != null && !k.uzVyhodnoceno
        return platne?.takeIf { ceka && abs(it.odchylkaMs) + it.nejistotaMs > VypocetCasu.MEZ_BLOKACE_MS }?.let {
            val s = VypocetCasu.divZ(it.odchylkaMs, MS)
            UdalostCasu(TypUdalosti.ODCHYLKA_CASU, PREFIX_POTVRZENI + "odchylka=$s")
        }
    }

    override suspend fun poZapisu(p: PrijetiFs, z: ZaverCasu) {
        (z.mereni as? Mereni.Zahozene)?.let { log?.i { "Cas: měření zahozeno, důvod ${it.duvod}" } } // jen výčet
        obranne("paměť") {
            withContext(dispatcher) {
                val mono = hodiny?.monotonicMs() ?: p.odpovedMonoMs
                pamet = pamet.po(z, p, mono)
                hodiny?.let { spocti(it.ted(), it.monotonicMs()) } // emise ze stejného snímku
            }
        }
        obranne("čas FS") { if (z.ulozitCasFs) zapisCasuFs.poPrijeti(p.datPrijS, p.podpisOveren) }
        obranne("upozornění") { if (z.udalosti.isNotEmpty()) poZmeneUpozorneni() }
    }

    private suspend fun obranne(co: String, blok: suspend () -> Unit) {
        try {
            blok()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // poZapisu nikdy nehází (kap. 13.2): výsledek pokusu se nemění; jen typ
            log?.w { "Cas: poZapisu $co: ${e::class.simpleName}" }
        }
    }

    // ------------------------------------------------------------------------------------------ rozhraní prodeje

    /**
     * Odhad rozdílu hodin pro kontrolu hodin v prodeji (na zápisovém dispečeru, v transakci). Nikdy nehází (výjimka →
     * `null` + log). Aktualizuje pásmo (hystereze), potvrzení 2a (spotřeba) a emituje [stav].
     */
    fun odhadProKontrolu(tedS: Long, monoMs: Long): OdhadFs? = try {
        spocti(tedS, monoMs)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Cas: odhad hodin: ${e::class.simpleName}" }
        null
    }

    /** Přepočet stavu z kotvy bez DB (změna hodin, návrat do popředí); volat na zápisovém dispečeru. */
    fun prepocitej() {
        val h = hodiny ?: return
        odhadProKontrolu(h.ted(), h.monotonicMs())
    }

    private fun spocti(tedS: Long, monoMs: Long): OdhadFs? {
        val p = pamet
        val zivy = hodiny?.monotonicVcetneSpanku == true && !p.monoNespolehlive
        val odhad = p.kotva?.let { VypocetCasu.odhad(it, tedS, monoMs, zivy, p.maxTrzbaIdPriStartu) }
        if (odhad != null) pamet = aplikuj(p, odhad)
        _stav.value = stavZ(pamet, odhad, tedS)
        return odhad?.copy(pasmo = pamet.pasmo) // pásmo s hysterezí pro varování prodeje
    }

    /** Pásmo (hystereze) a spotřeba potvrzení 2a po živém odhadu (kap. 4.2). */
    private fun aplikuj(p: SnimekPameti, o: OdhadFs): SnimekPameti {
        val pasmo = VypocetCasu.pasmo(o.odchylkaMs, o.nejistotaMs, p.pasmo)
        var s = if (pasmo == p.pasmo) p else p.copy(pasmo = pasmo)
        val pot = s.potvrzeni
        if (pasmo.jeDobre() && pot != null && !pot.spotrebovano) {
            val detail = AuditCasu.fsDetail(pasmo, o.odchylkaMs, o.nejistotaMs, o.kotvaPokusId)
            s = s.copy(potvrzeni = pot.copy(spotrebovano = true), spotrebaAudit = detail)
        }
        return s
    }

    /** `StavCasu` z jednoho snímku: živý odhad z kotvy, jinak poslední měření, jinak `NEOVERENO`. */
    private fun stavZ(p: SnimekPameti, odhad: OdhadFs?, tedS: Long): StavCasu {
        val zaklad = StavCasu.NEOVERENO.copy(
            trzbaNapredS = p.trzbaNapredS,
            varovaniFs = p.varovaniFs,
            monoNespolehlive = p.monoNespolehlive,
        )
        return when {
            odhad != null -> {
                val kritice = p.pasmo == PasmoCasu.KRITICKE
                val potvrzena = VypocetCasu.potvrzena(p.potvrzeni, tedS, odhad)
                zaklad.copy(
                    pasmo = p.pasmo,
                    odchylkaS = VypocetCasu.divZ(odhad.odchylkaMs, MS),
                    nejistotaS = ceilS(odhad.nejistotaMs),
                    zivy = true,
                    blokujeProdej = kritice && !potvrzena,
                    potvrzeno = kritice && potvrzena,
                )
            }

            p.posledniMereni != null -> zaklad.copy(
                pasmo = p.pasmo,
                odchylkaS = VypocetCasu.divZ(p.posledniMereni.odchylkaMs, MS),
                nejistotaS = ceilS(p.posledniMereni.nejistotaMs),
            )

            else -> zaklad
        }
    }

    private fun ceilS(ms: Long): Long = (ms + MS - 1) / MS

    /** Čeká zápis auditu spotřeby potvrzení? (levná kontrola paměti před čtením DB) */
    fun mamCekajiciSpotrebu(): Boolean = pamet.spotrebaAudit != null

    /**
     * Detail auditu spotřeby potvrzení, který má transakce zapsat: paměť hlásí spotřebu téhož potvrzení, které je
     * v DB ([potvrzeniDb]) ještě nespotřebované. **Nic nemění** – po rollbacku se zapíše znovu, po commitu už DB
     * spotřebu ukazuje (idempotentní; paměť se čistí až po commitu, v `poZapisu`).
     */
    fun spotrebaKZapisu(potvrzeniDb: PotvrzeniOdchylky?): String? {
        val s = pamet
        val mem = s.potvrzeni
        val shoda = potvrzeniDb != null && mem != null && mem.id == potvrzeniDb.id
        return s.spotrebaAudit?.takeIf { shoda && mem?.spotrebovano == true && potvrzeniDb?.spotrebovano == false }
    }

    /** Rate-limit auditu blokace 2a: 1× za 10 min v monotónních hodinách (kap. 4.2). */
    fun smiZapsatBlokaci(mono: Long): Boolean {
        if (!AuditCasu.smiBlokaci(pamet, mono)) return false
        pamet = pamet.copy(blokaceAuditMono = mono)
        return true
    }

    /** Paměťový snímek potvrzení 2a (kontrola v prodeji ověřuje i DB; docs/29 kap. 4.2). */
    fun potvrzeni(): PotvrzeniOdchylky? = pamet.potvrzeni

    /** Převezme potvrzení z DB, když paměť žádné nemá (selhalo `nactiPriOtevreni`); jinak nic. */
    fun prevezmiPotvrzeni(zDb: PotvrzeniOdchylky?) {
        if (zDb != null && pamet.potvrzeni == null) pamet = pamet.copy(potvrzeni = zDb)
    }

    /**
     * Po **commitu** potvrzení 2a (`potvrdCasTelefonu`, krok po commitu). Čekající audit spotřeby starého potvrzení se
     * maže: jeho detail (`pasmo=OK`) by se jinak zapsal až za nové potvrzení.
     */
    fun poPotvrzeni(p: PotvrzeniOdchylky) {
        pamet = pamet.copy(potvrzeni = p, spotrebaAudit = null)
        hodiny?.let { h -> odhadProKontrolu(h.ted(), h.monotonicMs()) }
    }

    /** Při otevření `PokladnaCore`: id poslední tržby (O-C8) a poslední potvrzení 2a z DB. */
    fun nactiPriOtevreni(db: PokladnaDb) {
        val idT = db.ciselnaRadaQueries.snimekId().executeAsOne().idT
        pamet = pamet.copy(maxTrzbaIdPriStartu = idT, potvrzeni = potvrzeniZDb(db))
    }

    // ------------------------------------------------------------------------------------------ čtení z DB

    companion object {
        private const val MS = 1_000L
        private const val KROME_ZADNY = -1L

        /** [DOH-8] allowlist důvodů potvrzení; prefix z konstanty `AuditProdeje.PREFIX_POTVRZENO` (Z17). */
        private val PREFIXY = listOf(
            DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
            DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM,
            DuvodNeverohodnehoCasu.OVERIT_DATUM,
        ).map { AuditProdeje.PREFIX_POTVRZENO + "duvod=$it;" }

        /** Prefix události z ověření potvrzeného času (Z17: literál jen v tomto souboru). */
        private const val PREFIX_POTVRZENI = "zdroj=POTVRZENI;"

        private val PREFIX_POTVRZENI_2A =
            AuditProdeje.PREFIX_POTVRZENO + "duvod=${DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS};"

        /**
         * Trvalé upozornění `OdchylkaPoPotvrzeniCasu` [D]: poslední `ODCHYLKA_CASU(zdroj=POTVRZENI)` a od jejího zápisu
         * žádné první zaslání přijaté se shodným časem (`|dat_prij − ukonceno| ≤ 300 s`, s měřením). Jen čtení.
         */
        fun odchylkaPoPotvrzeni(db: PokladnaDb): Boolean {
            val o = db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.ODCHYLKA_CASU, PREFIX_POTVRZENI)
                .executeAsOneOrNull()
            return o != null && !db.pokusQueries.prijatoShodnePo(o.cas).executeAsOne()
        }

        /** Potvrzení z DB doplněné o spotřebu z paměti (téhož `id`); DB je autorita, paměť jen přidává spotřebu. */
        fun sloucPotvrzeni(db: PotvrzeniOdchylky?, mem: PotvrzeniOdchylky?): PotvrzeniOdchylky? =
            db?.let { if (mem != null && mem.id == it.id && mem.spotrebovano) it.copy(spotrebovano = true) else it }

        /**
         * Poslední potvrzení odchylky od FS (2a) z DB včetně spotřeby (kap. 4.2, podmínka 3); `null` = nikdy nebo
         * neparsovatelné. Autoritativní zdroj pro kontrolu hodin (paměť jen doplňuje [PotvrzeniOdchylky.spotrebovano]).
         */
        fun potvrzeniZDb(db: PokladnaDb): PotvrzeniOdchylky? {
            val u = db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.NEVEROHODNY_CAS, PREFIX_POTVRZENI_2A)
                .executeAsOneOrNull()
            val ted = AuditCasu.hodnota(u?.detail, "ted")?.toLongOrNull()
            val o = AuditCasu.hodnota(u?.detail, "odchylka")?.toLongOrNull()
            return if (u == null || ted == null || o == null) {
                null
            } else {
                PotvrzeniOdchylky(u.id, ted, o, spotrebovanoVDb(db, u.id))
            }
        }

        /** Po potvrzení [idP] je audit pásma `OK`/`VAROVANI` nebo `mono=NESPOLEHLIVE` (tři dotazy, porovnání `id`). */
        fun spotrebovanoVDb(db: PokladnaDb, idP: Long): Boolean = listOf(
            AuditCasu.PREFIX_FS_OK,
            AuditCasu.PREFIX_FS_VAROVANI,
            AuditCasu.PREFIX_FS_MONO,
        ).any { prefix ->
            val id = db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.ODCHYLKA_CASU, prefix).executeAsOneOrNull()?.id
            id != null && id > idP
        }
    }
}
