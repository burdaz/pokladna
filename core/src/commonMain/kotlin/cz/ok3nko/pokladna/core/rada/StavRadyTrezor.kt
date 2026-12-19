@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.rada

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.OpravaTrezoru
import cz.ok3nko.pokladna.core.cas.ZapisCasuFs
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.KOD_TREZOR_VADNY
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.KrokZarizeni
import cz.ok3nko.pokladna.core.zarizeni.OperaceTrezoru
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Stav číselné řady v trezoru za běhu (docs/25 kap. 3.4) – **jen PRODUKCE**. Jediný soubor (vedle obalu
 * trezoru), který stav řady zapisuje (kontrola Z14c).
 *
 * - [nactiJednou] před 1. prodejem v běhu (single-flight, IO, mimo zápisový dispečer); neúspěch → audit
 *   `TREZOR_NEDOSTUPNY(op=STAVY;kod)` 1×/24 h, K5 (≥ 4 za 96 h bez ohledu na kód, evidence neprázdná, kód
 *   mimo přechodné) → [k5Cteni] a prodej stojí (`TREZOR_DLOUHODOBE`); jinak další prodej zkusí znovu;
 * - [podpora] `false` → prodej stojí (`TREZOR_BEZ_PODPORY`, fail-closed);
 * - [poCommitu]: paměť hned (na dispečeru), trezor sloučeně a asynchronně, jeden zápis naráz; chyba →
 *   `TREZOR_NEDOSTUPNY(op=ZAPIS_RADY;kod)` 1×/24 h a po K5 trvalé upozornění ([zapisDlouhodobe]), bez blokace;
 * - [dokonci] při zavření počká na rozběhnutý zápis (limit 2 s).
 */
