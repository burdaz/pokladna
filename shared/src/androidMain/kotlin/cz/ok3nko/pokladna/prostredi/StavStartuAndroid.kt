package cz.ok3nko.pokladna.prostredi

import org.koin.core.context.GlobalContext

/**
 * Pro `MainActivity` (docs/27 kap. 2.4, P4 A): `true` jen při [StavStartu.Povoleno] v grafu Koinu.
 * Graf nespuštěný nebo bez stavu = `false` (fail-closed: pak se o BLE oprávnění nežádá).
 */
fun jeStartPovolen(): Boolean = GlobalContext.getOrNull()?.getOrNull<StavStartu>() is StavStartu.Povoleno
