package cz.ok3nko.pokladna.zkouska

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.db.VysledekUklidu
import cz.ok3nko.pokladna.core.db.ZnackaZkousky
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.pozadi.Popredi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Zkouška na iPhonu (docs/56 kap. 3.1, 4.3): místo druhého procesu běží [ZkusebniBeh] vedle ostrého grafu. Pořadí kroků
 * hlídá [PrepinacZkouskyOstry] společný s Androidem; „ukončit proces“ tu znamená ukončit běh a počkat, až registr
 * `core` zkušební DB uvolní.
 *
 * Nový běh vznikne jen bez běžícího a s volným registrem. Souběžný konec (tlačítko, limit na pozadí, návrat) se řadí
 * zámkem. Běží v [scope] ostrého grafu; ostré relace, fronty ani plánovače se nedotýká.
 *
 * @param znacka vytvoří se až při použití (čte adresář)
 * @param vytvorBeh pojistka prostředí → graf; `null` = zkouška tu běžet nesmí
 * @param popredi stav popředí sdílený s ostrým grafem, jen ke čtení
 */
@Suppress("LongParameterList", "TooManyFunctions") // jedno místo, které řídí začátek i konec běhu
internal class OperaceZkouskyIos(
    private val znacka: () -> ZnackaZkousky,
    private val evidence: EvidenceZkousky,
    private val vytvorBeh: () -> ZkusebniBeh?,
    private val popredi: StateFlow<Popredi>,
    private val hodiny: Hodiny,
    private val scope: CoroutineScope,
    private val logger: Logger?,
    private val hlavni: CoroutineDispatcher = Dispatchers.Main,
) : OperaceZkousky,
    BehZkousky {
    private val zamek = Mutex()
    private val aktualni = MutableStateFlow<ZkusebniBeh?>(null)

    /** Běh, jehož strom je právě složený (mění jen hlavní vlákno). */
    private val slozeny = MutableStateFlow<ZkusebniBeh?>(null)

    /** Sledování konce a popředí aktuálního běhu; měněno jen pod [zamek]. */
    private var pozorovani: Job? = null

    override val beh: StateFlow<ZkusebniBeh?> = aktualni.asStateFlow()

    override fun stromSlozen(beh: ZkusebniBeh): Boolean {
        if (beh.zavreny) return false
        slozeny.value = beh
        return true
    }

    override fun stromOdebran(beh: ZkusebniBeh) {
        slozeny.compareAndSet(beh, null)
    }

    override fun znackaExistuje(): Boolean = znacka().existuje()

    override fun zapisZnacku(): Boolean = znacka().zapis()

    override fun smazZnacku(): Boolean = znacka().smaz()

    override suspend fun ukonciProces(): Boolean = withContext(NonCancellable) {
        zamek.withLock {
            aktualni.value?.let { ukonciPodZamkem(it) }
            // otevírání, které se minulý konec nedočkal
            if (evidence.drzi()) zavriZbylou()
            val volno = !evidence.drzi()
            if (!volno) logger?.w(tag = TAG_ZKOUSKY) { "zkušební DB se nezavřela včas" }
            volno
        }
    }

    override suspend fun spust(nova: Boolean, kontext: Any?): Boolean = withContext(Dispatchers.Default) {
        zamek.withLock {
            val b = if (smiSpustit() && (!nova || uklid())) sestav() else null
            if (b != null) {
                pozorovani = pozoruj(b)
                aktualni.value = b
                b.start()
            }
            b != null
        }
    }

    private suspend fun smiSpustit(): Boolean {
        val duvod = when {
            aktualni.value != null || evidence.drzi() -> "předchozí běh neskončil"
            !evidence.oddelena() -> "úložiště není oddělené"
            else -> return true
        }
        logger?.w(tag = TAG_ZKOUSKY) { "zkouška odmítnuta: $duvod" }
        return false
    }

    /** `true` = zkušební adresář je čistý; do logu jen název výsledku, nikdy názvy souborů. */
    private fun uklid(): Boolean {
        val vysledek = evidence.uklid()
        if (vysledek != VysledekUklidu.Uklizeno) {
            logger?.w(tag = TAG_ZKOUSKY) { "zkouška odmítnuta: úklid ${vysledek::class.simpleName}" }
        }
        return vysledek == VysledekUklidu.Uklizeno
    }

    private fun sestav(): ZkusebniBeh? = try {
        vytvorBeh().also { if (it == null) logger?.w(tag = TAG_ZKOUSKY) { "zkouška odmítnuta: pojistka" } }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // chyba zkoušky nesmí shodit ostrou evidenci
        logger?.w(tag = TAG_ZKOUSKY) { "zkouška se nesestavila: ${e::class.simpleName}" }
        null
    }

    /**
     * Konec potvrzený obsluhou a limit na pozadí. `Unconfined`: událost popředí se zpracuje přímo na vlákně, které ji
     * ohlásilo; po odchodu na pozadí může iOS proces uspat dřív, než by se dostal na řadu dispečer, a čas odchodu by
     * se zapsal až po návratu. Samotný konec běží v [scope] zvlášť, protože toto sledování ruší.
     */
    private fun pozoruj(b: ZkusebniBeh): Job = scope.launch(Dispatchers.Unconfined) {
        launch {
            b.ukonceno.first { it }
            scope.launch { ukonci(b) }
        }
        launch {
            var odchod: Long? = null
            popredi.collect { p ->
                if (!p.viditelne) {
                    odchod = odchod ?: hodiny.monotonicMs()
                } else {
                    val naPozadi = odchod?.let { hodiny.monotonicMs() - it }
                    odchod = null
                    rozhodniNavrat(znackaExistuje(), naPozadi)?.let { duvod ->
                        logger?.i(tag = TAG_ZKOUSKY) { "zkouška končí: ${duvod.name}" }
                        scope.launch { ukonci(b) }
                    }
                }
            }
        }
    }

    private suspend fun ukonci(b: ZkusebniBeh) = withContext(NonCancellable) {
        zamek.withLock { if (aktualni.value === b) ukonciPodZamkem(b) }
    }

    /**
     * Strom pryč z UI → DB, ViewModely a scope → zbylá instance v registru → graf. Neodebere-li se strom včas (po
     * návratu z pozadí iOS nemusí hned kreslit), graf se zavře až po jeho odebrání; pod složeným stromem nikdy.
     */
    private suspend fun ukonciPodZamkem(b: ZkusebniBeh) {
        aktualni.value = null
        pozorovani?.cancel()
        pozorovani = null
        withTimeoutOrNull(LIMIT_STROMU_MS) { pockejNaOdebrani(b) }
        b.zavriEvidenci()
        if (evidence.drzi()) zavriZbylou()
        scope.launch(hlavni) {
            pockejNaOdebrani(b)
            b.zavriGraf()
        }
    }

    private suspend fun pockejNaOdebrani(b: ZkusebniBeh) {
        slozeny.first { it !== b }
    }

    /** Čeká nejvýš [ZkusebniBeh.LIMIT_MS]; zavírání doběhne i po něm. */
    private suspend fun zavriZbylou() {
        val zavirani = scope.launch {
            try {
                evidence.zavriZbylou()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_ZKOUSKY) { "zbylá zkušební DB: ${e::class.simpleName}" }
            }
        }
        withTimeoutOrNull(ZkusebniBeh.LIMIT_MS) { zavirani.join() }
    }

    internal companion object {
        /** Nejdelší čekání na odebrání stromu, než se zavře evidence. */
        const val LIMIT_STROMU_MS = 1_000L
    }
}
