package cz.ok3nko.pokladna.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

class KontrastTest {
    private fun kontrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun texty(s: ColorScheme): Map<String, Pair<Color, Color>> = mapOf(
        "primary" to (s.onPrimary to s.primary),
        "primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
        "secondary" to (s.onSecondary to s.secondary),
        "secondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
        "tertiary" to (s.onTertiary to s.tertiary),
        "tertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
        "error" to (s.onError to s.error),
        "errorContainer" to (s.onErrorContainer to s.errorContainer),
        "surface" to (s.onSurface to s.surface),
        "surfaceVariant" to (s.onSurfaceVariant to s.surfaceVariant),
        "surfaceVariantNaSurface" to (s.onSurfaceVariant to s.surface),
        "background" to (s.onBackground to s.background),
        "surfaceDim" to (s.onSurface to s.surfaceDim),
        "surfaceBright" to (s.onSurface to s.surfaceBright),
        "surfaceContainerLowest" to (s.onSurface to s.surfaceContainerLowest),
        "surfaceContainerLow" to (s.onSurface to s.surfaceContainerLow),
        "surfaceContainer" to (s.onSurface to s.surfaceContainer),
        "surfaceContainerHigh" to (s.onSurface to s.surfaceContainerHigh),
        "surfaceContainerHighest" to (s.onSurface to s.surfaceContainerHighest),
        "inverseSurface" to (s.inverseOnSurface to s.inverseSurface),
    )

    private fun stavy(s: PokladnaStavy, povrch: Color): Map<String, Pair<Color, Color>> = mapOf(
        "ok" to (s.naOk to s.ok),
        "okKontejner" to (s.naOkKontejner to s.okKontejner),
        "varovani" to (s.naVarovani to s.varovani),
        "varovaniKontejner" to (s.naVarovaniKontejner to s.varovaniKontejner),
        "playground" to (s.naPlayground to s.playground),
        "okNaPovrchu" to (s.ok to povrch),
        "varovaniNaPovrchu" to (s.varovani to povrch),
    )

    private fun over(nazev: String, s: ColorScheme, st: PokladnaStavy) {
        (texty(s) + stavy(st, s.surface).mapKeys { "stav ${it.key}" }).forEach { (k, p) ->
            val c = kontrast(p.first, p.second)
            assertTrue(c >= 7.0, "$nazev $k: kontrast $c < 7:1")
        }
        val o = kontrast(s.outline, s.surface)
        assertTrue(o >= 3.0, "$nazev outline/surface: kontrast $o < 3:1")
    }

    @Test
    fun svetleSchemaSplnujeKontrast() = over("svetle", SvetleBarvy, SvetleStavy)

    @Test
    fun tmaveSchemaSplnujeKontrast() = over("tmave", TmaveBarvy, TmaveStavy)
}
