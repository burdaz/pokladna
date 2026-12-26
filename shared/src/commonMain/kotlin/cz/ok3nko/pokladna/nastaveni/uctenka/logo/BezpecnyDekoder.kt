package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Platformní dekodér: dostane už ověřený [FormatObrazku]; chyby smí házet (obal je převede na `Poskozeny`). */
interface PlatformniDekoder {
    val podporovano: Boolean

    suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani
}

/** Platformní dekodér ji hodí, když hlavička hlásí příliš velké rozměry (obal ji převede na `PrilisVelkeRozmery`). */
class PrilisVelkeRozmeryVyjimka : RuntimeException("Rozměry obrázku jsou příliš velké")

/**
 * Mez rozměrů z hlavičky (docs/51 kap. 7.2, rozhodnutí autora 26. 12. 2026): šířka i výška nejvýš [MAX_STRANA] bodů
 * (nejvýš 4 Mpx, samostatný limit plochy netřeba). Číslo se dosazuje do textů `receipt_logo_help_size` a
 * `receipt_logo_err_dimensions`.
 */
object MezeRozmeru {
    const val MAX_STRANA = 2_000

    fun vyhovuje(sirka: Int, vyska: Int): Boolean = sirka in 1..MAX_STRANA && vyska in 1..MAX_STRANA
}

/**
 * Společná ochrana nad platformním dekodérem (docs/51 kap. 7.2): magické bajty před dekodérem, jedno dekódování
 * najednou (`tryLock` → `Zaneprazdneno`), časový limit (`CasVyprsel`) a převod každé výjimky kromě zrušení na
 * `Poskozeny`. Dekódování běží ve vlastním scope: po vypršení limitu nebo zrušení volajícího se nativní volání
 * nepřeruší a **drží zámek**, dokud neskončí; další pokus tak dostane `Zaneprazdneno` a nehromadí se paměť.
 */
class BezpecnyDekoder(
    private val platforma: PlatformniDekoder,
    private val logger: Logger? = null,
    private val limit: Duration = 10.seconds,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : DekoderObrazku {
    private val zamek = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    override val podporovano: Boolean get() = platforma.podporovano

    override suspend fun dekoduj(bajty: ByteArray): VysledekDekodovani {
        val format = rozpoznejFormat(bajty)
        return when {
            format == null || !platforma.podporovano -> VysledekDekodovani.NepodporovanyFormat
            !zamek.tryLock() -> VysledekDekodovani.Zaneprazdneno
            else -> dekodujSZamkem(bajty, format)
        }
    }

    /** Zámek je už držen; uvolní ho až dokončení úlohy (ne volající), aby ho po limitu držel dobíhající dekodér. */
    private suspend fun dekodujSZamkem(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
        val uloha = scope.async { spust(bajty, format) }
        uloha.invokeOnCompletion { zamek.unlock() }
        return try {
            withTimeout(limit) { uloha.await() }
        } catch (e: TimeoutCancellationException) {
            logger?.w { "Dekódování loga: časový limit (${e::class.simpleName})" }
            VysledekDekodovani.CasVyprsel
        }
    }

    private suspend fun spust(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani = try {
        platforma.dekoduj(bajty, format)
    } catch (e: CancellationException) {
        // skutečné zrušení (úloha už není aktivní) se propustí; `CancellationException` z platformy bez zrušení
        // volajícího (nativní knihovna, Java `Future`) je jen selhání dekódování
        currentCoroutineContext().ensureActive()
        logger?.w { "Dekódování loga: zrušení z platformy (${e::class.simpleName})" }
        VysledekDekodovani.Poskozeny
    } catch (e: PrilisVelkeRozmeryVyjimka) {
        logger?.w { "Dekódování loga: ${e::class.simpleName}" }
        VysledekDekodovani.PrilisVelkeRozmery
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // jen typ výjimky: zpráva může obsahovat cestu nebo obsah souboru
        logger?.w { "Dekódování loga selhalo: ${e::class.simpleName}" }
        VysledekDekodovani.Poskozeny
    }
}
