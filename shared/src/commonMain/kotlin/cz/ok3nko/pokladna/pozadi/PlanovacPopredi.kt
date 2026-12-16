package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Rezerva, o kterou se plán pro pozadí odsune, je-li aplikace v popředí (časovač v popředí je přesnější). */
internal val REZERVA_POPREDI: Duration = 60.seconds

/** Nejdelší odklad plánu pro pozadí při odchodu z popředí. */
private val MAX_ODKLAD_PRI_ODCHODU: Duration = 60.seconds

/**
 * Časovač zpracování fronty v popředí (docs/32 kap. 7.1, 7.3). Sloty (`prostředí → mono deadline`) a časovače se
 * mění jen na sériovém [dispatcher]; [naplanuj] lze volat z libovolného vlákna, neblokuje a nehází.
 *
 * - v popředí: slot se uplyne časovačem → `spust(p, POPREDI)` (odemčeno) nebo `PLAN`;
 * - odchod z popředí: časovače se zruší a pro každé prostředí se slotem nebo čekajícími tržbami se naplánuje
 *   [PlanovacPozadi] za nejvýš 60 s;
 * - první viditelnost volá [prvniPopredi], další návraty [poNavratu].
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PlanovacPopredi(
    private val scope: CoroutineScope,
    private val stavPopredi: StateFlow<Popredi>,
    private val monoMs: () -> Long,
    private val spust: suspend (EetEnvironment, Spoustec) -> Unit,
    private val cekajici: (EetEnvironment) -> Boolean,
    private val prvniPopredi: suspend () -> Unit,
    private val poNavratu: suspend (odemceno: Boolean) -> Unit,
    private val prostredi: Set<EetEnvironment>,
    private val pozadi: PlanovacPozadi,
    private val logger: Logger? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) {
    // Stav jen na [dispatcher].
    private val sloty = HashMap<EetEnvironment, Long>()
    private val casovace = HashMap<EetEnvironment, Job>()
    private var bylaViditelna = false
    private var prvniProbehlo = false

    val aktivni: Boolean get() = stavPopredi.value.viditelne

    /** Slot = mono + [nejdrive] (nahrazuje předchozí); je-li aplikace vidět, nastaví časovač. Nehází. */
    fun naplanuj(p: EetEnvironment, nejdrive: Duration) {
        try {
            val deadline = monoMs() + nejdrive.inWholeMilliseconds.coerceAtLeast(0)
            scope.launch(dispatcher) {
                sloty[p] = deadline
                nastavCasovac(p)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "popredi.naplanuj: ${e::class.simpleName}" }
        }
    }

    /** Začne sledovat [stavPopredi]. Volat jednou po startu grafu. */
    fun start() {
        scope.launch(dispatcher) {
            stavPopredi.collect { zmena(it) }
        }
    }

    private fun zmena(s: Popredi) {
        if (s.viditelne) {
            val navrat = bylaViditelna.not()
            bylaViditelna = true
            for (p in sloty.keys.toList()) nastavCasovac(p)
            if (navrat) navratDoPopredi(s.odemceno)
        } else if (bylaViditelna) {
            bylaViditelna = false
            odchodDoPozadi()
        }
    }

    private fun navratDoPopredi(odemceno: Boolean) {
        val prvni = !prvniProbehlo
        prvniProbehlo = true
        scope.launch {
            try {
                if (prvni) prvniPopredi() else poNavratu(odemceno)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_POZADI) { "popredi.navrat: ${e::class.simpleName}" }
            }
        }
    }

    private fun odchodDoPozadi() {
        casovace.values.forEach { it.cancel() }
        casovace.clear()
        val ted = monoMs()
        for (p in prostredi) {
            try {
                val slot = sloty[p]
                if (slot != null || cekajici(p)) {
                    val zbyva = slot?.let { (it - ted).coerceAtLeast(0).milliseconds } ?: MAX_ODKLAD_PRI_ODCHODU
                    pozadi.naplanuj(p, minOf(zbyva, MAX_ODKLAD_PRI_ODCHODU))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_POZADI) { "popredi.odchod: ${e::class.simpleName}" }
            }
        }
    }

    private fun nastavCasovac(p: EetEnvironment) {
        casovace.remove(p)?.cancel()
        val slot = sloty[p] ?: return
        if (!stavPopredi.value.viditelne) return
        casovace[p] = scope.launch(dispatcher) {
            delay((slot - monoMs()).coerceAtLeast(0))
            if (sloty[p] == slot) sloty.remove(p)
            casovace.remove(p)
            val spoustec = if (stavPopredi.value.odemceno) Spoustec.POPREDI else Spoustec.PLAN
            // zpracování běží mimo časovač: nový plán (REPLACE) ho nesmí zrušit
            scope.launch {
                try {
                    spust(p, spoustec)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    logger?.w(tag = TAG_POZADI) { "popredi.spust: ${e::class.simpleName}" }
                }
            }
        }
    }
}
