package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.cas.HlidaniCasuZaklad
import cz.ok3nko.pokladna.core.cas.OdhadFs
import cz.ok3nko.pokladna.core.cas.PotvrzeniOdchylky
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.PripravaObnovy
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlin.math.abs

/** Kontext prodejní transakce po `predProdejem` (docs/25 kap. 2.3): čas, rok, pokladna, varování. */
internal class KontextProdeje(val ted: Long, val rok: Int, val pokladna: Pokladna, val varovani: List<VarovaniProdeje>)

internal sealed interface Predprodej {
    class Ok(val k: KontextProdeje) : Predprodej

    /** Odmítnutí bez výjimky: commitne se jen audit zapsaný před ním (kap. 3.5). */
    class Odmitnuto(val vysledek: ProdejVysledek<Nothing>) : Predprodej
}

internal sealed interface Prideleni {
    /** [data] = `<v4:Data>` (nebo `null` u QR rezervace); [stav] = stav řady pro trezor (jen PRODUKCE). */
    class Ok(val porad: String, val k: KontextProdeje, val data: String?, val stav: StavRady?) : Prideleni

    /** (b): `n ≤ posledni` v trezoru → `RESTART_RADY` (audit commitnut). */
    class Restart(val rozdil: RozdilRady) : Prideleni

    class Odmitnuto(val vysledek: ProdejVysledek<Nothing>) : Prideleni
}

/**
 * **Jediné místo přidělení čísla** (docs/25 kap. 3; docs/24 kap. 14 [MERGE]) – jediný soubor s labely
 * `zalozitRadu`, `zvysitRadu`, `vlozitCislo` a s voláním `overZarizeniProProdej()` (kontrola Z15).
 * Vše běží **uvnitř** `ZapisDb.zapisovaTransakce` na `zapis.dispatcher`; prvním krokem je [predProdejem]
 * (rozhodnutí o zařízení, značka, K5, `TREZOR_BEZ_PODPORY`, kontrola hodin) – bez TOCTOU.
 */
@Suppress("TooManyFunctions") // jediný soubor přidělení a vstupů kontroly hodin (kontrola Z15) – záměrně pohromadě
internal class PrideleniCisla(private val core: PokladnaCore, private val stavRady: StavRadyTrezor) {

    /**
     * Q6 A (docs/32 kap. 3.10): čtení trezoru v tomto běhu selhalo (stav řady a čas FS nenačteny) – kontrola hodin je
     * pak neúplná. „Čas FS nikdy nezapsán“ (`Chybi`) je úspěšné čtení, tedy `false`.
     */
    fun cteniTrezoruSelhalo(): Boolean = stavRady.cteniSelhalo

    /** Krok 1–3b (kap. 3.5): zařízení, pokladna, hodiny a varování. */
    @Suppress("ReturnCount") // strážní podmínky v pořadí kap. 3.5, každá s vlastním výsledkem
    fun PokladnaDb.predProdejem(): Predprodej {
        check(core.driver.currentTransaction() != null) { "predProdejem jen v zápisové transakci" }
        // REQ U10-1: brána B-2 fail-closed (stejný predikát jako fronta), před čímkoli jiným – nic se nezapíše
        if (core.prodejZakazanBranouB2()) return Predprodej.Odmitnuto(ProdejVysledek.ProstrediNepovoleno)
        core.overZarizeniProProdej() // [MERGE] (c): výjimka → rollback, nic se nezapíše
        val ted = core.ted()
        val cas = vstupCasu(ted) // docs/29 kap. 4.2: `ted` a mono se čtou jednou
        val p = pokladna() ?: return Predprodej.Odmitnuto(ProdejVysledek.Nenakonfigurovano)
        // spotřeba potvrzení 2a: vynucený audit pásma bez anti-flapu (kap. 4.2); idempotentní (zápis jen když DB
        // spotřebu ještě nemá), paměť se tu nemění – po rollbacku se zapíše znovu
        val h = core.hlidaniCasu
        if (h.mamCekajiciSpotrebu()) {
            h.spotrebaKZapisu(HlidaniCasuZaklad.potvrzeniZDb(this))?.let { AuditProdeje.pasmoFs(this, ted, it) }
        }
        return when (val v = KontrolaHodin.vyhodnot(ted, vstupyHodin(ted, cas = cas))) {
            is VerdiktHodin.Neverohodne -> {
                if (v.duvod == DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS) {
                    // rate-limit 1× za 10 min v paměti podle mono (posun `ted` ho neobejde, bz 6)
                    if (core.hlidaniCasu.smiZapsatBlokaci(cas.mono)) AuditProdeje.blokaceOdchylky(this, v, ted)
                } else {
                    AuditProdeje.neverohodnyCas(this, v, ted)
                }
                Predprodej.Odmitnuto(neverohodnyCas(v, ted))
            }

            is VerdiktHodin.Ok -> {
                zapisAutomatickePotvrzeni(v, ted)
                Predprodej.Ok(KontextProdeje(ted, PragueTime.rok(ted), p, varovaniCasu(v, ted)))
            }
        }
    }

