package cz.ok3nko.pokladna.core.fronta

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.DruhChybyPripravy
import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.HlidaniCasu
import cz.ok3nko.pokladna.core.cas.PrijetiFs
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Fronta EET jedné DB (docs/28 kap. 6). Invarianty kap. 6.1 (normativní): (1) jediná dlouhodobá korutina dávky
 * ([davkovac]); (2) stav požadavků jen pod jedním zámkem ([stavZamek]); (3) zrušení volajícího neruší dávku ani HTTP;
 * (4) nikdo nečeká navždy (`finally` smyčky); (5) vlastní limit volajícího se dodrží; (6) [zastavAPockej] ruší
 * pokus jen
 * po limitu. Pokus: T4 v `NonCancellable` → podpis ([PodpisProcesu]) → `jeCerstva` → `odesli` → klasifikace → zápis
 * T5–T7 v `NonCancellable`. Brána B-2 ([PolitikaProstredi]) se vyhodnotí před T4; `core` nikdy nezavolá
 * `vytvor(PRODUKCE)` ani podepisovač při zavřené bráně.
 */
@Suppress("TooManyFunctions", "LargeClass", "LongParameterList") // automat fronty podle docs/28 kap. 6 na jednom místě
internal class FrontaEet(
    private val prostredi: EetEnvironment,
    private val rezim: RezimDb,
    private val zapis: ZapisDb,
    private val brana: BranaDb,
    db: PokladnaDb,
    private val zdravi: StateFlow<ZdraviDb>,
    private val p: ParametryEet,
    private val hodiny: Hodiny,
    hlidani: HlidaniCasu,
    private val casFs: () -> Long?,
    zmeny: Flow<Unit>,
    existujiOdlozene: () -> Boolean,
    private val scope: CoroutineScope,
    logger: Logger?,
    /** v2.1, bz 1: jediný zdroj `podpisOveren` (Z18); bez výchozí hodnoty – `PokladnaCore` předá `zdrojOvereniPro`. */
    private val zdrojOvereni: ZdrojOvereniPodpisu,
    n: NastaveniFronty = NastaveniFronty(),
) : EetFronta {
    private val log = logger?.withTag(Tagy.FRONTA)
    private val realnyCas = n.realnyCas
    private val uuid = n.uuid
    private val podpis = n.podpis
    private val pasivni: Boolean = n.pasivni

    /** Jen testy (review PR 6, bz 1): zdroj ověření podpisu, který fronta skutečně používá. */
    internal val pouzityZdrojOvereni: ZdrojOvereniPodpisu get() = zdrojOvereni
    internal val backoff = BackoffGlobalni(hodiny, n.nahoda)
    internal val verze: Int get() = p.verzeAplikace
    internal val repo = RepozitarFronty(zapis, brana, db, hodiny::ted, p.verzeAplikace, n.nahoda, hlidani, logger)

    /** B-2 (kap. 10.2): vyhodnoceno jednou při vzniku fronty; otevřená brána jen v testu (docs/37 kap. 10.3). */
    private val politika0: Blokace? = PolitikaProstredi.vyhodnot(prostredi, rezim, n.branaB2OtevrenaTest)

    /** Trvalé `PROSTREDI_NEPOVOLENO` v paměti (odesílač jiného prostředí, IAE z `vytvor`, cizí alias – bz 12). */
    @Volatile
    private var nepovoleno = false

    @Volatile
    private var odesilacCache: EetOdesilac? = null
    private val odesilacZamek = Mutex()

    /** Registr běžících pokusů (kap. 4.1, v3.1): **jen na `zapis.dispatcher`**. */
    private val bezici = mutableSetOf<Long>()

    /** Jen testy (FrontaObnovaTest): hned po návratu z T4, nesmí vyhodit výjimku; v produkci `null`. */
    @Volatile
    internal var hakPoZabrani: ((Job?) -> Unit)? = null

    /** Počítadlo doběhnutí (kap. 11.2): první pokusy, interní zařazení, audity – ne dávka a ne podpis. */
    private val sledovane = SupervisorJob(scope.coroutineContext[Job])

    // ---------------------------------------------------------------- kap. 6.1: požadavky a úloha dávky

    private class Pozadavek(
        val id: Long,
        val spoustec: Spoustec,
        /** Absolutní monotónní konec (založení + limit); `null` = bez limitu. */
        val konecMs: Long?,
        /** `null` = interní požadavek ([zaradit]), nikdo nečeká. */
        val vysledek: CompletableDeferred<VysledekDavky>?,
    )

    private class Prujezd(val spoustec: Spoustec, val ids: Set<Long>)

    private sealed interface Efektivni {
        data object NikdoNeceka : Efektivni

        data object BezLimitu : Efektivni

        class Do(val konecMs: Long) : Efektivni
    }

    private val stavZamek = Mutex()
    private val cekajici = LinkedHashMap<Long, Pozadavek>() // JEN pod stavZamek
    private var posledniId = 0L // JEN pod stavZamek
    private var zastaveno = false // JEN pod stavZamek
    private var ukonceno = false // JEN pod stavZamek

    /** Kopie [zastaveno] pro čtení bez zámku (odesliJednu, odesliPrvni). */
    @Volatile
    private var zastavenoPamet = false

    /** Probíhá průchod dávky (StavFronty.aktivni). */
    @Volatile
    internal var pruchodBezi = false
        private set

    /** Počet průchodů (testy: jediná korutina dávky). */
    @Volatile
    internal var pruchodu = 0
        private set

    private val probud = Channel<Unit>(Channel.CONFLATED)

    /** Přepočet `StavFronty`, `stavTrzby`, časovač (kap. 8, 7.4). */
    internal val prepocet =
        PrepocetStavu(this, repo, hodiny, prostredi, p.planovac, casFs, zmeny, zdravi, existujiOdlozene, scope, log)

    /**
     * Jediná dlouhodobá korutina dávky (v3.1, F9); vzniká jednou v [spust]. v3.2 N4: bez [sledovane];
     * [zastavAPockej] ji ukončí přes `zastaveno` + `probud.close()`.
     */
    @Volatile
    internal var davkovac: Job? = null
        private set

    override val stav: StateFlow<StavFronty> get() = prepocet.stav

    /** Pasivní fronta (`NastaveniFronty.pasivni`, jen testy) přepočet nespouští: vrací [stav]. */
    override suspend fun aktualniStav(): StavFronty = if (pasivni) stav.value else prepocet.cerstvy()

    /** Jen testy: přepočet stavu hned (posun hodin bez změny DB) a nejbližší probuzení časovače. */
    internal suspend fun prepocitejStav() = prepocet.prepocitej()
    internal val dalsiProbuzeni: Long? get() = prepocet.dalsiProbuzeni

    /**
     * Spuštění dávky a přepočtu – `PokladnaCore` ho volá až po posledním kroku otevření, který může selhat
     * (nezdařené otevření tak po sobě nenechá běžící korutiny). Volá se jednou.
     */
    internal fun spust() {
        if (davkovac != null) return
        davkovac = scope.launch { smycka() }
        if (!pasivni) prepocet.spust()
    }

    override fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby> = prepocet.stavTrzby(id.hodnota)

    @Suppress("ReturnCount") // neaktivní, zastaveno, výsledek (kap. 6.1)
    override suspend fun zpracuj(spoustec: Spoustec, limit: Duration?): VysledekDavky {
        neaktivni()?.let { return VysledekDavky.Neaktivni(it) }
        if (spoustec == Spoustec.SIT) backoff.zrusPoNedoruceni()
        // op 8: nekonečný limit = bez limitu (jinak přetečení → hned Limit)
        val konecMs = limit?.takeIf { it.isFinite() }?.let { hodiny.monotonicMs() + it.inWholeMilliseconds }
        val p = stavZamek.withLock {
            // v3.2 N1, N2: kontrola stavu i přidělení id pod týmž zámkem
            if (zastaveno || ukonceno) return VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO)
            Pozadavek(++posledniId, spoustec, konecMs, CompletableDeferred()).also { cekajici[it.id] = it }
        }
        val vysledek = checkNotNull(p.vysledek)
        probud.trySend(Unit)
        return try {
            // v3.2 N3: vlastní limit volajícího platí i při souběžném požadavku bez limitu
            val cekat = konecMs?.let { it - hodiny.monotonicMs() - REZERVA_VOLAJICIHO_MS }
            val v = if (cekat == null) {
                vysledek.await()
            } else {
                withTimeoutOrNull(cekat.coerceAtLeast(0).milliseconds) { vysledek.await() }
            }
            v ?: run {
                // vypršel vlastní limit: odebrat jen svůj požadavek; dokončil-li ho průchod mezitím, platí
                // jeho výsledek
                stavZamek.withLock { cekajici.remove(p.id) }
                if (vysledek.isCompleted) vysledek.await() else VysledekDavky.Limit
            }
        } catch (e: CancellationException) {
            // zrušení volajícího NIKDY neruší dávku ani HTTP: jen odebere vlastní požadavek (týž zámek)
            withContext(NonCancellable) { stavZamek.withLock { cekajici.remove(p.id) } }
            // op v3 5: CE, která nepatří volajícímu (volající sám zrušený není), se nevydává
            if (currentCoroutineContext().isActive) VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO) else throw e
        }
    }

    /** Interní požadavek bez čekání (doslání po `PRIJATO`, časovač N14): do efektivního limitu jako „bez limitu“. */
    internal fun zaradit(s: Spoustec) {
        scope.launch(sledovane) {
            stavZamek.withLock {
                if (zastaveno || ukonceno) return@launch // v3.2 N4: po zastavení nic nevkládá
                val id = ++posledniId
                cekajici[id] = Pozadavek(id, s, null, null)
            }
            probud.trySend(Unit)
        }
    }

    private suspend fun smycka() {
        try {
            for (x in probud) {
                while (true) {
                    // začátek průchodu: zastaveno? spouštěč = nejsilnější mezi čekajícími
                    val prujezd = stavZamek.withLock {
                        if (zastaveno || cekajici.isEmpty()) {
                            null
                        } else {
                            Prujezd(nejsilnejsi(cekajici.values.map { it.spoustec }), cekajici.keys.toSet())
                        }
                    } ?: break
                    val v = pruchod(prujezd.spoustec)
                    // průchod skončil bez čekajících (NikdoNeceka) → výsledek se nikomu nedoručí
                    stavZamek.withLock {
                        for (id in prujezd.ids) cekajici.remove(id)?.vysledek?.complete(v ?: VysledekDavky.Hotovo)
                    }
                }
            }
        } finally {
            // v3.2 N1: zánik smyčky z jakékoli příčiny (zavri, chyba programu) → nikdo nevisí. Zánik jinak než přes
            // zastavAPockej (review PR 6, op 3 = bz 2) se promítne do StavFronty a zpracuj jako Neaktivni(CHYBA).
            withContext(NonCancellable) {
                val duvod = stavZamek.withLock {
                    ukonceno = true
                    val d = if (zastaveno) DuvodNeaktivity.ZAVRENO else DuvodNeaktivity.CHYBA
                    cekajici.values.forEach { it.vysledek?.complete(VysledekDavky.Neaktivni(d)) }
                    cekajici.clear()
                    d
                }
                if (duvod == DuvodNeaktivity.CHYBA) {
                    smyckaSelhala = true
                    log?.e { "Smyčka dávky skončila mimo zavírání" }
                    prepocet.podnet()
                }
            }
        }
    }

    /** Smyčka dávky skončila jinak než přes [zastavAPockej] (StavFronty: `Neaktivni(CHYBA)`). */
    @Volatile
    private var smyckaSelhala = false

    /**
     * Jeden průchod s obranou (op 4; review PR 6 op 3 = bz 2): dávka ani smyčka nikdy nespadnou – ani na `Error`
     * z platformního kódu (podepisovač, engine); `null` = nikdo nečeká.
     */
    private suspend fun pruchod(s: Spoustec): VysledekDavky? {
        pruchodBezi = true
        pruchodu++
        prepocet.podnet()
        return try {
            jednaDavka(s).also { v ->
                v?.let { log?.i { "Dávka $s: ${it::class.simpleName}" } }
                if (v == VysledekDavky.Hotovo || v == VysledekDavky.KonecPoOdmitnuti) planujBackoffTrzeb()
            }
        } catch (e: CancellationException) {
            // v3.2 N1: CE zevnitř bez zrušení této korutiny (např. TimeoutCancellationException) = Chyba, ne konec
            if (!currentCoroutineContext().isActive) throw e // skutečné zrušení: zavri() po limitu (T9)
            log?.e { "Dávka: ${e::class.simpleName}" }
            VysledekDavky.Chyba(e::class.simpleName ?: "?").also { planujPoChybe() }
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // dávka ani smyčka nikdy nespadne (op 4), ani na Error z platformy; jen simpleName (zpráva nese hodnoty)
            log?.e { "Dávka: ${e::class.simpleName}" }
            if (e is DbZavrenaException) {
                VysledekDavky.Neaktivni(neaktivni() ?: DuvodNeaktivity.ZAVRENO)
            } else {
                VysledekDavky.Chyba(e::class.simpleName ?: "?").also { planujPoChybe() }
            }
        } finally {
            pruchodBezi = false
            prepocet.podnet()
        }
    }

    /**
     * Review PR 6 (op 1): tržby v backoffu tržby (`dalsi_pokus_po`) se musí doslat samy – po `Hotovo`
     * a `KonecPoOdmitnuti` se naplánuje `min(dalsi_pokus_po) − teď` (nejméně 1 s). Chyba čtení jen do logu.
     */
    private suspend fun planujBackoffTrzeb() {
        minDalsiPokus()?.let { naplanuj(doBackoffu(it)) }
    }

    /**
     * Po `Chyba` (např. plné úložiště, docs/16 kap. 5.8) další průchod nejpozději za 1 min, i když žádná tržba nemá
     * termín nebo DB nejde číst: plánovač má jediný slot a bez plánu by tržby čekaly na jiný spouštěč. Dřívější jen
     * budoucí termín backoffu tržby; prošlý ne, jinak by se při trvalé chybě průchod opakoval každou sekundu.
     */
    private suspend fun planujPoChybe() {
        val termin = minDalsiPokus()?.takeIf { it > hodiny.ted() }?.let { doBackoffu(it) }
        if (neaktivni() == null) naplanuj(minOf(termin ?: 1.minutes, 1.minutes))
    }

    /** Nejbližší `dalsi_pokus_po`; `null` = žádná tržba v backoffu nebo chyba čtení (jen do logu). */
    private suspend fun minDalsiPokus(): Long? = try {
        repo.cti { trzbaQueries.minDalsiPokus().executeAsOne().pristi }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // jen plánování; DB zavřená nebo I/O
        log?.w { "Plán backoffu tržeb: ${e::class.simpleName}" }
        null
    }

    /** Doba do `dalsi_pokus_po` (nejméně 1 s). */
    private fun doBackoffu(dalsiPokusPo: Long): Duration = (dalsiPokusPo - hodiny.ted()).coerceAtLeast(1).seconds

    /** zavri() (kap. 11.3, v3.2 N4): před zavřením brány; smyčka skončí po aktuálním průchodu. */
    internal suspend fun zastavAPockej(limit: Duration = LIMIT_ZAVRENI) {
        stavZamek.withLock {
            zastaveno = true
            zastavenoPamet = true
        }
        probud.close()
        val d = davkovac
        if (d == null) {
            // nespuštěná fronta: nikdo nesmí viset (N1)
            stavZamek.withLock {
                ukonceno = true
                cekajici.values.forEach { it.vysledek?.complete(VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO)) }
                cekajici.clear()
            }
        }
        val dobehlo = withTimeoutOrNull(limit) {
            d?.join()
            pockejNaSledovane()
        }
        if (dobehlo == null) {
            log?.w { "Zavření: fronta nedoběhla v limitu, ruší se" }
            d?.cancelAndJoin() // T9 v odesliJednu ještě přes otevřenou bránu
            sledovane.cancelChildren()
            pockejNaSledovane()
        }
        prepocet.zastav()
    }

    private suspend fun pockejNaSledovane() {
        while (true) {
            val deti = sledovane.children.toList()
            if (deti.isEmpty()) return
            deti.forEach { it.join() }
        }
    }

    /** Efektivní limit před KAŽDOU tržbou (op v3 1): bez limitu (i interní) má přednost, jinak nejpozdější konec. */
    private suspend fun efektivniLimit(): Efektivni = stavZamek.withLock {
        when {
            cekajici.isEmpty() -> Efektivni.NikdoNeceka
            cekajici.values.any { it.konecMs == null } -> Efektivni.BezLimitu
            else -> Efektivni.Do(cekajici.values.maxOf { checkNotNull(it.konecMs) })
        }
    }

    // ---------------------------------------------------------------- kap. 6.2: dávka

    /** Stav jedné dávky (po sobě jdoucí výsledky). */
    private class StavDavky {
        var predchoziDocasna = false
        var neplatnych = 0
        var zastaralych = 0

        /** V průchodu byla 8 a po ní PRIJATO (N10 zrušil backoff tržby za kurzorem) → projít znovu od začátku. */
        var byla8 = false
        var znovuOdZacatku = false
    }

    private sealed interface Akce {
        data object Pokracovat : Akce

        class Konec(val vysledek: VysledekDavky) : Akce
    }

    @Suppress("ReturnCount", "CyclomaticComplexMethod") // pseudokód kap. 6.2
    private suspend fun jednaDavka(s: Spoustec): VysledekDavky? {
        neaktivni()?.let { return VysledekDavky.Neaktivni(it) }
        repo.uklidOsirelych { bezici.toSet() } // v3.1: před backoffem; snímek uvnitř zápisové operace (bz v3 4)
        if (s.respektujeBackoff) {
            backoff.zbyva()?.let { z ->
                naplanuj(z) // op 6: bezpečný obal plánovače
                return VysledekDavky.Backoff(z.inWholeMilliseconds)
            }
        }
        val timeout = timeoutOpakovani()
        var kurzor = Kurzor.ZACATEK
        val st = StavDavky()
        while (true) {
            when (val e = efektivniLimit()) {
                Efektivni.NikdoNeceka -> {
                    if (repo.cekajici() > 0) naplanuj(maxOf(backoff.zbyva() ?: Duration.ZERO, 1.minutes))
                    return null
                }

                is Efektivni.Do ->
                    if (e.konecMs - hodiny.monotonicMs() <
                        timeout + REZERVA_MS
                    ) {
                        return VysledekDavky.Limit
                    }

                Efektivni.BezLimitu -> Unit
            }
            val b = blokace()
            val automat = b.automat
            if (b.blokace.isNotEmpty() && !automat) {
                planBlokace(b)?.let { naplanuj(it) } // Q-4b-2 A: poslední akce průchodu
                return VysledekDavky.Blokovano(checkNotNull(b.hlavni))
            }
            val t = repo.dalsiKOdeslani(hodiny.ted(), kurzor, ignorujBackoff = s == Spoustec.RUCNE)
            if (t == null) {
                if (!st.znovuOdZacatku) return VysledekDavky.Hotovo.also { prepocet.podnet() }
                // review PR 6 (op 1): PRIJATO po 8 zrušilo backoff tržby (N10), která je už za kurzorem
                st.znovuOdZacatku = false
                st.byla8 = false
                kurzor = Kurzor.ZACATEK
                continue
            }
            val v = odesliJednu(t, s, timeout, priBlokaci = false)
            if (v !is Vysledek.Zastarala) kurzor = Kurzor(t.datTrzby, t.id) // u ZASTARALA hned znovu tatáž
            when (val a = poVysledku(v, st)) {
                Akce.Pokracovat -> if (automat && v !is Vysledek.Prijato) return VysledekDavky.Blokovano(Blokace.PODPIS)
                is Akce.Konec -> return a.vysledek
            }
        }
    }

    /** R5: opakování `max(mezni_doba_ms, 10 s)` v mezích 2–20 s. */
    internal suspend fun timeoutOpakovani(): Long = maxOf(
        repo.mezniDobaMs() ?: MEZNI_DOBA_VYCHOZI_MS,
        MIN_OPAKOVANI_MS,
    ).coerceIn(EetOdesilac.MIN_TIMEOUT_MS, EetOdesilac.MAX_TIMEOUT_MS)

    /** První pokus: `mezni_doba_ms` v mezích 2–20 s. */
    private suspend fun mezniDoba(): Long =
        (repo.mezniDobaMs() ?: MEZNI_DOBA_VYCHOZI_MS).coerceIn(EetOdesilac.MIN_TIMEOUT_MS, EetOdesilac.MAX_TIMEOUT_MS)

    internal fun politika(): Blokace? = if (nepovoleno) Blokace.PROSTREDI_NEPOVOLENO else politika0

    internal fun tedRef(datPrijOvereny: Long?): Long = Lhuty.tedRef(hodiny.ted(), casFs(), datPrijOvereny)

    /**
     * Podklady uzávěrky (docs/35 kap. 0.1a, 6.2): lhůty a blokace počítané **v téže transakci** jako součty uzávěrky,
     * se stejným `tedRef` jako [PrepocetStavu]. Jen čtení; volá se uvnitř zápisové transakce.
     */
    internal fun PokladnaDb.podkladyUzaverky(ted: Long): PodkladyUzaverky {
        val datPrij = pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij
        val ref = Lhuty.tedRef(ted, casFs(), datPrij)
        val c = trzbaQueries.souhrnCeka(ref).executeAsOne()
        val o = trzbaQueries.souhrnOdmitnute(ref).executeAsOne()
        val blokace = VyhodnoceniBlokaci.vyhodnot(with(repo) { snimek(politika()) }, ted, ref, verze).blokace
        return PodkladyUzaverky(
            c.pocet.toInt(),
            o.pocet.toInt(),
            (c.po24h + o.po24h).toInt(),
            (c.po48h + o.po48h).toInt(),
            blokace,
        )
    }

    /** Blokace čtené v probíhající transakci: roční mazání je porovná před a po (docs/48 kap. 2 bod 11). Jen čtení. */
    internal fun PokladnaDb.blokaceVTransakci(ted: Long): StavBlokaci {
        val datPrij = pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij
        val ref = Lhuty.tedRef(ted, casFs(), datPrij)
        return VyhodnoceniBlokaci.vyhodnot(with(repo) { snimek(politika()) }, ted, ref, verze)
    }

    /** Blokace z DB (kap. 5.1); `tedRef` z ověřeného času. */
    internal suspend fun blokace(): StavBlokaci {
        val (s, datPrij) = repo.cti {
            with(repo) { snimek(politika()) } to
                pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij
        }
        return VyhodnoceniBlokaci.vyhodnot(s, hodiny.ted(), tedRef(datPrij), p.verzeAplikace)
    }

    internal fun neaktivni(): DuvodNeaktivity? = when {
        rezim != RezimDb.PLNY -> DuvodNeaktivity.JEN_OVERENI
        zdravi.value == ZdraviDb.POSKOZENA -> DuvodNeaktivity.POSKOZENA
        zdravi.value == ZdraviDb.ZAVRENA -> DuvodNeaktivity.ZAVRENO
        smyckaSelhala -> DuvodNeaktivity.CHYBA
        else -> null
    }

    private fun naplanuj(d: Duration) {
        try {
            p.planovac.naplanuj(prostredi, d)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // plánovač je platformní kód (PR 7): jeho chyba frontu nezastaví
            log?.w { "Plánovač: ${e::class.simpleName}" }
        }
    }

    /**
     * Q-4b-2 A (autor 15. 12. 2026): doba do pokusu po blokaci `CERT_NEPOUZITELNY` kvůli `platny_od > teď` =
     * `platny_od` + [REZERVA_PLATNOSTI_OD_S] − `teď`, nejméně 1 s. [ted] = týž zdroj, se kterým se `platny_od`
     * porovnal (hodiny telefonu: `VyhodnoceniBlokaci`, T4 a trigger `pokus_vznik` přes `dat_odesl`).
     *
     * Plán se **obnovuje při každém blokovaném průchodu** (dávka, první pokus) – smlouva [PlanovacOdesilani] je
     * jeden slot s nahrazením, takže jiný `naplanuj` nebo posun hodin plán na `platny_od` přepíše. Smyčka nevzniká:
     * cíl je vždy v budoucnu a plán vzniká jen z průchodu. V blokovaném průchodu je plán ([planBlokace]) poslední
     * plánovací akcí. Časovač [PrepocetStavu] má `platny_od` jen jako hranici přepočtu stavu.
     */
    private fun doPlatnostiOd(platnyOd: Long, ted: Long = hodiny.ted()): Duration =
        (platnyOd + REZERVA_PLATNOSTI_OD_S - ted).coerceAtLeast(1).seconds

    /**
     * Plán blokovaného průchodu (dávka, R27; review Q-4b-2): `min` z plánu na `platny_od` ([doPlatnostiOd]) a zbytku
     * N14 (`podpisOd + N14 − teď`, jen při `PODPIS` v blokacích a dokud automatický pokus N14 ještě není povolen).
     * Dřívější probuzení vede k průchodu, který plán na pozdější cíl obnoví. Jiné blokace vlastní čas nemají
     * (`CERTIFIKAT_ODMITNUT`, `EIC`, `SYSTEMOVA`, `ODPOVED_PROSTREDI`, `PROSTREDI_NEPOVOLENO` uvolní zásah, import
     * nebo aktualizace); backoff tržeb nastává až po odeslání (plánuje [planujBackoffTrzeb] po `Hotovo`), globální
     * backoff vrací dávka před vyhodnocením blokací.
     */
    private fun planBlokace(b: StavBlokaci): Duration? {
        val ted = hodiny.ted()
        val n14 = b.podpisOd?.takeIf { Blokace.PODPIS in b.blokace && !b.automatickyPokusPovolen }
            ?.let { (it + VyhodnoceniBlokaci.N14_S - ted).coerceAtLeast(1).seconds }
        return listOfNotNull(b.cekaNaPlatnostOd?.let { doPlatnostiOd(it, ted) }, n14).minOrNull()
    }

    // ---------------------------------------------------------------- kap. 6.5: poVysledku

    @Suppress("CyclomaticComplexMethod", "LongMethod") // tabulka kap. 6.5
    private suspend fun poVysledku(v: Vysledek, st: StavDavky): Akce {
        val docasna = v is Vysledek.Docasna
        val predchoziDocasna = st.predchoziDocasna
        st.predchoziDocasna = docasna
        if (v !is Vysledek.Neplatna) st.neplatnych = 0
        if (v !is Vysledek.Zastarala) st.zastaralych = 0
        return when (v) {
            is Vysledek.Prijato -> {
                if (st.byla8) st.znovuOdZacatku = true
                backoff.reset()
                Akce.Pokracovat
            }

            Vysledek.UzBezi, Vysledek.UzOdeslano -> Akce.Pokracovat

            is Vysledek.Neplatna -> if (v.kriticka) {
                Akce.Konec(VysledekDavky.Blokovano(Blokace.ODPOVED_PROSTREDI))
            } else if (++st.neplatnych >= 2) {
                // O4 B: 2× po sobě nekritická → globální backoff, konec + audit 1×/24 h
                val z = backoff.poChybe(DruhBackoffu.NEPLATNA)
                repo.neplatnaOdpoved(v.duvod)
                naplanuj(z)
                Akce.Konec(VysledekDavky.Backoff(z.inWholeMilliseconds))
            } else {
                Akce.Pokracovat
            }

            is Vysledek.Docasna -> if (v.kod == Klasifikace.KOD_8 && !predchoziDocasna) {
                st.byla8 = true
                Akce.Pokracovat // K6
            } else {
                konecBackoff(DruhBackoffu.DOCASNA)
            }

            is Vysledek.Nedoruceno -> {
                if (v.duvod == DuvodPokusu.SIT && jeVyjimkaProgramu(v.text)) hlidejOpakovanySit()
                konecBackoff(DruhBackoffu.NEDORUCENO)
            }

            Vysledek.Prerusen -> konecBackoff(DruhBackoffu.NEDORUCENO)

            Vysledek.KlicDocasne -> {
                naplanuj(1.minutes)
                Akce.Konec(VysledekDavky.CekaNaOdemceni)
            }

            Vysledek.Zastarala -> if (++st.zastaralych >= MAX_ZASTARALA) {
                naplanuj(1.minutes)
                Akce.Konec(VysledekDavky.Backoff(1.minutes.inWholeMilliseconds))
            } else {
                Akce.Pokracovat
            }

            is Vysledek.LokalniChyba -> when (v.duvod) {
                DuvodPokusu.VELIKOST, DuvodPokusu.SESTAVENI -> Akce.Konec(VysledekDavky.Blokovano(Blokace.SYSTEMOVA))

                else -> {
                    naplanuj(N14)
                    Akce.Konec(VysledekDavky.Blokovano(Blokace.PODPIS))
                }
            }

            Vysledek.PodpisZaseknuty -> {
                naplanuj(N14)
                Akce.Konec(VysledekDavky.Blokovano(Blokace.PODPIS))
            }

            Vysledek.ChybaOdesli -> Akce.Konec(VysledekDavky.Blokovano(Blokace.SYSTEMOVA))

            is Vysledek.ZapisSelhal -> if (v.deterministicka) {
                Akce.Konec(VysledekDavky.Blokovano(Blokace.SYSTEMOVA))
            } else {
                naplanuj(1.minutes)
                Akce.Konec(
                    neaktivni()?.let { VysledekDavky.Neaktivni(it) } ?: VysledekDavky.Chyba("ZapisSelhal"),
                )
            }

            is Vysledek.Odmitnuto -> {
                // R29, kód 4 (R17), EIČ: blokaci odvodí DB
                val b = blokace().blokace.minByOrNull { it.priorita }
                Akce.Konec(b?.let { VysledekDavky.Blokovano(it) } ?: VysledekDavky.KonecPoOdmitnuti)
            }

            is Vysledek.Blokovano -> {
                v.planPlatnostOd?.let { naplanuj(it) } // Q-4b-2 A (T4)
                Akce.Konec(VysledekDavky.Blokovano(v.blokace))
            }

            Vysledek.PredOdeslanim, Vysledek.Zastaveno -> Akce.Konec(VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO))
        }
    }

    private fun konecBackoff(druh: DruhBackoffu): Akce {
        val z = backoff.poChybe(druh)
        naplanuj(z)
        prepocet.podnet()
        return Akce.Konec(VysledekDavky.Backoff(z.inWholeMilliseconds))
    }

    /**
     * Noční rozhodnutí (vstupy F10 (a), potvrdit autorem): po F10 skončí výjimka programu z výměny jako `SIT`
     * s popisem `IllegalArgumentException`/`IllegalStateException`. Opakuje-li se [OPAKOVANA_CHYBA_SIT_PRAH]× po sobě,
     * log E (upozornění nese `StavFronty.opakovanaChybaSite` dřív než R7 24 h).
     */
    private suspend fun hlidejOpakovanySit() {
        val opakovana = try {
            repo.cti { opakovanaChybaSite(this) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // jen diagnostika; DB zavřená nebo I/O frontu nezastaví
            log?.w { "Kontrola opakovaného SIT: ${e::class.simpleName}" }
            false
        }
        if (opakovana) log?.e { "Opakovaná chyba sítě s výjimkou programu ($OPAKOVANA_CHYBA_SIT_PRAH× po sobě)" }
    }

    // ---------------------------------------------------------------- kap. 6.3: jeden pokus

    @Suppress("ReturnCount", "LongMethod", "CyclomaticComplexMethod") // pseudokód kap. 6.3
    private suspend fun odesliJednu(t: TrzbaKOdeslani, s: Spoustec, timeoutMs: Long, priBlokaci: Boolean): Vysledek {
        if (t.prostredi != prostredi) { // R1 (ke 7, bz 12)
            trvaleNepovoleno("prostředí tržby")
            return Vysledek.Blokovano(Blokace.PROSTREDI_NEPOVOLENO)
        }
        politika()?.let { return Vysledek.Blokovano(it) } // B-2 před T4, bez I/O
        if (zastavenoPamet) return Vysledek.Zastaveno
        val odesilac = odesilac() ?: return Vysledek.Blokovano(Blokace.PROSTREDI_NEPOVOLENO)
        // Jen po vypršení limitu (op 2, ke 1). Cílené ověření Q-b: neplatí-li blokace PODPIS (pokus, který limit
        // přesáhl, byl zrušen a zapsán jako PRED_ODESLANIM, nebo obsluha blokaci uvolnila zásahem a podpis je dál
        // zaseknutý), smí ji tento pokus zapsat – jen mimo první pokus při jiné blokaci (pri_blokaci není relevantní,
        // op 1). Zapisuje se až ve větvi Zaseknuty podpisu (op 2: uvolní-li se podpis mezitím, pokus normálně
        // podepíše). Jinak bez pokusu (neposouvá N14).
        val zaznamenatZaseknuti = !priBlokaci && podpis.zaseknuty && Blokace.PODPIS !in blokace().blokace
        if (podpis.zaseknuty && !zaznamenatZaseknuti) return Vysledek.PodpisZaseknuty
        val cert = repo.aktivniCertifikat() ?: return Vysledek.Blokovano(Blokace.CERT_NEPOUZITELNY)
        val datPrij = repo.cti { pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij }
        if (cert.platnyDo <= tedRef(datPrij) + Lhuty.REZERVA_PLATNOSTI_S) {
            return Vysledek.Blokovano(Blokace.CERT_NEPOUZITELNY) // ke 8
        }
        if (!PolitikaProstredi.aliasOdpovida(cert.alias, cert.otiskSha256, prostredi)) { // bz 6
            trvaleNepovoleno("alias")
            return Vysledek.Blokovano(Blokace.PROSTREDI_NEPOVOLENO)
        }
        val datOdesl = realnyCas()
        if (cert.platnyOd > datOdesl) {
            // Q-4b-2 A: týž zdroj jako trigger pokus_vznik; plánuje poVysledku (poslední akce průchodu)
            return Vysledek.Blokovano(Blokace.CERT_NEPOUZITELNY, doPlatnostiOd(cert.platnyOd, datOdesl))
        }
        // T4 (op 1, v2.1): PŘESNĚ withContext(NonCancellable) – bez dispečeru; zabrat sám přepne na zapis.dispatcher
        val z = withContext(NonCancellable) {
            repo.zabrat(t, s, cert, datOdesl, priBlokaci, uuid()) { id -> bezici += id } // týž úsek jako commit T4
        }
        val pokus = when (z) {
            is Zabrani.Ok -> z.pokus
            Zabrani.UzBezi -> return Vysledek.UzBezi
            Zabrani.UzOdeslano -> return Vysledek.UzOdeslano
            Zabrani.Certifikat -> return Vysledek.Blokovano(Blokace.CERT_NEPOUZITELNY)
            is Zabrani.Selhalo -> return Vysledek.ZapisSelhal(z.deterministicka, ZapisFaze.PRED_T4)
        }
        hakPoZabrani?.invoke(currentCoroutineContext()[Job]) // jen testy: zrušení přesně na návratu z T4 (op 1)
        var odeslano = false // O9: true těsně před odesli
        var zapsano = false
        try {
            currentCoroutineContext().ensureActive() // zrušení po T4 → finally → PRED_ODESLANIM
            val h = TrzbaHlavicka(pokus.uuid, datOdesl, pokus.prvni, overeni = null) // fronta jen ostrý mód
            val pr = podpis.priprav {
                odesilac.priprav(p.klice.podepisovac(prostredi, cert.alias, cert.der), h, t.dataXml)
            }
            val zprava = when (pr) {
                PodpisVysledek.Limit -> {
                    zapsano = true
                    return lokalni(
                        pokus,
                        DuvodPokusu.PODPIS,
                        "podpis: limit",
                        Vysledek.LokalniChyba(DuvodPokusu.PODPIS),
                    )
                }

                PodpisVysledek.Zaseknuty -> {
                    // rozhodnutí autora 15. 12. 2026 (Q-b = A, op 5): pokus čekal na zámek podpisu a mezitím předchozí
                    // podpis přesáhl limit – nic se nepodepsalo ani neodeslalo → PRED_ODESLANIM (není relevantní pro
                    // blokace, neposouvá N14); blokaci PODPIS zakládá jen pokus, který limit sám přesáhl – nebo tento,
                    // pokud v DB chybí (zaznamenatZaseknuti, cílené ověření Q-b)
                    zapsano = true
                    return if (zaznamenatZaseknuti) {
                        lokalni(
                            pokus,
                            DuvodPokusu.PODPIS,
                            "podpis: zaseknuty",
                            Vysledek.LokalniChyba(DuvodPokusu.PODPIS),
                        )
                    } else {
                        lokalni(pokus, DuvodPokusu.PRED_ODESLANIM, null, Vysledek.PodpisZaseknuty)
                    }
                }

                is PodpisVysledek.Vyjimka -> {
                    zapsano = true
                    return lokalni(
                        pokus,
                        DuvodPokusu.PODPIS,
                        "podepisovac: " + pr.typ,
                        Vysledek.LokalniChyba(DuvodPokusu.PODPIS),
                    )
                }

                is PodpisVysledek.Ok -> when (val r = pr.priprava) {
                    is Priprava.Chyba -> {
                        zapsano = true
                        val d = duvod(r.druh)
                        val v = if (d ==
                            DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY
                        ) {
                            Vysledek.KlicDocasne
                        } else {
                            Vysledek.LokalniChyba(d)
                        }
                        return lokalni(pokus, d, r.popis, v)
                    }

                    is Priprava.Ok -> r.zprava
                }
            }
            if (!zprava.jeCerstva()) {
                zapsano = true
                return lokalni(pokus, DuvodPokusu.ZASTARALA, null, Vysledek.Zastarala)
            }
            val tedOdesl = hodiny.ted()
            val monoOdesl = hodiny.monotonicMs() // [DOH-8]
            odeslano = true // O9
            val o = try {
                odesilac.odesli(zprava, timeoutMs)
            } catch (e: CancellationException) {
                throw e // CE je podtřída ISE – první
            } catch (e: IllegalArgumentException) {
                zapsano = true
                return chybaOdesli(pokus, zprava, e, monoOdesl, odesilac.prostredi, timeoutMs)
            } catch (e: IllegalStateException) {
                zapsano = true
                return chybaOdesli(pokus, zprava, e, monoOdesl, odesilac.prostredi, timeoutMs)
            }
            // čas odpovědi hned po návratu z `odesli`, před ověřením podpisu a klasifikací (docs/29 kap. 10.1 bod 3)
            val tedOdpovedi = hodiny.ted()
            val monoOdpovedi = hodiny.monotonicMs()
            val podpisOveren: Boolean? = zdrojOvereni.overeno(o)
            logPodpisuOdpovedi(log, o, podpisOveren)
            val v = Klasifikace.vyhodnot(o, zprava.uuidZpravy, prostredi, podpisOveren)
            val prijeti = (v as? Vysledek.Prijato)?.let {
                PrijetiFs(
                    prostredi, pokus.id, t.id, datOdesl, it.datPrij, t.datTrzby, tedOdesl, monoOdesl, tedOdpovedi,
                    monoOdpovedi, it.varovani.map { w -> w.kod }.toSet(), fsNemohlVidet = pokus.prvni,
                    podpisOveren = podpisOveren,
                )
            }
            val w = repo.zapisVysledek(pokus, t, v, o, podpisOveren, prijeti, rezim == RezimDb.PLNY) { zdravi.value }
            zapsano = true
            logPokusu(t, pokus, w, o.result.httpStatus, o.result.transactionId, o.durationMillis)
            return w
        } finally {
            withContext(NonCancellable) {
                if (!zapsano) {
                    // T9 (O9 [F1]): před odesli → PRED_ODESLANIM (nic neodešlo), po zahájení → PRERUSENO
                    if (!odeslano) {
                        repo.lokalniTicho(
                            pokus.id,
                            DuvodPokusu.PRED_ODESLANIM,
                        )
                    } else {
                        repo.prerusitTicho(pokus.id)
                    }
                }
                // registr jen na dispečeru (kap. 4.1, v3.1)
                withContext(zapis.dispatcher) { bezici -= pokus.id }
            }
        }
    }

    /** T4a: přesně `withContext(NonCancellable)` bez dispečeru (jako T4). */
    private suspend fun lokalni(pokus: PokusZabrany, d: DuvodPokusu, text: String?, v: Vysledek): Vysledek =
        withContext(NonCancellable) { repo.lokalni(pokus, d, text, v) }

    /**
     * Výjimka z `odesli` (kap. 4.3, v3.1; předpokládá F10): rychlá (`< 1 s`, bez I/O) u zastaralé zprávy =
     * `ZASTARALA` (nic neodešlo); zastaralá po I/O = `PRERUSENO` bez `SYSTEMOVA`; čerstvá = [cerstvaChybaOdesli].
     */
    @Suppress("LongParameterList") // podklady rozlišení příčiny (kap. 4.3, Q-a)
    private suspend fun chybaOdesli(
        pokus: PokusZabrany,
        zprava: PripravenaZprava,
        e: Exception,
        monoOdesl: Long,
        odesilacProstredi: EetEnvironment,
        timeoutMs: Long,
    ): Vysledek {
        val trvani = hodiny.monotonicMs() - monoOdesl
        val cerstva = zprava.jeCerstva()
        return withContext(NonCancellable) {
            when {
                // Jednorázovost tu (ani jinde) dnes nastat nemůže: `zprava` je lokální v tomto pokusu a `odesli` se
                // na ni volá jen jednou; rychlá výjimka u zastaralé zprávy je tedy kontrola stáří před I/O.
                trvani < MEZ_BEZ_IO_MS && !cerstva -> repo.lokalni(
                    pokus,
                    DuvodPokusu.ZASTARALA,
                    null,
                    Vysledek.Zastarala,
                )

                !cerstva -> repo.chybaOdesli(pokus, systemova = false, v = Vysledek.Prerusen)

                else -> cerstvaChybaOdesli(pokus, zprava, e, odesilacProstredi, timeoutMs)
            }
        }
    }

    /**
     * Čerstvá zpráva a výjimka programu z `odesli` (rozhodnutí autora 15. 12. 2026, Q-a = A). Po F10 vyhazuje `odesli`
     * IAE/ISE jen z kontrol před I/O – toto volání nic neodeslalo (R24):
     * - **jednorázovost** (zpráva už byla odeslaná dřívějším voláním – mohla odejít) → `PRERUSENO` +
     *   `BLOKACE(SYSTEMOVA;zdroj=ODESLI)`, další pokus `prvni_zaslani = false`;
     * - jiná kontrola před I/O (prostředí, mezní doba, B-2) → `LOKALNI_CHYBA`/`SESTAVENI` (relevantní pro `SYSTEMOVA`,
     *   docs/16 5.3; audit `BLOKACE(zdroj=POKUS)` s verzí), další pokus `prvni_zaslani = true`.
     *
     * Rozlišení bez textu výjimky (Z18): jednorázovost je IAE, když ostatní kontroly před I/O prokazatelně platí
     * (prostředí odesílače = prostředí zprávy, mezní doba v mezích § 19, `jeCerstva` je přísnější než pojistka stáří).
     * Stojí to na pořadí kontrol v `KtorEetOdesilac.odesli` (prostředí → mezní doba → stáří → B-2 →
     * jednorázovost); jeho změna v `eet` vyžaduje revizi tohoto rozlišení. Krok hodin dozadu mezi `jeCerstva`
     * a pojistkou stáří (−5 s / −15 s) může z IAE ze stáří udělat „jednorázovost“ → `PRERUSENO`
     * a `prvni_zaslani = false`: bezpečný (konzervativní) směr.
     */
    private suspend fun cerstvaChybaOdesli(
        pokus: PokusZabrany,
        zprava: PripravenaZprava,
        e: Exception,
        odesilacProstredi: EetEnvironment,
        timeoutMs: Long,
    ): Vysledek {
        log?.e { "Chyba programu z odesli: ${e::class.simpleName}, pokus ${pokus.id}" }
        val kontrolyPlati = zprava.prostredi == odesilacProstredi &&
            timeoutMs in EetOdesilac.MIN_TIMEOUT_MS..EetOdesilac.MAX_TIMEOUT_MS
        return if (e is IllegalArgumentException && kontrolyPlati) {
            repo.chybaOdesli(pokus, systemova = true, v = Vysledek.ChybaOdesli)
        } else {
            repo.lokalni(
                pokus,
                DuvodPokusu.SESTAVENI,
                "odesli: " + (e::class.simpleName ?: "?"),
                Vysledek.LokalniChyba(DuvodPokusu.SESTAVENI),
            )
        }
    }

    /** Odesílač jen při otevřené politice (kap. 10.2); výsledek v paměti. */
    private suspend fun odesilac(): EetOdesilac? =
        if (politika() != null) null else (odesilacBezPolitiky(planovat = true) as? OdesilacProOvereni.Ok)?.odesilac

    /**
     * Odesílač pro ověřovací zprávu (docs/36 REQ 3, jediný další odběratel továrny): B-2 platí stejně
     * ([PolitikaProstredi.overeniPovoleno]), ale režim `JEN_OVERENI` smí (R22). Sdílí cache a trvalé
     * `PROSTREDI_NEPOVOLENO` s [odesilac]; přechodná chyba továrny **neplánuje** nic ve frontě.
     */
    internal suspend fun odesilacProOvereni(): OdesilacProOvereni = when {
        !PolitikaProstredi.overeniPovoleno(prostredi) -> OdesilacProOvereni.Zavreno
        nepovoleno -> OdesilacProOvereni.Nepovoleno
        else -> odesilacBezPolitiky(planovat = false)
    }

    /** Vytvoření se serializuje [odesilacZamek]: souběžné `vytvor` z fronty a z ověření nevyrobí dva klienty. */
    private suspend fun odesilacBezPolitiky(planovat: Boolean): OdesilacProOvereni {
        odesilacCache?.let { return OdesilacProOvereni.Ok(it) }
        return odesilacZamek.withLock { vytvorOdesilac(planovat) }
    }

    @Suppress("ReturnCount")
    private fun vytvorOdesilac(planovat: Boolean): OdesilacProOvereni {
        odesilacCache?.let { return OdesilacProOvereni.Ok(it) }
        return try {
            val o = p.odesilace.vytvor(prostredi)
            if (o.prostredi != prostredi) {
                trvaleNepovoleno("odesílač jiného prostředí")
                OdesilacProOvereni.Nepovoleno
            } else {
                o.also { odesilacCache = it }
                OdesilacProOvereni.Ok(o)
            }
        } catch (e: CancellationException) {
            throw e // bz 6: konzistence (CE vždy první)
        } catch (e: IllegalArgumentException) {
            log?.e { "Odesílač nepovolen: ${e::class.simpleName}" }
            trvaleNepovoleno("vytvor")
            OdesilacProOvereni.Nepovoleno
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // líně stavěný HTTP klient (EetOdesilacFactory): aplikace nesmí spadnout, zkusí se znovu
            log?.w { "Odesílač nevznikl: ${e::class.simpleName}" }
            if (planovat) naplanuj(N14)
            OdesilacProOvereni.Nedostupny
        }
    }

    private fun trvaleNepovoleno(co: String) {
        if (!nepovoleno) log?.e { "PROSTREDI_NEPOVOLENO: $co" }
        nepovoleno = true
        prepocet.podnet()
    }

    private fun duvod(d: DruhChybyPripravy): DuvodPokusu = when (d) {
        DruhChybyPripravy.KLIC_DOCASNE_NEDOSTUPNY -> DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY
        DruhChybyPripravy.KLIC_CHYBI -> DuvodPokusu.KLIC_CHYBI
        DruhChybyPripravy.PODPIS -> DuvodPokusu.PODPIS
        DruhChybyPripravy.VELIKOST -> DuvodPokusu.VELIKOST
        DruhChybyPripravy.SESTAVENI -> DuvodPokusu.SESTAVENI
    }

    /** Log pokusu (kap. 14.1): bez POK, EIČ, Dat a textů FS. */
    private fun logPokusu(t: TrzbaKOdeslani, pokus: PokusZabrany, v: Vysledek, http: Int?, tx: String?, ms: Long) {
        log?.i {
            "Pokus ${pokus.id} tržba ${t.id} porad ${t.poradCis} prvni=${pokus.prvni}: ${v::class.simpleName}" +
                (v as? Vysledek.Docasna)?.kod?.let { " kod $it" }.orEmpty() +
                (v as? Vysledek.Odmitnuto)?.kod?.let { " kod $it" }.orEmpty() +
                (v as? Vysledek.Neplatna)?.duvod?.let { " $it" }.orEmpty() +
                (v as? Vysledek.Nedoruceno)?.duvod?.let { " $it" }.orEmpty() +
                " http $http tx ${tx.orEmpty()} $ms ms"
        }
    }

    // ---------------------------------------------------------------- kap. 6.6: první pokus

    /** Z háčku `PoVznikuTrzby` (po commitu prodeje): jen `launch`, nikdy neblokuje. */
    fun odesliPrvni(id: TrzbaId) {
        if (pasivni) return
        if (zastavenoPamet) {
            scope.launch(sledovane) { repo.prvniPokusBlokovan(id.hodnota, DuvodPrvnihoPokusu.ZAVRENO) } // ke 5
            return
        }
        scope.launch(sledovane) {
            try {
                prvni(id.hodnota)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // první pokus nesmí shodit scope core; tržba čeká, doslá ji dávka (N1)
                log?.e { "První pokus: ${e::class.simpleName}" }
                naplanuj(1.minutes)
            }
        }
    }

    @Suppress("ReturnCount", "CyclomaticComplexMethod") // pseudokód kap. 6.6 (R27, ZASTARALA 3×, doslání)
    private suspend fun prvni(id: Long) {
        if (neaktivni() != null) return
        val b = blokace()
        val vynechat = b.blokace.firstOrNull { it in R27_VYNECHAT }
        if (vynechat != null) { // R27
            repo.prvniPokusBlokovan(id, b.hlavni ?: vynechat)
            // Q-4b-2 A: plán na platny_od a N14 jedním voláním (min) – nic ho v tomto průchodu nepřepíše; automatický
            // pokus N14 už povolený (bez jiného cíle) → jako dřív N14
            (planBlokace(b) ?: N14.takeIf { Blokace.PODPIS in b.blokace })?.let { naplanuj(it) }
            return
        }
        var v: Vysledek
        var n = 0
        do { // ke 2: ZASTARALA až 3×
            val t = repo.kOdeslani(id) ?: return
            v = odesliJednu(t, Spoustec.PRODEJ, mezniDoba(), priBlokaci = b.blokace.isNotEmpty())
        } while (v is Vysledek.Zastarala && ++n < MAX_ZASTARALA)
        if (v.nicNeodeslo()) {
            when (v) {
                is Vysledek.Blokovano -> repo.prvniPokusBlokovan(id, v.blokace)
                else -> repo.prvniPokusBlokovan(id, duvodPrvniho(v))
            }
            // Q-4b-2 A: s plánem na platny_od (T4) ho naplánuje poVysledku níže jako poslední akci, 1 min ne
            if ((v as? Vysledek.Blokovano)?.planPlatnostOd == null) naplanuj(1.minutes)
        }
        val a = poVysledku(v, StavDavky())
        // N1: neúspěch, po kterém poVysledku pokračuje (K6, první neplatná) → doslání naplánovat
        val bezOdpovedi = v is Vysledek.Prijato || v is Vysledek.UzBezi || v is Vysledek.UzOdeslano
        if (a is Akce.Pokracovat && !bezOdpovedi) {
            // review PR 6 (op 1): podle backoffu té tržby (kód 8, neplatná), jinak 1 min
            val po = repo.cti { trzbaQueries.dalsiPokusTrzby(id).executeAsOneOrNull()?.dalsi_pokus_po }
            naplanuj(po?.let { doBackoffu(it) } ?: 1.minutes)
        }
        val dosla = b.blokace.isNotEmpty() || backoff.aktivni()
        if (v is Vysledek.Prijato && (dosla || repo.cekajici() > 0)) {
            zaradit(Spoustec.PRODEJ) // R27; op 7, ke 4 (§ 20 bezodkladně)
        }
    }

    private fun duvodPrvniho(v: Vysledek): DuvodPrvnihoPokusu = when (v) {
        Vysledek.KlicDocasne -> DuvodPrvnihoPokusu.KLIC_DOCASNE
        Vysledek.Zastarala -> DuvodPrvnihoPokusu.ZASTARALA
        Vysledek.PodpisZaseknuty -> DuvodPrvnihoPokusu.PODPIS_ZASEKNUTY
        Vysledek.PredOdeslanim, Vysledek.Zastaveno -> DuvodPrvnihoPokusu.ZAVRENO
        is Vysledek.ZapisSelhal -> DuvodPrvnihoPokusu.ZAPIS
        else -> DuvodPrvnihoPokusu.LOKALNI_CHYBA
    }

    /**
     * Vstupní bod háčku `PoAktivaciCertifikatu.po(zmena)` (docs/31 kap. 5.7, C5 A schváleno 15. 12. 2026): [zmena] =
     * `NOVY`/`ZNOVU_AKTIVOVAN`/`KLIC_OBNOVEN` → `CERTIFIKAT` (obyčejný spouštěč ignorující globální backoff, bez
     * paměťové větve), `BEZ_ZMENY` → `PLAN` (respektuje globální backoff). Nic jiného: žádné `uvolnitBlokaci`,
     * `ZASAH_BLOKACE` ani `RUCNE` – uvolnění blokací dělá řez certifikátu v DB
     * (`VyhodnoceniBlokaci.platiProAktivniCertifikat`), takže přežije i pád mezi commitem aktivace a háčkem (dávka
     * `START`). Zapojení: `PokladnaCore` (`init`), test `HakAktivaceFrontaTest` se skutečným importem.
     */
    internal fun poAktivaciCertifikatu(zmena: Boolean) {
        if (pasivni) return // jen testy, které frontu netestují (NastaveniFronty.pasivni): import nespouští dávku
        zaradit(if (zmena) Spoustec.CERTIFIKAT else Spoustec.PLAN)
    }

    // ---------------------------------------------------------------- zásahy (T10)

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = zasah {
        if (!repo.znovuZaradit(id.hodnota)) return@zasah ZasahVysledek.NeniCo
        zaradPoZasahu()
        ZasahVysledek.Ok
    }

    override suspend fun znovuZaraditVse(): HromadnyZasah {
        var pocet = 0
        val vysledek = zasah {
            pocet = repo.znovuZaraditVse()
            if (pocet == 0) return@zasah ZasahVysledek.NeniCo
            zaradPoZasahu()
            ZasahVysledek.Ok
        }
        // pocet se nastaví až po commitu: výjimka po něm vrátí skutečný počet s Chyba, před ním 0
        return HromadnyZasah(pocet, vysledek)
    }

    /** Po commitu zásahu: spouštěč a přepočet i při zrušení volajícího (jinak by tržby zůstaly bez spouštěče). */
    private suspend fun zaradPoZasahu() = withContext(NonCancellable) {
        zaradit(Spoustec.RUCNE)
        prepocet.podnet()
    }

    /** Snímek stavu tržby pro detail historie (docs/38): tentýž výpočet jako [stavTrzby]; volá se uvnitř čtení DB. */
    internal fun snimekStavuTrzby(db: PokladnaDb, id: Long, tedRef: Long): StavEetTrzby =
        prepocet.cteniTrzby(db, id, tedRef)

    /** `tedRef` lhůt R7 pro čtení historie ve stejné DB (jako [PrepocetStavu]). */
    internal fun PokladnaDb.tedRefLhut(): Long =
        tedRef(pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij)

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek = zasah {
        if (b == Blokace.CERT_NEPOUZITELNY || b == Blokace.PROSTREDI_NEPOVOLENO) return@zasah ZasahVysledek.NelzeUvolnit
        if (b !in blokace().blokace) return@zasah ZasahVysledek.NeniCo
        repo.uvolnitBlokaci(b)
        zaradit(Spoustec.RUCNE)
        ZasahVysledek.Ok
    }

    private suspend fun zasah(blok: suspend () -> ZasahVysledek): ZasahVysledek {
        if (neaktivni() != null) return ZasahVysledek.Zavreno
        return try {
            blok().also { prepocet.podnet() }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            ZasahVysledek.Zavreno
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // zásah z UI nikdy nehází; jen typ
            log?.w { "Zásah: ${e::class.simpleName}" }
            ZasahVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    companion object {
        /**
         * Q-4b-2 A (kontrolor-eet): plán pokusu až 60 s po `platny_od`, aby podepsaná zpráva nedorazila na FS dřív,
         * než certifikát platí, když hodiny telefonu jdou napřed. Podmínky blokace (`VyhodnoceniBlokaci`, T4) rezervu
         * nemají – první pokus nové tržby po `platny_od` jde hned.
         */
        const val REZERVA_PLATNOSTI_OD_S = 60L

        /** kap. 11.3: `MAX_TIMEOUT_MS` + limit podpisu + 5 s. */
        val LIMIT_ZAVRENI: Duration =
            (EetOdesilac.MAX_TIMEOUT_MS / MS_V_S).seconds + PodpisProcesu.LIMIT_PODPISU + 5.seconds

        /** kap. 4.3: výjimka z `odesli` rychlejší než 1 s = bez čekání na I/O (rezerva na plánovač). */
        const val MEZ_BEZ_IO_MS = 1_000L

        /** Rezerva na zápis výsledku před koncem limitu dávky ([REZERVA_DAVKY_MS]). */
        const val REZERVA_MS = REZERVA_DAVKY_MS

        /** v3.2 N3: rezerva volajícího s limitem. */
        const val REZERVA_VOLAJICIHO_MS = 500L

        const val MEZNI_DOBA_VYCHOZI_MS = 3_000L
        const val MIN_OPAKOVANI_MS = 10_000L
        const val MAX_ZASTARALA = 3
        val N14 = 15.minutes

        /** R27: první pokus se vynechá. */
        val R27_VYNECHAT = setOf(Blokace.PROSTREDI_NEPOVOLENO, Blokace.CERT_NEPOUZITELNY, Blokace.PODPIS)

        /** Text `SIT` z výjimky programu (F10): popis začíná `simpleName`. */
        fun jeVyjimkaProgramu(text: String?): Boolean =
            text != null && (text.startsWith("IllegalArgumentException") || text.startsWith("IllegalStateException"))

        /** Posledních [OPAKOVANA_CHYBA_SIT_PRAH] ukončených pokusů je `SIT` s výjimkou programu. */
        fun opakovanaChybaSite(db: PokladnaDb): Boolean {
            val l = db.pokusQueries.poslednichSText(OPAKOVANA_CHYBA_SIT_PRAH.toLong()).executeAsList()
            return l.size == OPAKOVANA_CHYBA_SIT_PRAH &&
                l.all { it.duvod == DuvodPokusu.SIT && jeVyjimkaProgramu(it.text) }
        }

        private const val MS_V_S = 1000L
    }
}
