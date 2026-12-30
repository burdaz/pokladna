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
import kotlin.concurrent.Volatile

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

    /** [aktualni] pro UI; při návratu po limitu zmizí hned, i když [zamek] drží něco jiného. */
    private val zobrazeny = MutableStateFlow<ZkusebniBeh?>(null)

    /** Sestavený běh mezi [priprav] a [spust]; měněno jen pod [zamek]. */
    private var pripraveny: ZkusebniBeh? = null

    /** Monotónní čas prvního odchodu na pozadí od poslední aktivace; `null` = aplikace je vidět. */
    @Volatile
    private var odchodMs: Long? = null

    override val beh: StateFlow<ZkusebniBeh?> = zobrazeny.asStateFlow()

    override fun predNavratem() {
        aktualni.value?.let(::posudNavrat)
    }

    override fun stromSlozen(beh: ZkusebniBeh): Boolean {
        if (beh.zavreny || zobrazeny.value !== beh) return false
        slozeny.value = beh
        return true
    }

    override fun stromOdebran(beh: ZkusebniBeh) {
        slozeny.compareAndSet(beh, null)
    }

    // chyba čtení = existuje (kontrakt `OperaceZkousky`)
    override fun znackaExistuje(): Boolean = bezpecne("čtení značky", true) { znacka().existuje() }

    override fun zapisZnacku(): Boolean = bezpecne("zápis značky", false) { znacka().zapis() }

    override fun smazZnacku(): Boolean = bezpecne("smazání značky", false) { znacka().smaz() }

    override suspend fun ukonciProces(): Boolean = withContext(NonCancellable) {
        zamek.withLock {
            zahodPripraveny()
            aktualni.value?.let { ukonciPodZamkem(it) }
            // otevírání, které se minulý konec nedočkal
            if (drzi()) zavriZbylou()
            val volno = !drzi()
            if (!volno) logger?.w(tag = TAG_ZKOUSKY) { "zkušební DB se nezavřela včas" }
            volno
        }
    }

    override suspend fun priprav(nova: Boolean): Boolean = withContext(Dispatchers.Default) {
        zamek.withLock {
            zahodPripraveny()
            pripraveny = bezpecne("sestavení", null) {
                if (smiSpustit() && (!nova || uklid())) sestav() else null
            }
            pripraveny != null
        }
    }

    /** Bez přepnutí vlákna: běh se ukáže ve stejném snímku, ve kterém zmizí ostrá část. */
    override suspend fun spust(nova: Boolean, kontext: Any?): Boolean = zamek.withLock {
        val b = pripraveny
        pripraveny = null
        b != null && bezpecne("start", false) {
            odchodMs = null
            aktualni.value = b
            zobrazeny.value = b
            pozorovani = pozoruj(b)
            b.start()
            true
        }.also { spusteno -> if (!spusteno) ukonciPodZamkem(b) }
    }

    /** Sestavený běh, který se nespustil, se nikdy nezobrazil ani neotevřel DB. */
    private suspend fun zahodPripraveny() {
        val b = pripraveny ?: return
        pripraveny = null
        b.zavriEvidenci()
        scope.launch(hlavni) { b.zavriGraf() }
    }

    /** Chyba zkoušky nesmí shodit proces s ostrou evidencí; do logu jen typ výjimky. */
    private inline fun <T> bezpecne(krok: String, priChybe: T, akce: () -> T): T = try {
        akce()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w(tag = TAG_ZKOUSKY) { "zkouška, $krok: ${e::class.simpleName}" }
        priChybe
    }

    /** Nejde-li zjistit, bere se registr jako obsazený. */
    private suspend fun drzi(): Boolean = bezpecne("registr", true) { evidence.drzi() }

    private suspend fun smiSpustit(): Boolean {
        val duvod = when {
            aktualni.value != null || drzi() -> "předchozí běh neskončil"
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

    private fun sestav(): ZkusebniBeh? =
        vytvorBeh().also { if (it == null) logger?.w(tag = TAG_ZKOUSKY) { "zkouška odmítnuta: pojistka" } }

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
            popredi.collect { p ->
                if (!p.viditelne) {
                    odchodMs = odchodMs ?: hodiny.monotonicMs()
                } else {
                    posudNavrat(b)
                    odchodMs = null
                }
            }
        }
    }

    /**
     * Pravidlo návratu. Volá se už před návratem ([predNavratem]) a znovu po aktivaci. Čas odchodu maže až aktivace:
     * odejde-li aplikace bez ní zase na pozadí, pobyt se počítá od prvního odchodu.
     */
    private fun posudNavrat(b: ZkusebniBeh) {
        // konec už běží (první posouzení před návratem)
        if (zobrazeny.value !== b) return
        val duvod = rozhodniNavrat(znackaExistuje(), odchodMs?.let { hodiny.monotonicMs() - it }) ?: return
        logger?.i(tag = TAG_ZKOUSKY) { "zkouška končí: ${duvod.name}" }
        zobrazeny.value = null
        scope.launch { ukonci(b) }
    }

    private suspend fun ukonci(b: ZkusebniBeh) = withContext(NonCancellable) {
        zamek.withLock { if (aktualni.value === b) bezpecne("konec", Unit) { ukonciPodZamkem(b) } }
    }

    /**
     * Strom pryč z UI → DB, ViewModely a scope → zbylá instance v registru → graf. Neodebere-li se strom včas (po
     * návratu z pozadí iOS nemusí hned kreslit), graf se zavře až po jeho odebrání; pod složeným stromem nikdy.
     */
    private suspend fun ukonciPodZamkem(b: ZkusebniBeh) {
        zobrazeny.value = null
        aktualni.value = null
        pozorovani?.cancel()
        pozorovani = null
        withTimeoutOrNull(LIMIT_STROMU_MS) { pockejNaOdebrani(b) }
        b.zavriEvidenci()
        if (drzi()) zavriZbylou()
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
        val zavirani = scope.launch { bezpecne("zbylá DB", Unit) { evidence.zavriZbylou() } }
        withTimeoutOrNull(ZkusebniBeh.LIMIT_MS) { zavirani.join() }
    }

    internal companion object {
        /** Nejdelší čekání na odebrání stromu, než se zavře evidence. */
        const val LIMIT_STROMU_MS = 1_000L
    }
}
