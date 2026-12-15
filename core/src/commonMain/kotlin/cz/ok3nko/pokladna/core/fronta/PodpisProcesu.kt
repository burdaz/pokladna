package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.odesilani.Priprava
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Výsledek [PodpisProcesu.priprav]. */
internal sealed interface PodpisVysledek {
    class Ok(val priprava: Priprava) : PodpisVysledek

    /** Podpis přesáhl limit (pozdní výsledek se zahodí). */
    data object Limit : PodpisVysledek

    /** Předchozí podpis přesáhl limit a dosud neskončil. */
    data object Zaseknuty : PodpisVysledek

    /** Výjimka z bloku (podepisovač); [typ] = jen `simpleName`. */
    class Vyjimka(val typ: String) : PodpisVysledek
}

/**
 * Procesní serializace podpisu (docs/28 kap. 9; op 2, ke 1, bz 4, op 15). Souběžné podpisy čekají ve frontě
 * (zrušitelně), neselžou; limit běží od začátku podpisu. Zámek drží strážce (mimo dispečer podpisu) až do konce
 * blokujícího podpisu, nebo po limitu nastaví [zaseknuty] (pro celý proces, přežije `zavri`/`otevri`); zrušení
 * volajícího zámek neuvolní. Podpisový `Deferred` není potomkem scope core ani úlohy pokusu – `cancelAndJoin`
 * na blokující podpis nečeká (bz 4).
 *
 * **V produkci jen [VYCHOZI]** (v3.1, bz): vlastní instance by obešla procesní [zaseknuty] i serializaci; Z18 povoluje
 * konstruktor jen zde a v testech (vlastní dispečer a zdroj času, op 15).
 *
 * @param dispecer dispečer blokujícího podpisu (AndroidKeyStore = IPC)
 * @param casovac dispečer strážce zámku (ne dispečer podpisu – ten blokuje podpis)
 */
internal class PodpisProcesu(dispecer: CoroutineDispatcher, casovac: CoroutineDispatcher, private val limit: Duration) {
    private val scope = CoroutineScope(SupervisorJob() + dispecer)
    private val straz = CoroutineScope(SupervisorJob() + casovac)
    private val zamek = Mutex()

    /** Předchozí podpis přesáhl limit a dosud neskončil (pro celý proces). */
    @Volatile
    var zaseknuty: Boolean = false
        private set

    @Suppress("ReturnCount") // zaseknutí před i po čekání na zámek
    suspend fun priprav(blok: () -> Priprava): PodpisVysledek {
        if (zaseknuty) return PodpisVysledek.Zaseknuty
        zamek.lock() // čekání ve frontě je zrušitelné (zrušení při získání zámek uvolní)
        if (zaseknuty) {
            zamek.unlock()
            return PodpisVysledek.Zaseknuty
        }
        val d = scope.async { blok() }
        // mezi lock() a straz.launch není bod zrušení (žádné suspend volání) → zámek vždy převezme strážce
        straz.launch {
            try {
                if (withTimeoutOrNull(limit) { d.join() } == null) {
                    zaseknuty = true
                    d.invokeOnCompletion { zaseknuty = false }
                }
            } finally {
                zamek.unlock()
            }
        }
        return try {
            withTimeoutOrNull(limit) { d.await() }?.let { PodpisVysledek.Ok(it) } ?: PodpisVysledek.Limit
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // výjimka i Error z podepisovače (cizí kód platformy: NoClassDefFoundError, ExceptionInInitializerError
            // z KeyStore – review PR 6 bz 2) → PODPIS; jen typ, zpráva může nést alias
            PodpisVysledek.Vyjimka(e::class.simpleName ?: "?")
        }
    }

    companion object {
        /** docs/20 kap. 3.4: limit podpisu. */
        val LIMIT_PODPISU = 10.seconds

        /** Jediná instance v produkci. */
        val VYCHOZI = PodpisProcesu(Dispatchers.IO, Dispatchers.Default, LIMIT_PODPISU)
    }
}