@Suppress("TooManyFunctions") // stav řady a čas FS v trezoru (Z14c: jediné místo zápisu)
internal class StavRadyTrezor(
    private val trezor: BezpecnyTrezor,
    private val prostredi: EetEnvironment,
    private val scope: CoroutineScope,
    private val zapis: ZapisDb,
    private val ted: () -> Long,
    private val log: Logger?,
    /** Po změně [zapisDlouhodobe] nebo [k5Cteni] (přepočet upozornění, na dispečeru). */
    private val poZmene: () -> Unit = {},
) : ZapisCasuFs {
    private val cteni = Mutex()
    private val zapisy = Mutex()

    @Volatile
    private var nacteno = false

    /** `null` = zatím nenačteno nebo výjimka; `false` = trezor stav řady nepodporuje. */
    @Volatile
    var podpora: Boolean? = null
        private set

    @Volatile
    private var nactene: Map<Pair<Int, Int>, Long> = emptyMap()

    @Volatile
    private var vBehu: Map<Pair<Int, Int>, Long> = emptyMap()

    private val casFsRef = AtomicReference<Long?>(null)

    /**
     * P1 A: čas FS – maximum z trezoru (načten se stavy) a z přijetí za běhu ([poPrijeti]). Mění se jen monotónně
     * (atomické `max`): pozdější načtení trezoru hodnotu z běhu nesníží (docs/28 nález 5).
     */
    val casFs: Long? get() = casFsRef.load()

    private fun casFsMax(c: Long?) {
        if (c == null) return
        casFsRef.update { s -> if (s == null || c > s) c else s }
    }

    @Volatile
    private var posledniZapisCasu: Job? = null

    /**
     * [ZapisCasuFs] (docs/28 kap. 13.4): jen PRODUKCE, `|dat_prij − teď| ≤ 300 s` + rezerva, rok 2026–2099. Paměť
     * hned (`max`), zápis do trezoru asynchronně (jeden naráz, s [zapisy]); chyba → `TREZOR_NEDOSTUPNY(op=ZAPIS_CASU)`
     * 1×/24 h. [dokonci] počká. Review PR 6 (bz 3): v PRODUKCI sám vyžaduje ověřený podpis odpovědi (`true`), aby
     * podmínku nešlo vynechat ve volajícím (PR 8).
     */
    @Suppress("ReturnCount") // podmínky zápisu času FS (kap. 13.4)
    override fun poPrijeti(datPrijS: Long, podpisOveren: Boolean?) {
        if (prostredi != EetEnvironment.PRODUKCE || podpisOveren != true) return
        if (abs(datPrijS - ted()) > MEZ_CASU_FS_S + REZERVA_CASU_FS_S) return
        if (PragueTime.rok(datPrijS) !in KontrolaHodin.ROK_MIN..KontrolaHodin.ROK_MAX) return
        casFsMax(datPrijS)
        spustZapis({ posledniZapisCasu = it }) { zapisCasu() }
    }

    /**
     * Spustí zápis do trezoru (jeden naráz). Úloha se předá do [zverejni] **dřív, než se spustí**: poslední zveřejněná
     * proto čte až po všech dřívějších změnách hodnoty v paměti a [dokonci] stačí počkat na ni. Při přiřazení až po
     * spuštění mohla souběžná pomalejší změna přepsat odkaz na úlohu s vyšší hodnotou a zavření by na ni nepočkalo.
     */
    private fun spustZapis(zverejni: (Job) -> Unit, zapis: suspend () -> Unit) {
        val uloha = scope.launch(start = CoroutineStart.LAZY) { zapisy.withLock { zapis() } }
        zverejni(uloha)
        uloha.start()
    }

    private suspend fun zapisCasu() {
        val c = casFs ?: return
        val w = withContext(Dispatchers.IO) { trezor.ulozCasFs(prostredi, c) }
        if (!w.ok) {
            log?.w { "Zápis času FS selhal: kód ${w.kod}" }
            auditAK5(OperaceTrezoru.ZAPIS_CASU, w.kod)
        }
    }

    /**
     * Poslední pokus o načtení trezoru v tomto běhu **selhal** (chyba, výjimka, časový limit); `false` = ještě nebyl
     * pokus, nebo byl úspěšný (i „čas FS nikdy nezapsán“ je úspěšné čtení). Q6 A (docs/32 kap. 3.10): stisk Zaplaceno
     * při restartu řady s nenačteným trezorem nese příznak neúplné kontroly hodin.
     */
    @Volatile
    var cteniSelhalo: Boolean = false
        private set

    /** Kód chyby čtení, která podle K5 blokuje prodej; `null` = neblokuje. */
    @Volatile
    var k5Cteni: Int? = null
        private set

    /** Kód trvale selhávajícího zápisu stavu (K5) → trvalé upozornění; `null` = v pořádku. */
    @Volatile
    var zapisDlouhodobe: Int? = null
        private set

    private val cekajici = AtomicReference<Map<Pair<Int, Int>, Long>>(emptyMap())

    @Volatile
    private var posledniZapis: Job? = null

    /** Maximum (rok, Z) = max(načteno z trezoru, zapsáno v běhu); `null` mimo PRODUKCI nebo bez záznamu. */
    fun maximum(rok: Int, z: Int): Long? {
        if (prostredi != EetEnvironment.PRODUKCE) return null
        val k = rok to z
        val a = nactene[k]
        val b = vBehu[k]
        return if (a == null) {
            b
        } else if (b == null) {
            a
        } else {
            maxOf(a, b)
        }
    }

    /** Všechny známé stavy (načtené ∪ zapsané v běhu) pro kontrolu hodin (kap. 4.3). */
    val stavy: List<StavRady>
        get() = (nactene.keys + vBehu.keys).mapNotNull { k ->
            maximum(k.first, k.second)?.let { StavRady(k.first, k.second, it) }
        }

    /** Limit čtení trezoru (oponent N1): zaseklý Keychain/KeyStore nesmí zablokovat prodej ani Zrušit. */
    internal var limitCteni: Duration = LIMIT_CTENI

    /** Rozběhnuté (nebo dokončené, dosud nepoužité) čtení trezoru – single-flight i přes vypršení limitu. */
    private var bezici: Deferred<Nacteni>? = null

    /** Rozběhnuté čtení pro testy (zastaralé čtení se po opravě zruší). */
    internal val bezicimCtenim: Deferred<*>? get() = bezici

    @Suppress("ReturnCount") // jen PRODUKCE, single-flight, zavírání, vypršení
    suspend fun nactiJednou() {
        if (prostredi != EetEnvironment.PRODUKCE || nacteno) return
        cteni.withLock {
            if (nacteno) return
            val blokovalo = k5Cteni != null
            val d = cteniKPouziti()
            val vysledek = try {
                // časovač v reálném čase mimo IO: vyčerpaný IO pool limit neobejde (ani testovací plánovač)
                withContext(Dispatchers.Default) { withTimeoutOrNull(limitCteni) { d.await() } }
            } catch (@Suppress("SwallowedException") e: CancellationException) {
                currentCoroutineContext().ensureActive() // zrušen volající → výjimka dál
                null
            }
            // zrušený scope core = zavírání: nic nehlásit (do K5 se nesmí započítat, D2)
            if (!scope.isActive) return
            if (vysledek == null) {
                nedostupne(KOD_CASOVY_LIMIT) // čtení dál běží; další volání počká na tentýž Deferred
                return
            }
            bezici = null
            pouzij(vysledek, blokovalo)
        }
    }

    /**
     * Single-flight (R1): běžící čtení se nespouští znovu; dokončené úspěšné (i pozdní) se použije. Dokončené
     * neúspěšné nebo zrušené se nahradí novým čtením (neúspěch → zkusí další prodej). Volat pod [cteni].
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun cteniKPouziti(): Deferred<Nacteni> {
        val b = bezici
        // běží → počkat na tentýž; dokončené → jen úspěch (pozdní výsledek)
        val pouzitelne = when {
            b == null || b.isCancelled -> false
            !b.isCompleted -> true
            else -> b.getCompleted() is Nacteni.Ok
        }
        if (pouzitelne) return checkNotNull(b)
        return scope.async(Dispatchers.IO) { cti() }.also { bezici = it }
    }

    private suspend fun pouzij(n: Nacteni, blokovalo: Boolean) {
        when (n) {
            is Nacteni.Chyba -> nedostupne(n.kod)

            is Nacteni.Ok -> {
                nactene = n.stavy.groupBy { it.rok to it.z }.mapValues { (_, l) -> l.maxOf { it.posledni } }
                casFsMax(n.casFs)
                podpora = n.podpora
                k5Cteni = null
                cteniSelhalo = false
                nacteno = true
                // zotavení: blokující upozornění K5 musí zmizet hned (ne až po restartu)
                if (blokovalo) withContext(zapis.dispatcher) { poZmene() }
            }
        }
    }

    /** Výsledek čtení trezoru; stav se mění až v [nactiJednou] (pozdní úspěch se použije při dalším volání). */
    private sealed interface Nacteni {
        class Ok(val podpora: Boolean, val stavy: List<StavRady>, val casFs: Long?) : Nacteni

        class Chyba(val kod: Int) : Nacteni
    }

    /** Přečte podporu, stavy a čas FS (blokující, IO). */
    @Suppress("ReturnCount") // každé čtení trezoru může skončit nedostupností
    private fun cti(): Nacteni {
        val p = trezor.podporujeStavRady ?: return Nacteni.Chyba(KOD_VYJIMKA_TREZORU)
        if (!p) return Nacteni.Ok(podpora = false, stavy = emptyList(), casFs = null)
        val s = when (val r = trezor.stavyRady(prostredi)) {
            is Trezor.Nalezeno -> r.hodnota
            Trezor.Chybi -> emptyList()
            is Trezor.Nedostupny -> return Nacteni.Chyba(r.kod)
        }
        val c = when (val r = trezor.casFs(prostredi)) {
            is Trezor.Nalezeno -> r.hodnota
            Trezor.Chybi -> null
            is Trezor.Nedostupny -> return Nacteni.Chyba(r.kod)
        }
        return Nacteni.Ok(podpora = true, stavy = s, casFs = c)
    }

    /**
     * Oprava vadného souboru stavu (docs/32 kap. 3.4), jen PRODUKCE. Pod zámky čtení i zápisu stav trezoru **znovu
     * přečte**; není-li `KOD_TREZOR_VADNY`, `NeniCo`. Jinak `odlozVadnyStav`, audit **s výsledkem**
     * (`op=OPRAVA;kod=…;vysledek=OK|SELHALO`, zapíše se i při selhání, nepočítá se do K5) a zapomenutí načtení
     * (další prodej načte prázdný stav). Z DB se stav nedoplňuje.
     */
    @Suppress("ReturnCount") // jen PRODUKCE / zavřeno / zámky s limitem / výsledek
    suspend fun oprav(): OpravaTrezoru {
        if (prostredi != EetEnvironment.PRODUKCE) return OpravaTrezoru.NeniCo
        if (!scope.isActive) return OpravaTrezoru.Selhalo(KOD_VYJIMKA_TREZORU) // core se zavírá: nic nepřejmenovat
        // jeden společný limit pro zámky i čtení (< `BranaDb.LIMIT_CEKANI` zavření); samotné přejmenování ho nečerpá
        val konec = TimeSource.Monotonic.markNow() + limitCteni
        if (!zamkni(cteni, konec)) return OpravaTrezoru.Selhalo(KOD_CASOVY_LIMIT)
        val vysledek = try {
            if (!zamkni(zapisy, konec)) return OpravaTrezoru.Selhalo(KOD_CASOVY_LIMIT)
            try {
                opravaPodZamky(konec)
            } finally {
                zapisy.unlock()
            }
        } finally {
            cteni.unlock()
        }
        // varianta A (autor): maxima z paměti TOHOTO běhu (nikdy z DB) jsou už v `cekajici`; zapsat do nového souboru
        if (vysledek == OpravaTrezoru.Ok) spustZapis({ posledniZapis = it }) { zapisCekajici() }
        return vysledek
    }

    /**
     * Pod zámky: znovu přečíst (s limitem), pak **přejmenování a audit s výsledkem v jedné zápisové operaci**
     * (`zapis.zapis`: brána se ověří těsně před přejmenováním – zavřená DB = `Selhalo` bez přejmenování – a zavření
     * driveru počká na rozběhnutý zápis, takže přejmenování bez auditu nenastane). Přejmenování nemá limit.
     */
    @Suppress("ReturnCount") // NeniCo / limit / zavřeno / selhání / Ok
    private suspend fun opravaPodZamky(konec: TimeSource.Monotonic.ValueTimeMark): OpravaTrezoru {
        val znovu = ctiSLimitem(konec) ?: return OpravaTrezoru.Selhalo(KOD_CASOVY_LIMIT)
        if (znovu is Trezor.Nedostupny && znovu.kod == KOD_VYJIMKA_TREZORU) {
            return OpravaTrezoru.Selhalo(KOD_VYJIMKA_TREZORU) // zrušené čtení (zavírání) nebo výjimka trezoru
        }
        val kod = (znovu as? Trezor.Nedostupny)?.kod?.takeIf { it == KOD_TREZOR_VADNY }
            ?: return OpravaTrezoru.NeniCo
        var prejmenovano = false
        val ok = try {
            withContext(NonCancellable) {
                zapis.zapis {
                    val odlozeno = trezor.odlozVadnyStav(prostredi)
                    prejmenovano = odlozeno
                    udalostQueries.zapsat(ted(), TypUdalosti.TREZOR_NEDOSTUPNY, detailOpravy(kod, odlozeno))
                    odlozeno
                }
            }
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // zavřená DB (brána) nebo selhání zápisu: bez přejmenování, resp. transakce vrácena
            log?.w { "Oprava trezoru nepovedla: ${e::class.simpleName}" }
            if (prejmenovano) odlozenoBezAuditu(kod)
            return OpravaTrezoru.Selhalo(KOD_VYJIMKA_TREZORU)
        }
        if (!ok) return OpravaTrezoru.Selhalo(kod)
        // maxima z tohoto běhu (načtená z trezoru v běhu ∪ přidělená v běhu; nikdy DB) → do nového souboru
        val maxima = stavy.associate { (it.rok to it.z) to it.posledni }
        cekajici.update { m -> maxima.entries.fold(m) { a, (k, n) -> a + (k to maxOf(n, a[k] ?: 0)) } }
        zapomenNacteni()
        return OpravaTrezoru.Ok
    }

    private fun detailOpravy(kod: Int, ok: Boolean) =
        KrokZarizeni.detail(OperaceTrezoru.OPRAVA, kod) + ";vysledek=" + if (ok) "OK" else "SELHALO"

    /**
     * Soubor je přejmenovaný, ale zápis (INSERT/COMMIT) selhal: log chyby (bez cesty), best-effort audit v samostatné
     * zápisové operaci a zapomenutí načtení jako po `Ok` (K5 nezůstane do restartu). Volající vrací `Selhalo`.
     */
    private suspend fun odlozenoBezAuditu(kod: Int) {
        log?.e { "Oprava trezoru: vadný soubor odložen bez auditu" }
        try {
            withContext(NonCancellable) {
                zapis.zapis { udalostQueries.zapsat(ted(), TypUdalosti.TREZOR_NEDOSTUPNY, detailOpravy(kod, true)) }
            }
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            log?.w { "Best-effort audit opravy trezoru selhal: ${e::class.simpleName}" }
        }
        zapomenNacteni()
    }

    /** Po odložení souboru: zrušit zastaralé čtení, zapomenout načtení a K5 z čtení (další prodej čte znovu). */
    private suspend fun zapomenNacteni() {
        val blokovalo = k5Cteni != null
        bezici?.cancel()
        bezici = null
        nacteno = false
        nactene = emptyMap()
        podpora = null
        k5Cteni = null
        // `cteniSelhalo` se NEnuluje: vynuluje ho až úspěšné čtení (Q6 A: kontrola hodin proběhla bez trezoru)
        if (blokovalo) withContext(NonCancellable + zapis.dispatcher) { poZmene() }
    }

    /**
     * Čtení stavů do [konec] (odděleně od volajícího, v reálném čase); `null` = vypršelo. Zrušení čtení zevnitř
     * (zavírání core) při nezrušeném volajícím = `Nedostupny(KOD_VYJIMKA_TREZORU)`.
     */
    private suspend fun ctiSLimitem(konec: TimeSource.Monotonic.ValueTimeMark): Trezor<List<StavRady>>? {
        val d = scope.async(Dispatchers.IO) { trezor.stavyRady(prostredi) }
        return try {
            withContext(Dispatchers.Default) { withTimeoutOrNull(zbyva(konec)) { d.await() } }
        } catch (@Suppress("SwallowedException") e: CancellationException) {
            currentCoroutineContext().ensureActive() // zrušen volající → výjimka dál
            Trezor.Nedostupny(KOD_VYJIMKA_TREZORU)
        }
    }

    private fun zbyva(konec: TimeSource.Monotonic.ValueTimeMark): Duration =
        (konec - TimeSource.Monotonic.markNow()).coerceAtLeast(Duration.ZERO)

    /**
     * Zámek do [konec] v reálném čase; `false` = nezískán (zaseklé čtení nebo zápis drží zámek). `tryLock` nemá
     * vlastníka, takže lze získat v jiném kontextu a uvolnit ve volající korutině.
     */
    private suspend fun zamkni(m: Mutex, konec: TimeSource.Monotonic.ValueTimeMark): Boolean =
        withContext(Dispatchers.Default) {
            while (!m.tryLock()) {
                if (konec.hasPassedNow()) return@withContext false
                delay(POLL_ZAMKU_MS)
            }
            true
        }

    /** Neúspěšné načtení: audit 1×/24 h a K5 (bezpecak S3, N-2.3). DB zavřená → jen log. */
    private suspend fun nedostupne(kod: Int) {
        log?.w { "Stav řady v trezoru nedostupný: kód $kod" }
        cteniSelhalo = true
        val blokuje = auditAK5(OperaceTrezoru.STAVY, kod) && kod !in trezor.prechodneKody
        if (blokuje && k5Cteni == null) {
            k5Cteni = kod
            withContext(zapis.dispatcher) { poZmene() }
        }
    }

    /** Audit `TREZOR_NEDOSTUPNY` 1×/24 h; vrací, zda chyba trvá podle K5 (≥ 4 za 96 h, evidence neprázdná). */
    private suspend fun auditAK5(op: OperaceTrezoru, kod: Int): Boolean = try {
        val t = ted()
        zapis.zapis {
            val detail = KrokZarizeni.detail(op, kod)
            val posledni = udalostQueries.posledniTypuSDetailem(TypUdalosti.TREZOR_NEDOSTUPNY, detail)
                .executeAsOneOrNull()
            if (posledni == null || posledni <= t - KrokZarizeni.DEN_S || posledni > t) {
                udalostQueries.zapsat(t, TypUdalosti.TREZOR_NEDOSTUPNY, detail)
            }
            val pocet = udalostQueries.pocetTypuSPrefixemOd(
                TypUdalosti.TREZOR_NEDOSTUPNY,
                "op=$op;",
                t - KrokZarizeni.K5_OKNO_S,
            ).executeAsOne()
            pocet >= KrokZarizeni.K5_POCET && !ciselnaRadaQueries.evidencePrazdna().executeAsOne()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // audit je doplněk: zavřená nebo poškozená DB (DbZavrena, CORRUPT) nesmí shodit prodej ani zápis
        log?.w { "Audit trezoru selhal: ${e::class.simpleName}" }
        false
    }

    /**
     * Po commitu přidělení (jen PRODUKCE, rok = rok(ted) přidělení): paměť ihned, zápis do trezoru sloučeně
     * a asynchronně ve scope core. Volat na zápisovém dispečeru.
     */
    fun poCommitu(s: StavRady) {
        require(prostredi == EetEnvironment.PRODUKCE) { "Stav řady jen v PRODUKCI" }
        // bezpecak 3: rok přidělení (≤ rok(teď) – přidělení těsně před půlnocí 31. 12. zapisuje starý rok)
        require(s.rok in KontrolaHodin.ROK_MIN..KontrolaHodin.ROK_MAX && s.rok <= PragueTime.rok(ted())) {
            "Rok stavu řady"
        }
        val k = s.rok to s.z
        vBehu = vBehu + (k to maxOf(s.posledni, vBehu[k] ?: 0))
        cekajici.update { m -> m + (k to maxOf(s.posledni, m[k] ?: 0)) }
        spustZapis({ posledniZapis = it }) { zapisCekajici() }
    }

    private suspend fun zapisCekajici() {
        val davka = cekajici.exchange(emptyMap())
        for ((k, n) in davka) {
            val w = withContext(Dispatchers.IO) { trezor.ulozStavRady(prostredi, StavRady(k.first, k.second, n)) }
            val dlouhodobe = if (w.ok) {
                null
            } else {
                log?.w { "Zápis stavu řady selhal: kód ${w.kod}" }
                w.kod.takeIf { auditAK5(OperaceTrezoru.ZAPIS_RADY, it) } ?: zapisDlouhodobe
            }
            if (dlouhodobe != zapisDlouhodobe) {
                zapisDlouhodobe = dlouhodobe
                runCatching { withContext(zapis.dispatcher) { poZmene() } }
            }
        }
    }

    /** Zavření: počká na rozběhnutý zápis stavu a času FS (limit 2 s, docs/25 kap. 3.4, docs/28 kap. 13.4). */
    suspend fun dokonci() {
        val j = listOfNotNull(posledniZapis, posledniZapisCasu)
        if (j.isEmpty()) return
        if (withTimeoutOrNull(LIMIT_DOKONCENI) { j.forEach { it.join() } } == null) {
            log?.w { "Zápis stavu řady nedoběhl do zavření" } // i čas FS (docs/28 kap. 13.4)
        }
    }

    companion object {
        val LIMIT_DOKONCENI = 2.seconds

        /** docs/28 kap. 13.4: mez shody `dat_prij` s hodinami (= pravidlo 4 `KontrolaHodin`, bz 3). */
        const val MEZ_CASU_FS_S = 300L

        /** Rezerva na dobu mezi odpovědí a zápisem. */
        const val REZERVA_CASU_FS_S = 5L

        /** Oponent N1: limit čtení trezoru před prodejem; vypršení = nedostupný trezor (audit, K5). */
        val LIMIT_CTENI = 3.seconds

        /** Kód `TREZOR_NEDOSTUPNY` pro vypršení [LIMIT_CTENI] (odlišný od výjimky trezoru). */
        const val KOD_CASOVY_LIMIT: Int = Int.MIN_VALUE + 1

        private const val POLL_ZAMKU_MS = 10L
    }
}
