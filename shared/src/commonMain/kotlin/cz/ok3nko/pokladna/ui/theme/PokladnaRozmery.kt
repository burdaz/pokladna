package cz.ok3nko.pokladna.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Rozměry pokladny (velká tlačítka pro práci na stánku). Přístup: PokladnaTheme.rozmery. */
@Immutable
data class PokladnaRozmery(
    val hlavniAkceVyska: Dp = 64.dp,
    val tlacitkoVyska: Dp = 56.dp,
    val dotykMin: Dp = 48.dp,
    val okraj: Dp = 16.dp,
    val mezera: Dp = 12.dp,
)

internal val LocalPokladnaRozmery = staticCompositionLocalOf { PokladnaRozmery() }