    /** Verdikt s tokenem (lze-li potvrdit); token 2a nese odchylku a `kryje`. */
    private fun neverohodnyCas(v: VerdiktHodin.Neverohodne, ted: Long): ProdejVysledek.NeverohodnyCas {
        val token = if (v.potvrditLze) TokenPotvrzeni(ted, v.duvod, core.prostredi, v.odchylkaMs, v.kryje) else null
        return ProdejVysledek.NeverohodnyCas(v.duvod, token, v.ocekavanyCas, v.kryje, v.mez, ted, v.mezeKryje)
    }

    /**
     * O-C8: audit automatického splnění pravidel 3 a 5 živou kotvou, ve stejné transakci a se stejným `ted` a snímkem
     * jako přidělení (chrání i po restartu). Jediné místo volání `AuditProdeje.potvrzeniKotvou` (Z17).
     */
    private fun PokladnaDb.zapisAutomatickePotvrzeni(v: VerdiktHodin.Ok, ted: Long) {
        if (v.automatickePotvrzeni.isEmpty()) return
        val s = ciselnaRadaQueries.snimekId().executeAsOne()
        v.automatickePotvrzeni.forEach {
            AuditProdeje.potvrzeniKotvou(this, it, ted, s.idT, s.idC, v.kotvaPokusId ?: 0L)
        }
    }

    /** Odhad hodin z kotvy a potvrzení 2a pro kontrolu hodin (kap. 4.2); mono se čte jednou. */
    private class VstupCasu(val odhad: OdhadFs?, val potvrzeni: PotvrzeniOdchylky?, val mono: Long)

    /**
     * Odhad z kotvy (nikdy nehází) a potvrzení 2a. Autoritou je DB (poslední audit `potvrzeno;duvod=ODCHYLKA_OD_FS;`
     * včetně spotřeby); paměť jen doplní spotřebu téhož potvrzení (zápis jejího auditu ještě čeká).
     */
    private fun PokladnaDb.vstupCasu(ted: Long): VstupCasu {
        val h = core.hlidaniCasu
        val mono = h.monoMs()
        // selhalo-li načtení při otevření, paměť potvrzení nemá: převzít z DB (před odhadem kvůli spotřebě)
        if (h.potvrzeni() == null) h.prevezmiPotvrzeni(HlidaniCasuZaklad.potvrzeniZDb(this))
        val odhad = h.odhadProKontrolu(ted, mono)
        val potvrzeni = odhad?.takeIf { VypocetCasu.jisteNad600(it.odchylkaMs, it.nejistotaMs) }?.let {
            HlidaniCasuZaklad.sloucPotvrzeni(HlidaniCasuZaklad.potvrzeniZDb(this), h.potvrzeni())
        }
        return VstupCasu(odhad, potvrzeni, mono)
    }

