package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.StateFlow

/** Stav aplikace v popředí (docs/32 kap. 7.3): [viditelne] = aplikace je vidět, [odemceno] = telefon je odemčený. */
internal data class Popredi(val viditelne: Boolean, val odemceno: Boolean)

/** Zdroj stavu popředí: Android `ProcessLifecycleOwner` + `KeyguardManager`, iOS zatím konstanta. */
internal interface StavPopredi {
    val stav: StateFlow<Popredi>
}
