package cz.ok3nko.pokladna.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// Kostra tématu (kontrakt). Barvy, typografii a tvary doladí designer; bez dynamic color.

private val SvetleBarvy = lightColorScheme(
    primary = Color(0xFF0B4F8A),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
)

private val TmaveBarvy = darkColorScheme(
    primary = Color(0xFF9CCBFF),
    onPrimary = Color(0xFF00213F),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFF2F2F2),
)

@Composable
fun PokladnaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalPokladnaRozmery provides PokladnaRozmery()) {
        MaterialTheme(
            colorScheme = if (darkTheme) TmaveBarvy else SvetleBarvy,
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