    /**
     * Přidělení čísla (kap. 3.3). [kontrola] = kontrola účelu po [predProdejem] (storno, otevřená rezervace);
     * [sestavData] = Data tržby (před zápisem čísla – `null` z ní = `NeplatnaData`, číslo se nespotřebuje).
     * Pořadí: zařízení → pokladna → hodiny → kontrola → `n` → (b) trezor → Data → řada, číslo.
     */
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // strážní podmínky v pořadí kap. 3.5, každá s výsledkem
    fun PokladnaDb.prideleni(
        ucel: UcelCisla,
        kontrola: ((KontextProdeje) -> ProdejVysledek<Nothing>?)? = null,
        sestavData: ((KontextProdeje, String) -> String?)? = null,
    ): Prideleni {
        val k = when (val pp = predProdejem()) {
            is Predprodej.Odmitnuto -> return Prideleni.Odmitnuto(pp.vysledek)
            is Predprodej.Ok -> pp.k
        }
        kontrola?.invoke(k)?.let { return Prideleni.Odmitnuto(it) }
        val z = k.pokladna.z
        val n = (ciselnaRadaQueries.posledniVRade(k.rok.toLong(), z.toLong()).executeAsOneOrNull() ?: 0L) + 1
        if (n > MAX_PORADI) return Prideleni.Odmitnuto(ProdejVysledek.RadaVycerpana)
        stavRady.maximum(k.rok, z)?.let { vT ->
            // [MERGE] (b): položka trezoru se stejným (rok, Z) – i po potlačení CIZI_ZNACKA a po potvrzení
            if (n <= vT) {
                val r = RozdilRady(k.rok, z, (n - 1).takeIf { it > 0 }, vT)
                AuditProdeje.restartZjisten(this, r, k.ted)
                return Prideleni.Restart(r)
            }
        }
        // řada (rok, Z) ještě neexistuje a Z je vyloučená obnovou ze zálohy (hodiny mohly být nevěrohodné při volbě Z):
        // řadu nezakládat, číslo by se vydalo podruhé. Stejný výsledek jako (b) výše: `RESTART_RADY` vede k nové
        // volbě Z (stejná transakce jako založení řady)
        if (n == 1L && core.prostredi == EetEnvironment.PRODUKCE && jeVylouceneObnovou(k.rok, z)) {
            val r = RozdilRady(k.rok, z, null, 1L)
            AuditProdeje.restartZjisten(this, r, k.ted)
            return Prideleni.Restart(r)
        }
        val porad = formatPoradCis(k.rok, z, n)
        val data = sestavData?.let { it(k, porad) ?: return Prideleni.Odmitnuto(ProdejVysledek.NeplatnaData) }
        ciselnaRadaQueries.zalozitRadu(k.rok.toLong(), z.toLong())
        check(ciselnaRadaQueries.zvysitRadu(k.rok.toLong(), z.toLong()).value == 1L) { "Řada se nezvýšila" }
        val qr = ucel == UcelCisla.QR
        ciselnaRadaQueries.vlozitCislo(
            porad,
            k.rok.toLong(),
            z.toLong(),
            n,
            ucel,
            if (qr) StavCisla.REZERVOVANO else StavCisla.POUZITO,
            k.ted,
            if (qr) null else k.ted,
        )
        val stav = if (core.prostredi == EetEnvironment.PRODUKCE) StavRady(k.rok, z, n) else null
        return Prideleni.Ok(porad, k, data, stav)
    }

    /** Dvojice (rok, Z) je v `obnova.vylouceno` (starý telefon v ní mohl vydat čísla); jen čtení. */
    private fun PokladnaDb.jeVylouceneObnovou(rok: Int, z: Int): Boolean =
        konfiguraceQueries.nastaveni(PripravaObnovy.KLIC_VYLOUCENO).executeAsOneOrNull().orEmpty()
            .split(',').any { it == "$rok:$z" }

