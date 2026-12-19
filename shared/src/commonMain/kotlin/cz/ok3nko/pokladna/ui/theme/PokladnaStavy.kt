package cz.ok3nko.pokladna.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val POZADI_PRUHU_ZKOUSKY = Color(0xFF1A0F00)

/**
 * Stavové barvy mimo Material 3 (úspěch, varování, pruh playgroundu). Chyba = `error`/`errorContainer`.
 * Dvojice „text na pozadí“ ≥ 7:1 (`KontrastTest`). Stav se nikdy neukazuje jen barvou (ikona + text).
 */
@Immutable
data class PokladnaStavy(
    val ok: Color,
    val naOk: Color,
    val okKontejner: Color,
    val naOkKontejner: Color,
    val varovani: Color,
    val naVarovani: Color,
    val varovaniKontejner: Color,
    val naVarovaniKontejner: Color,
    val playground: Color,
    val naPlayground: Color,
    /** Velký pruh zkušebního režimu (docs/45 kap. 3.4): tmavý pruh s bílým textem, vždy jiný než oranžové téma. */
    val zkouska: Color = POZADI_PRUHU_ZKOUSKY,
    val naZkouska: Color = Color.White,
)

internal val SvetleStavy = PokladnaStavy(
    ok = Color(0xFF14582A),
    naOk = Color(0xFFFFFFFF),
    okKontejner = Color(0xFFD7F0DC),
    naOkKontejner = Color(0xFF0B3D1A),
    varovani = Color(0xFF7A4B00),
    naVarovani = Color(0xFFFFFFFF),
    varovaniKontejner = Color(0xFFFFE9B0),
    naVarovaniKontejner = Color(0xFF3D2A00),
    playground = Color(0xFFFFB300),
    naPlayground = Color(0xFF000000),
)

internal val TmaveStavy = PokladnaStavy(
    ok = Color(0xFF8FD9A2),
    naOk = Color(0xFF05260F),
    okKontejner = Color(0xFF11431F),
    naOkKontejner = Color(0xFFC9F0D2),
    varovani = Color(0xFFFFC857),
    naVarovani = Color(0xFF2B1D00),
    varovaniKontejner = Color(0xFF4A3500),
    naVarovaniKontejner = Color(0xFFFFE2A0),
    playground = Color(0xFFFFB300),
    naPlayground = Color(0xFF000000),
)

/** Světlá zkouška: stavový text na oranžovém pozadí tmavší (kontrast ≥ 4,5:1), kontejnery beze změny. */
internal val ZkusebniSvetleStavy = SvetleStavy.copy(
    ok = Color(0xFF0B3D1A),
    varovani = Color(0xFF4A2C00),
)

internal val ZkusebniTmaveStavy = TmaveStavy

internal val LocalPokladnaStavy = staticCompositionLocalOf { SvetleStavy }
