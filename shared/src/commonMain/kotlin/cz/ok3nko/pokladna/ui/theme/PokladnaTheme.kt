package cz.ok3nko.pokladna.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Vlastní schémata bez dynamic color (stejný vzhled na Androidu i iOS). Text proti pozadí >= 7:1
// (WCAG AAA), ovládací prvky (outline) >= 3:1 – spočtené hodnoty v popisu commitu.

private val SvetleBarvy = lightColorScheme(
    primary = Color(0xFF0B4A8F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E6FA),
    onPrimaryContainer = Color(0xFF0A2A4F),
    secondary = Color(0xFF3F5568),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E3EE),
    onSecondaryContainer = Color(0xFF1B2A38),
    error = Color(0xFFA60A1F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF5C0010),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111418),
    surfaceVariant = Color(0xFFE3E7EC),
    onSurfaceVariant = Color(0xFF3A4047),
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFFC4CAD1),
)

private val TmaveBarvy = darkColorScheme(
    primary = Color(0xFFA9CEFF),
    onPrimary = Color(0xFF06213F),
    primaryContainer = Color(0xFF12427A),
    onPrimaryContainer = Color(0xFFE1EEFF),
    secondary = Color(0xFFB8C8D8),
    onSecondary = Color(0xFF1E2C39),
    secondaryContainer = Color(0xFF33424F),
    onSecondaryContainer = Color(0xFFDCE6F0),
    error = Color(0xFFFFB3B0),
    onError = Color(0xFF4A0009),
    errorContainer = Color(0xFF8C1423),
    onErrorContainer = Color(0xFFFFDAD7),
    background = Color(0xFF101316),
    onBackground = Color(0xFFF1F3F5),
    surface = Color(0xFF101316),
    onSurface = Color(0xFFF1F3F5),
    surfaceVariant = Color(0xFF2A3037),
    onSurfaceVariant = Color(0xFFC6CCD3),
    outline = Color(0xFF8B939C),
    outlineVariant = Color(0xFF444B53),
)

private val PokladnaTvary = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PokladnaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalPokladnaRozmery provides PokladnaRozmery()) {
        MaterialTheme(
            colorScheme = if (darkTheme) TmaveBarvy else SvetleBarvy,
            typography = PokladnaTypografie,
            shapes = PokladnaTvary,
            content = content,
        )
    }
}

object PokladnaTheme {
    val rozmery: PokladnaRozmery
        @Composable
        @ReadOnlyComposable
        get() = LocalPokladnaRozmery.current
}