    /**
     * Nejvyšší pořadí řady (rok, Z), které tato pokladna už mohla vydat: max(poslední v DB, maximum z trezoru – jen
     * PRODUKCE, stejné jako kontrola (b) v [prideleni]). Pořadí nad ním vydá až budoucí přidělení. Jen čtení
     * (vratka bez vazby, docs/38 kap. 6.2).
     */
    fun PokladnaDb.maxVydanePoradi(rok: Int, z: Int): Long {
        val vDb = ciselnaRadaQueries.posledniVRade(rok.toLong(), z.toLong()).executeAsOneOrNull() ?: 0L
        return maxOf(vDb, stavRady.maximum(rok, z) ?: 0L)
    }

    /**
     * T2a (oponent 3, [MERGE]): rezervace ze starší kopie DB – čísla řady mohla evidovat ztracená DB.
     * `posledni` v DB < trezor → audit a rozdíl (→ `RESTART_RADY`).
     */
    @Suppress("ReturnCount") // strážní podmínky: bez trezoru, bez rozdílu, rozdíl
    fun PokladnaDb.overRezervaciProtiTrezoru(rok: Int, z: Int, ted: Long): RozdilRady? {
        val vT = stavRady.maximum(rok, z) ?: return null
        val vDb = ciselnaRadaQueries.posledniVRade(rok.toLong(), z.toLong()).executeAsOneOrNull() ?: 0L
        if (vDb >= vT) return null
        return RozdilRady(rok, z, vDb, vT).also { AuditProdeje.restartZjisten(this, it, ted) }
    }

    /**
     * Kontrola hodin se stejnými vstupy jako [predProdejem], ale **bez auditu** (rozhodnutí autora 14. 12. 2026, Q7 A:
     * záznam stisku Zaplaceno při trvajícím `RESTART_RADY` nesmí nic zapsat, když čas není věrohodný). `null` = čas
     * věrohodný, jinak výsledek s tokenem potvrzení (lze-li potvrdit). [ted] = tentýž čas, kterým se pak zapíše stisk.
     */
    fun PokladnaDb.hodinyBezAuditu(ted: Long): ProdejVysledek.NeverohodnyCas? {
        // automatické splnění pravidel 3 a 5 kotvou se jen vyhodnotí, nezapíše (op 5); zápis až při zaevidování
        val v = KontrolaHodin.vyhodnot(ted, vstupyHodin(ted, cas = vstupCasu(ted))) as? VerdiktHodin.Neverohodne
            ?: return null
        return neverohodnyCas(v, ted)
    }

    /**
     * `overCas` (docs/36 REQ 1): kroky přidělení před číslem (zařízení, hodiny se stejnými vstupy) bez čísla, tržby,
     * rezervace a auditu. `null` = čas věrohodný, jinak výsledek s tokenem (lze-li potvrdit). Neověřené zařízení
     * hlásí jako prodej ([ZarizeniNeovereneException] → rollback, nic se nezapíše).
     */
    fun PokladnaDb.overCasBezProdeje(): ProdejVysledek<Nothing>? {
        check(core.driver.currentTransaction() != null) { "overCas jen v zápisové transakci" }
        core.overZarizeniProProdej() // [MERGE] (c): stejné pořadí jako v predProdejem
        pokladna() ?: return ProdejVysledek.Nenakonfigurovano // bez pokladny žádný token (např. OVERIT_DATUM)
        return hodinyBezAuditu(core.ted())
    }

