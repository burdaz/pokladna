package cz.ok3nko.pokladna.core.fronta

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException

/**
 * `StavFronty`, `stavTrzby` a časovač (docs/28 kap. 7.4, 8.2). Přepočet při notifikaci SQLDelight (tabulky fronty),
 * změně paměti ([podnet]), změně zdraví DB a z časovače; čtení jednou operací brány na `zapis.dispatcher`.
 * `DbZavrenaException` → `Neaktivni`, další čtení už neproběhne. Časovač se probudí na nejbližší z hranic 24/48 h,
 * `platny_do − 600`, `platny_od` (jen přepočet, Q-4b-2 A) a času automatického pokusu N14 (op 19); při N14 zařadí
 * `PLAN`. Upozornění na hranici 24 h (jen PRODUKCE) se plánuje jen při změně hranice; zruší se, jen když nic nečeká
 * a neexistují odložené DB (Q8 A).
 */
@Suppress("LongParameterList", "TooManyFunctions") // přepočet, stav tržby, časovač a upozornění drží týž stav
internal class PrepocetStavu(
    private val f: FrontaEet,
    private val repo: RepozitarFronty,
    private val hodiny: Hodiny,
    private val prostredi: EetEnvironment,
    private val planovac: PlanovacOdesilani,
    private val casFs: () -> Long?,
    private val zmeny: Flow<Unit>,
    private val zdravi: StateFlow<ZdraviDb>,
    private val existujiOdlozene: () -> Boolean,
    private val scope: CoroutineScope,
    private val log: Logger?,
) {
    private val _stav = MutableStateFlow(StavFronty.POCATECNI)
    val stav: StateFlow<StavFronty> = _stav.asStateFlow()

    private val podnety =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    @Volatile
    private var otevreno = true
    private var sber: Job? = null
    private val prepocty = Mutex()

    @Volatile
    private var casovac: Job? = null

    /** Nejbližší probuzení časovače (s od epochy; testy). */
    @Volatile
    internal var dalsiProbuzeni: Long? = null
        private set

    /** Čas N14, pro který už byl zařazen automatický pokus. */
    @Volatile
    private var n14Zarazeno: Long? = null

    /** Konec backoffu tržeb, pro který už byl zařazen PLAN (review PR 6, op 1). */
    @Volatile
    private var backoffZarazeno: Long? = null

    /** Naposledy naplánovaná hranice upozornění 24 h (`Long.MIN_VALUE` = zrušeno, `null` = dosud nic). */
    @Volatile
    private var hraniceUpozorneni: Long? = null

    /** Naposledy předaná výzva k aktualizaci (`null` = v tomto procesu ještě nic). */
    @Volatile
    private var vyzvaPredana: Boolean? = null

    /** Pokus, se kterým výzva platila už při prvním přepočtu (z dřívějšího procesu); sám notifikaci nedá. */
    @Volatile
    private var vyzvaZDrivejska: Long? = null

    /** Jen testy: mezi spočítáním a zápisem stavu (řízený souběh se [zastav] a s dalším přepočtem). */
    @Volatile
    internal var hakPredZapisem: (() -> Unit)? = null

    fun podnet() {
        podnety.tryEmit(Unit)
    }

    fun spust() {
        sber = scope.launch {
            merge(flowOf(Unit), zmeny, podnety, zdravi.map { }).conflate().collect { if (otevreno) prepocitej() }
        }
    }

    fun zastav() {
        otevreno = false
        sber?.cancel()
        casovac?.cancel()
        _stav.update { it.copy(aktivni = AktivitaFronty.Neaktivni(f.neaktivni() ?: DuvodNeaktivity.ZAVRENO)) }
    }

    /**
     * Jeden přepočet (i testy), vždy nejvýš jeden naráz: za běhu ho volá jen sběr v [spust], testy ho ale volají
     * souběžně s ním a starší výsledek by přepsal novější.
     */
    internal suspend fun prepocitej() = prepocty.withLock {
        val s = try {
            spocitej()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
            otevreno = false
            _stav.update { it.copy(aktivni = AktivitaFronty.Neaktivni(f.neaktivni() ?: DuvodNeaktivity.ZAVRENO)) }
            return@withLock
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // přepočet je jen pohled: chyba (I/O, CORRUPT hlásí brána) frontu nezastaví; jen typ
            log?.w { "Přepočet stavu fronty: ${e::class.simpleName}" }
            return@withLock
        }
        hakPredZapisem?.invoke()
        // [zastav] mohl proběhnout během výpočtu: jeho stav (zavřeno) platí a časovač se už neplánuje. Podmínka je
        // uvnitř `update`: proběhne-li [zastav] mezi ní a zápisem, zápis se opakuje a podmínku vyhodnotí znovu
        _stav.update { if (otevreno) s.stav else it }
        if (otevreno) casovac(s)
        predejVyzvu(s.vyzvaPokus)
        upozorneni(s) // i po zavření: plán upozornění 24 h (R7) žije v systému, ne v instanci
    }

    /**
     * [EetFronta.aktualniStav]: přepočet, který začne až teď (pod týmž zámkem jako sběr, takže čeká i na rozběhnutý),
     * a jeho [stav]. Po [zastav] už nečte DB a vrací poslední stav (`aktivni = Neaktivni`).
     */
    suspend fun cerstvy(): StavFronty {
        if (otevreno) prepocitej()
        return stav.value
    }

    /** Výsledek přepočtu včetně podkladů časovače. */
    internal class Prepocet(
        val stav: StavFronty,
        val ref: Long,
        val hranice: Long?,
        val platnyDo: Long?,
        /** Nejbližší konec backoffu tržeb (`min(dalsi_pokus_po)`, review PR 6 op 1). */
        val backoffTrzeb: Long?,
        /** `platny_od` aktivního certifikátu (Q-4b-2 A: hranice přepočtu). */
        val platnyOd: Long? = null,
        /** Pokus, který výzvu k aktualizaci naposledy potvrdil; `null` = výzva neplatí. */
        val vyzvaPokus: Long? = null,
    )

    @Suppress("LongMethod")
    private suspend fun spocitej(): Prepocet {
        val ted = hodiny.ted()
        val politika = f.politika()
        val r = repo.cti {
            val datPrij = pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij
            val ref = Lhuty.tedRef(ted, casFs(), datPrij)
            val c = trzbaQueries.souhrnCeka(ref).executeAsOne()
            val o = trzbaQueries.souhrnOdmitnute(ref).executeAsOne()
            val h = listOfNotNull(
                trzbaQueries.nejblizsiHraniceCeka(ref).executeAsOne().hranice,
                trzbaQueries.nejblizsiHraniceOdmitnute(ref).executeAsOne().hranice,
            ).minOrNull()
            val sn = with(repo) { snimek(politika) }
            Surove(
                ref = ref,
                cekajici = c.pocet.toInt(),
                odmitnute = o.pocet.toInt(),
                po24h = (c.po24h + o.po24h).toInt(),
                po48h = (c.po48h + o.po48h).toInt(),
                odmitnutePo24h = (o.po24h - o.budouci).toInt(),
                odmitnutePo48h = o.po48h.toInt(),
                budouci = (c.budouci + o.budouci).toInt(),
                nejstarsi = listOfNotNull(c.nejstarsi, o.nejstarsi).minOrNull(),
                nejstarsiCeka = c.nejstarsi,
                opakovana8 = opakovana8(this, ted),
                snimek = sn,
                posledniPrijeti = pokusQueries.posledniPrijeti().executeAsOneOrNull()?.ukonceno,
                sit = FrontaEet.opakovanaChybaSite(this),
                vyzvaAktualizace = VyzvaAktualizace.pokus(this, prostredi),
                hranice = h,
                backoffTrzeb = trzbaQueries.minDalsiPokus().executeAsOne().pristi,
            )
        }
        val b = VyhodnoceniBlokaci.vyhodnot(r.snimek, ted, r.ref, f.verze)
        val aktivni = f.neaktivni()?.let { AktivitaFronty.Neaktivni(it) }
            ?: if (f.pruchodBezi) AktivitaFronty.Bezi else AktivitaFronty.Necinna
        val stav = StavFronty(
            aktivni = aktivni,
            cekajici = r.cekajici,
            odmitnute = r.odmitnute,
            po24h = r.po24h,
            po48h = r.po48h,
            vBudoucnosti = r.budouci,
            opakovana8 = r.opakovana8,
            nejstarsiBezPok = r.nejstarsi,
            nejstarsiCeka = r.nejstarsiCeka,
            konecBackoffuTrzeb = r.backoffTrzeb,
            blokace = b.blokace,
            podpisAutomatPo = b.podpisOd?.let { it + VyhodnoceniBlokaci.N14_S },
            posledniPrijeti = r.posledniPrijeti,
            backoffDoMs = f.backoff.zbyva()?.inWholeMilliseconds,
            opakovanaChybaSite = r.sit,
            vyzvaAktualizace = r.vyzvaAktualizace != null,
            odmitnutePo24h = r.odmitnutePo24h,
            odmitnutePo48h = r.odmitnutePo48h,
            konecCertifikatu = r.snimek.certifikat?.let { c ->
                PrahyCertifikatu.pasmo(c.platnyDo, r.ref)?.let { KonecCertifikatu(it, c.platnyDo) }
            },
        )
        return Prepocet(
            stav,
            r.ref,
            r.hranice,
            r.snimek.certifikat?.platnyDo,
            r.backoffTrzeb,
            r.snimek.certifikat?.platnyOd,
            r.vyzvaAktualizace,
        )
    }

    /** Klíč posledního výpočtu D3: (max id pokusu, běžících, hodina) – jen na zápisovém dispečeru. */
    private var klicD3: Triple<Long, Long, Long>? = null
    private var hodnotaD3 = 0

    /**
     * D3 (opakovaná 8) – korelované poddotazy pro každou čekající tržbu; review PR 6 (op 11): přepočet jen při změně
     * pokusů (nový nebo ukončený pokus) nebo po hodině, ne po každém commitu prodeje.
     */
    private fun opakovana8(db: PokladnaDb, ted: Long): Int {
        val k = db.pokusQueries.klicPokusu().executeAsOne()
        val klic = Triple(k.maxId, k.bezicich, ted / HODINA_S)
        if (klic != klicD3) {
            hodnotaD3 = db.trzbaQueries.opakovana8(D3_POCET, ted, D3_STARI_S).executeAsList().size
            klicD3 = klic
        }
        return hodnotaD3
    }

    private class Surove(
        val ref: Long,
        val cekajici: Int,
        val odmitnute: Int,
        val po24h: Int,
        val po48h: Int,
        val odmitnutePo24h: Int,
        val odmitnutePo48h: Int,
        val budouci: Int,
        val nejstarsi: Long?,
        val nejstarsiCeka: Long?,
        val opakovana8: Int,
        val snimek: SnimekBlokaci,
        val posledniPrijeti: Long?,
        val sit: Boolean,
        val vyzvaAktualizace: Long?,
        val hranice: Long?,
        val backoffTrzeb: Long?,
    )

    /**
     * Nejbližší probuzení (op 19): hranice 24/48 h, `platny_do − 600`, `platny_od` (Q-4b-2 A, proti hodinám telefonu
     * jako `VyhodnoceniBlokaci`), N14, konec backoffu tržeb (review PR 6). Hranice certifikátu jen přepočítají stav –
     * pokus na `platny_od` plánuje výhradně fronta (`FrontaEet.doPlatnostiOd`), časovač nic nezařazuje.
     */
    internal fun probuzeni(p: Prepocet, ted: Long): Long? {
        val cert = p.platnyDo?.let { it - Lhuty.REZERVA_PLATNOSTI_S }?.takeIf { it > p.ref }
        val certOd = p.platnyOd?.takeIf { it > ted }
        val n14 = p.stav.podpisAutomatPo?.takeIf { p.stav.blokace == setOf(Blokace.PODPIS) && it > ted }
        val backoff = p.backoffTrzeb?.takeIf { it > ted }
        return listOfNotNull(p.hranice, cert, certOd, n14, backoff).minOrNull()
    }

    private fun casovac(p: Prepocet) {
        val ted = hodiny.ted()
        val kdy = probuzeni(p, ted)
        // N14 už nastal: jeden automatický pokus (dávka ho sama vyhodnotí) – nejvýš jednou pro tentýž čas N14, jinak
        // by výsledek bez relevantního pokusu (síť, backoff) přepočtem zařazoval PLAN dokola
        val po = p.stav.podpisAutomatPo
        val n14Ted = p.stav.blokace == setOf(Blokace.PODPIS) && po != null && po <= ted && !f.pruchodBezi
        if (n14Ted && po != n14Zarazeno) {
            n14Zarazeno = po
            f.zaradit(Spoustec.PLAN)
        }
        // review PR 6 (op 1): konec backoffu tržby → PLAN (nejvýš jednou pro tentýž čas, jako N14)
        val bt = p.backoffTrzeb
        val btTed = bt != null && bt <= ted && bt != backoffZarazeno
        if (btTed && !f.pruchodBezi && p.stav.blokace.isEmpty()) {
            backoffZarazeno = bt
            f.zaradit(Spoustec.PLAN)
        }
        if (kdy == dalsiProbuzeni && casovac?.isActive == true) return
        dalsiProbuzeni = kdy
        casovac?.cancel()
        if (kdy == null) return
        casovac = scope.launch {
            delay(((kdy - ted).coerceAtLeast(1)) * MS_V_S)
            dalsiProbuzeni = null
            podnet()
        }
    }

    @Suppress("ReturnCount") // PG, nic nečeká, bez nejstarší
    private fun upozorneni(p: Prepocet) {
        if (prostredi != EetEnvironment.PRODUKCE) return // v PG se neplánuje [D]
        try {
            val nic = p.stav.cekajici + p.stav.odmitnute == 0
            if (nic) {
                if (hraniceUpozorneni != Long.MIN_VALUE && !existujiOdlozene()) {
                    planovac.zrusUpozorneni(prostredi)
                    hraniceUpozorneni = Long.MIN_VALUE
                }
                return
            }
            val h = (p.stav.nejstarsiBezPok ?: return) + Lhuty.H24_S
            if (h != hraniceUpozorneni) {
                planovac.naplanujUpozorneni(prostredi, h)
                hraniceUpozorneni = h
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // plánovač je platformní kód (PR 7)
            log?.w { "Plán upozornění: ${e::class.simpleName}" }
        }
    }

    /**
     * Notifikace výzvy k aktualizaci (docs/49 kap. 13), jen PRODUKCE a jen při změně. První přepočet v procesu předá
     * i `false`: zruší notifikaci, kterou zobrazil předchozí proces. Výzva jen ze starších pokusů notifikaci nedá,
     * dokud ji nepotvrdí nový pokus: právě nainstalovaná nová verze by jinak hned znovu žádala o aktualizaci.
     */
    private fun predejVyzvu(pokus: Long?) {
        val plati = pokus != null
        if (prostredi != EetEnvironment.PRODUKCE || vyzvaPredana == plati) return
        if (plati && vyzvaPredana == null) {
            val drive = vyzvaZDrivejska ?: pokus.also { vyzvaZDrivejska = it }
            if (drive == pokus) return
        }
        try {
            planovac.vyzvaAktualizace(prostredi, plati)
            vyzvaPredana = plati
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // plánovač je platformní kód
            log?.w { "Výzva k aktualizaci: ${e::class.simpleName}" }
        }
    }

    // ---------------------------------------------------------------- stav tržby

    fun stavTrzby(id: Long): Flow<StavEetTrzby> = merge(flowOf(Unit), zmeny, podnety).conflate()
        .transformWhile {
            val s = try {
                repo.cti { cteniTrzby(this, id) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
                null // po zavření Flow skončí
            }
            if (s != null) emit(s)
            s != null
        }.distinctUntilChanged()

    /** Jeden snímek stavu tržby (i detail historie, docs/38): stejný výpočet jako [stavTrzby]. */
    internal fun cteniTrzby(db: PokladnaDb, id: Long, tedRef: Long? = null): StavEetTrzby {
        val t = db.trzbaQueries.stavTrzby(id).executeAsOneOrNull() ?: return StavEetTrzby.Neexistuje
        val datPrij = db.pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij
        val ref = tedRef ?: Lhuty.tedRef(hodiny.ted(), casFs(), datPrij)
        val lhuta = Lhuty.lhuta(t.dat_trzby, ref)
        val posledni = db.pokusQueries.posledniPokusTrzby(id).executeAsOneOrNull()
        return when (t.stav_eet) {
            StavEet.POTVRZENA -> {
                val pokus = db.pokusQueries.prijatyPokusTrzby(id).executeAsOneOrNull()
                val varovani = pokus?.let { p ->
                    db.pokusQueries.varovaniPokusu(p).executeAsList().map { VarovaniFs(it.kod.toInt(), it.text) }
                }.orEmpty()
                StavEetTrzby.Potvrzena(checkNotNull(t.pok), checkNotNull(t.dat_prij), varovani)
            }

            StavEet.ODMITNUTA ->
                StavEetTrzby.Odmitnuta(posledni?.kod_chyby?.toInt(), posledni?.duvod, lhuta, posledni?.transaction_id)

            StavEet.CEKA -> StavEetTrzby.Ceka(
                pokusu = (posledni?.pocet ?: 0L).toInt(),
                posledni = posledni?.stav,
                duvod = posledni?.duvod,
                kod = posledni?.kod_chyby?.toInt(),
                odesilaSe = db.pokusQueries.bezi(id).executeAsOne(),
                dalsiPokusPo = t.dalsi_pokus_po,
                lhuta = lhuta,
                opakovana8 = id in db.trzbaQueries.opakovana8(D3_POCET, hodiny.ted(), D3_STARI_S).executeAsList(),
                transactionId = posledni?.transaction_id,
            )
        }
    }

    companion object {
        /** D3 [F4]: ≥ 5 pokusů s kódem 8, první starší než 24 h. */
        const val D3_POCET = 5L
        const val D3_STARI_S = 86_400L
        private const val HODINA_S = 3_600L
        private const val MS_V_S = 1000L
    }
}
