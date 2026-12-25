package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import platform.Foundation.NSSystemClockDidChangeNotification

/**
 * Změna systémového času (docs/52 kap. 8): [prepocitej] pro každé z povolených [prostredi] (bez otevřené DB nedělá
 * nic). Výjimka u jednoho prostředí nezastaví další a neprojde do bloku Objective-C. Vrací funkci pro odhlášení.
 */
internal fun pozorujZmenuCasu(
    prostredi: Set<EetEnvironment>,
    prepocitej: (EetEnvironment) -> Unit,
    logger: Logger?,
    pozoruj: (String?, () -> Unit) -> () -> Unit = ::pozorujOznameni,
): () -> Unit = pozoruj(NSSystemClockDidChangeNotification) {
    for (p in prostredi) {
        try {
            prepocitej(p)
        } catch (
            // záměrně Throwable: výjimka Kotlinu v bloku Objective-C by shodila proces
            @Suppress("TooGenericExceptionCaught") e: Throwable,
        ) {
            logger?.w(tag = TAG_POZADI) { "zmena casu: ${e::class.simpleName}" }
        }
    }
}