    /**
     * Potvrzení času obsluhou (P2 A, P1 A; kap. 4.5): verdikt se přepočítá s čerstvým časem; zapíše se jen
     * při stejném důvodu, který lze potvrdit, a |teď − token| ≤ 600 s. Jinak nový verdikt s novým tokenem.
     */
    @Suppress("ReturnCount") // není co potvrzovat / neplatný token / zapsáno
    fun PokladnaDb.potvrdCas(
        token: TokenPotvrzeni,
        potvrzeno2a: (PotvrzeniOdchylky) -> Unit = {},
    ): ProdejVysledek.NeverohodnyCas? {
        val ted = core.ted()
        // v == null: čas je teď věrohodný, není co potvrzovat
        val v = KontrolaHodin.vyhodnot(ted, vstupyHodin(ted, cas = vstupCasu(ted))) as? VerdiktHodin.Neverohodne
            ?: return null
        val platny = !token.testovaci && token.prostredi == core.prostredi && v.duvod == token.duvod && v.potvrditLze &&
            abs(ted - token.ted) <= OKNO_TOKENU_S && souhlasiOdchylka(v, token)
        if (!platny) return neverohodnyCas(v, ted)
        val s = ciselnaRadaQueries.snimekId().executeAsOne()
        val o = v.odchylkaMs
        if (v.duvod == DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS && o != null) {
            AuditProdeje.potvrzeniOdchylky(this, ted, s.idT, s.idC, o, v.kotvaPokusId, v.kryje)
            val id = udalostQueries.posledniTypu(TypUdalosti.NEVEROHODNY_CAS).executeAsOne().id
            potvrzeno2a(PotvrzeniOdchylky(id, ted, o, spotrebovano = false)) // paměť až po commitu (volající)
        } else {
            AuditProdeje.potvrzeniCasu(this, v.duvod, ted, s.idT, s.idC, v.mez)
        }
        return null
    }

    /** 2a: potvrzení platí jen pro tutéž odchylku (±120 s) a stejná kryta pravidla (docs/29 kap. 4.2). */
    private fun souhlasiOdchylka(v: VerdiktHodin.Neverohodne, token: TokenPotvrzeni): Boolean {
        if (v.duvod != DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS) return true
        val o = v.odchylkaMs
        val t = token.odchylkaMs
        return o != null && t != null && abs(o - t) <= VypocetCasu.TOLERANCE_POTVRZENI_MS && v.kryje == token.kryje
    }

    /**
     * Kontrola hodin pro volbu Z a první konfiguraci (docs/25 kap. 4.3, 6.3): stejná pravidla jako prodej, navíc
     * rok odložených DB z tokenu volby ([rokOdl]; `zvolZ` odmítne `rok(teď) <` rok odložených). Rozhodují jen
     * **nepotvrditelné** důvody: potvrditelné (pravidla 3, 5 jen z vlastních čísel, 6) by volbu zablokovaly bez
     * tokenu (prodej při rozhodnutí stojí dřív, než token vznikne) – ověří je až první prodej po volbě.
     * Stavy řady a čas FS bere z čerstvého čtení trezoru před transakcí ([stavy], [casFs]; review 5b bezpecak 5),
     * ne ze snímku `StavRadyTrezor`.
     * @return důvod, nebo `null` = volbu lze zapsat
     */
    fun PokladnaDb.hodinyVolby(ted: Long, rokOdl: Int?, stavy: List<StavRady>, casFs: Long?): DuvodNeverohodnehoCasu? {
        val vstupy = vstupyHodin(ted, rokOdl, CerstvyTrezor(stavy, casFs))
        val v = KontrolaHodin.vyhodnot(ted, vstupy) as? VerdiktHodin.Neverohodne ?: return null
        return if (v.potvrditLze) null else v.duvod
    }

    /** Čerstvě přečtené stavy řady a čas FS (volba Z) místo snímku `StavRadyTrezor`. */
    private class CerstvyTrezor(val stavy: List<StavRady>, val casFs: Long?)

    private fun PokladnaDb.pokladna(): Pokladna? = konfiguraceQueries.pokladna().executeAsOneOrNull()?.let {
        Pokladna(it.eic_popl, it.id_jednotky.toInt(), it.id_pokl, it.cislo_zarizeni.toInt(), it.mezni_doba_ms)
    }

