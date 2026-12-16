package cz.ok3nko.pokladna.core.db

import kotlin.coroutines.cancellation.CancellationException

/** Počet nevyřešených odložených DB (metadata exportu, docs/35 kap. 7.3); `-1` = nezjištěno. Blokující (výpis). */
internal fun Odkladani.pocetOdlozenych(): Int = try {
    odlozene().size
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
    -1
}

/**
 * Existují nevyřešené odložené DB (docs/31 kap. 5.2 krok 7 [C8 A]: úklid klíčů pak nic nemaže; fronta
 * `existujiOdlozene`, docs/28). Chyba čtení adresáře = `true` (fail-safe). Blokující (výpis adresáře).
 */
internal fun Odkladani.existujiOdlozene(): Boolean = try {
    odlozene().isNotEmpty()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
    // nečitelný adresář: odložené DB nejde vyloučit → úklid klíčů se odloží
    true
}
