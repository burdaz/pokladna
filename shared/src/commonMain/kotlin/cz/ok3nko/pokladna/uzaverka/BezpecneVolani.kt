package cz.ok3nko.pokladna.uzaverka

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlin.coroutines.cancellation.CancellationException

/**
 * Volání `core` bez pádu ViewModelu: [CancellationException] se propustí, jiná výjimka je `Chyba`; do logu jen
 * `simpleName` (žádné zprávy, částky ani čísla dokladů).
 */
internal suspend fun <T> bezpecne(
    logger: Logger?,
    operace: String,
    blok: suspend () -> UzaverkaVysledek<T>,
): UzaverkaVysledek<T> = try {
    blok()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    val typ = e::class.simpleName ?: "Exception"
    logger?.w { "$operace vyjimka=$typ" }
    UzaverkaVysledek.Chyba(typ)
}