    /** Varování z verdiktu (kap. 4.2, 4.3): odlehlé roky (audit 1×/24 h) a minimální datum prostředí. */
    private fun PokladnaDb.varovaniCasu(v: VerdiktHodin.Ok, ted: Long): List<VarovaniProdeje> = buildList {
        v.odlehleRoky.sorted().forEach { r ->
            AuditProdeje.odchylkaCasu(this@varovaniCasu, r, ted)
            add(VarovaniProdeje.OdlehlyRokVTrezoru(r))
        }
        if (v.predMinimalnimDatem) add(VarovaniProdeje.PredMinimalnimDatem)
        v.odchylkaS?.let { add(VarovaniProdeje.OdchylkaCasu(it)) }
    }

    /**
     * Vstupy kontroly hodin (kap. 4.1) čtené v transakci; po potvrzení času podle snímku (kap. 4.5). [rokOdlNavic] =
     * rok odložených DB z tokenu volby Z (kap. 4.3; stejný filtr ≤ rok(teď) + 1).
     */
    private fun PokladnaDb.vstupyHodin(
        ted: Long,
        rokOdlNavic: Int? = null,
        cerstvy: CerstvyTrezor? = null,
        cas: VstupCasu? = null,
    ): VstupyHodin {
        val prod = core.prostredi == EetEnvironment.PRODUKCE
        val (casDb, rokDb) = vlastniZaznamy()
        val casFs = when {
            !prod -> null
            cerstvy != null -> cerstvy.casFs
            else -> stavRady.casFs
        }
        val stavy = if (!prod) emptyList() else cerstvy?.stavy ?: stavRady.stavy
        val rok = PragueTime.rok(ted)
        val rokPotvrzen = udalostQueries.posledniPotvrzeniRokuObsluhou().executeAsOneOrNull()
        return VstupyHodin(
            prostredi = core.prostredi,
            posledniCasDb = casDb,
            rokyVlastni = rokDb,
            datPrijOvereny = pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij,
            casFs = casFs,
            rokOdlozenych = listOfNotNull(rokOdlozenych(rok), rokOdlNavic?.takeIf { it <= rok + 1 }).maxOrNull(),
            stavyTrezoru = stavy,
            datumOvereno = prod && (casFs != null || datumOverenoVDb()),
            evidencePrazdna = ciselnaRadaQueries.evidencePrazdna().executeAsOne(),
            odhadFs = cas?.odhad,
            potvrzeniOdchylky = cas?.potvrzeni,
            poObnove = udalostQueries.idPosledniObnovy().executeAsOne() > 0L,
            rokPotvrzenObsluhou = rokPotvrzen != null,
            rokPotvrzenDo = rokPotvrzen?.let { MEZ.find(it.detail.orEmpty())?.groupValues?.get(1)?.toIntOrNull() },
            smazanyRok = udalostQueries.smazanyRok().executeAsOne().rok?.toInt(),
        )
    }

    /**
     * Poslední čas záznamu a nejvyšší rok čísel. Platí poslední potvrzení času: mimo kontrolu jsou jen záznamy
     * se `id ≤ idT` (`rowid ≤ idC`) a časem nad `t + 300` (rokem nad `rok(t)`); novější se počítají vždy.
     */
    private fun PokladnaDb.vlastniZaznamy(): Pair<Long?, Int?> {
        val q = ciselnaRadaQueries
        val p = udalostQueries.posledniTypuSPrefixem(TypUdalosti.NEVEROHODNY_CAS, AuditProdeje.PREFIX_POTVRZENO)
            .executeAsOneOrNull()?.detail?.let { SnimekPotvrzeni.parse(it) }
        if (p == null) {
            val cas = maxOrNull(q.posledniCasTrzeb().executeAsOne().max, q.posledniCasCisel().executeAsOne().max)
            return cas to q.maxRokCisel().executeAsOne().max?.toInt()
        }
        val mez = p.ted + KontrolaHodin.TOLERANCE_S
        val cas = listOfNotNull(
            q.posledniCasTrzebPo(p.idT).executeAsOneOrNull(),
            q.posledniCasTrzebDo(mez).executeAsOne().max,
            q.posledniCasCiselPo(p.idC).executeAsOneOrNull(),
            q.posledniCasCiselDo(mez).executeAsOne().max,
        ).maxOrNull()
        val rok = listOfNotNull(
            q.maxRokCiselPo(p.idC).executeAsOne().max,
            q.maxRokCiselDo(PragueTime.rok(p.ted).toLong()).executeAsOne().max,
        ).maxOrNull()?.toInt()
        return cas to rok
    }

    /** PRODUKCE, pravidlo 6: existuje přijatý pokus, nebo potvrzení `OVERIT_DATUM` (čas FS v trezoru zvlášť). */
    private fun PokladnaDb.datumOverenoVDb(): Boolean = pokusQueries.existujePrijato().executeAsOne() ||
        udalostQueries.posledniTypuSPrefixem(
            TypUdalosti.NEVEROHODNY_CAS,
            AuditProdeje.PREFIX_POTVRZENO + "duvod=${DuvodNeverohodnehoCasu.OVERIT_DATUM};",
        ).executeAsOneOrNull() != null

    /** Rok odložených DB: poslední volba Z v běhu a `rokOdl` z auditu volby (oponent 20). */
    private fun PokladnaDb.rokOdlozenych(rok: Int): Int? {
        // `rokOdl` z auditů před poslední obnovou ze zálohy se nebere (id, ne čas): patří starému telefonu
        val poObnove = udalostQueries.idPosledniObnovy().executeAsOne()
        val zAuditu = udalostQueries.auditVolbyOd(0).executeAsList().filter { it.id > poObnove }.mapNotNull { a ->
            a.detail?.split(';')?.firstOrNull { it.startsWith(ROK_ODL) }?.removePrefix(ROK_ODL)?.toIntOrNull()
        }
        // filtr ≤ rok(teď) + 1 na KAŽDOU hodnotu před max (D2): vadný rokOdl nesmí skrýt platný rok
        return (zAuditu + listOfNotNull(core.rokyOdlozenych)).filter { it <= rok + 1 }.maxOrNull()
    }

    private fun maxOrNull(a: Long?, b: Long?): Long? = listOfNotNull(a, b).maxOrNull()

    /** Snímek z auditu potvrzení času: `potvrzeno;duvod=…;ted=…;idT=…;idC=…`. */
    private class SnimekPotvrzeni(val ted: Long, val idT: Long, val idC: Long) {
        companion object {
            fun parse(detail: String): SnimekPotvrzeni? {
                val m = detail.split(';').mapNotNull { c -> c.split('=').takeIf { it.size == 2 } }
                    .associate { it[0] to it[1].toLongOrNull() }
                val t = m["ted"]
                val idT = m["idT"]
                val idC = m["idC"]
                return if (t == null || idT == null || idC == null) null else SnimekPotvrzeni(t, idT, idC)
            }
        }
    }

    companion object {
        const val MAX_PORADI = 9_999_999L

        /** `mez=<rok>` v detailu potvrzení odlehlého roku. */
        private val MEZ = Regex(";mez=([0-9]{4})")

        /** P2 A: platnost tokenu potvrzení. */
        const val OKNO_TOKENU_S = 600L
        private const val ROK_ODL = "rokOdl="
        private const val STO_LET = 100
        private const val CIFER_ROKU = 2
        private const val CIFER_PORADI = 7

        /** `RRZNNNNNNN` (R8) bez `String.format` (KMP); shodu s CHECK `printf` hlídá test. */
        fun formatPoradCis(rok: Int, z: Int, n: Long): String =
            (rok % STO_LET).toString().padStart(CIFER_ROKU, '0') + z + n.toString().padStart(CIFER_PORADI, '0')
    }
}
