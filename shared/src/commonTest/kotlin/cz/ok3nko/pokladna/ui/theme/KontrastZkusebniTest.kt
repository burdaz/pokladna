package cz.ok3nko.pokladna.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Kontrast zkušební palety (docs/45 kap. 3.4): text aspoň 4,5:1 proti pozadí, i u tlačítek (primary), chyb a textu
 * stavů; ovládací prvky (outline) aspoň 3:1. Vypnuté prvky Material 3 (38 % obsahu) tu nejsou, viz `ZkusebniBarvy.kt`.
 */
class KontrastZkusebniTest {
    private fun kontrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun texty(s: ColorScheme): Map<String, Pair<Color, Color>> = mapOf(
        "onBackground" to (s.onBackground to s.background),
        "onSurface" to (s.onSurface to s.surface),
        "onSurfaceVariant" to (s.onSurfaceVariant to s.surfaceVariant),
        "onSurfaceVariantNaSurface" to (s.onSurfaceVariant to s.surface),
        "onPrimary (tlačítko)" to (s.onPrimary to s.primary),
        "onSecondary" to (s.onSecondary to s.secondary),
        "onTertiary" to (s.onTertiary to s.tertiary),
        "onError" to (s.onError to s.error),
        "onPrimaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
        "onSecondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
        "onTertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
        "onErrorContainer" to (s.onErrorContainer to s.errorContainer),
        "inverseOnSurface" to (s.inverseOnSurface to s.inverseSurface),
        "onSurface na surfaceDim" to (s.onSurface to s.surfaceDim),
        "onSurface na surfaceBright" to (s.onSurface to s.surfaceBright),
        "onSurface na containeru nejnižším" to (s.onSurface to s.surfaceContainerLowest),
        "onSurface na containeru nízkém" to (s.onSurface to s.surfaceContainerLow),
        "onSurface na containeru" to (s.onSurface to s.surfaceContainer),
        "onSurface na containeru vysokém" to (s.onSurface to s.surfaceContainerHigh),
        "onSurface na containeru nejvyšším" to (s.onSurface to s.surfaceContainerHighest),
        // text a ikony v barvách tématu přímo na pozadí: textová tlačítka, chyby, odkazy
        "primary jako text na pozadí" to (s.primary to s.background),
        "secondary jako text na pozadí" to (s.secondary to s.background),
        "error jako text na pozadí" to (s.error to s.background),
        "error jako text na povrchu" to (s.error to s.surface),
    )

    private fun stavy(st: PokladnaStavy, povrch: Color): Map<String, Pair<Color, Color>> = mapOf(
        "ok" to (st.naOk to st.ok),
        "okKontejner" to (st.naOkKontejner to st.okKontejner),
        "varovani" to (st.naVarovani to st.varovani),
        "varovaniKontejner" to (st.naVarovaniKontejner to st.varovaniKontejner),
        "okJakoTextNaPovrchu" to (st.ok to povrch),
        "varovaniJakoTextNaPovrchu" to (st.varovani to povrch),
        "pruh zkoušky" to (st.naZkouska to st.zkouska),
    )

    private fun over(nazev: String, s: ColorScheme, st: PokladnaStavy) {
        (texty(s) + stavy(st, s.surface).mapKeys { "stav ${it.key}" }).forEach { (k, p) ->
            val c = kontrast(p.first, p.second)
            assertTrue(c >= 4.5, "$nazev $k: kontrast $c < 4,5:1")
        }
        val o = kontrast(s.outline, s.surface)
        assertTrue(o >= 3.0, "$nazev outline/surface: kontrast $o < 3:1")
    }

    @Test
    fun svetlaZkouskaSplnujeKontrast() = over("zkouška světlá", ZkusebniSvetleBarvy, ZkusebniSvetleStavy)

    @Test
    fun tmavaZkouskaSplnujeKontrast() = over("zkouška tmavá", ZkusebniTmaveBarvy, ZkusebniTmaveStavy)

    @Test
    fun pozadiJeOranzove() {
        // výrazná oranžová: červená složka plná, zelená střední, modrá nízká (světle i tmavě)
        listOf(ZkusebniSvetleBarvy.background, ZkusebniTmaveBarvy.background).forEach {
            assertTrue(it.red > it.green && it.green > it.blue, "pozadí není oranžové: $it")
        }
    }

    @Test
    fun vyberSchematuPodleRezimu() {
        assertSame(ZkusebniSvetleBarvy, barvy(tmave = false, zkusebni = true))
        assertSame(ZkusebniTmaveBarvy, barvy(tmave = true, zkusebni = true))
        // ostrý provoz a vývoj beze změny
        assertSame(SvetleBarvy, barvy(tmave = false, zkusebni = false))
        assertSame(TmaveBarvy, barvy(tmave = true, zkusebni = false))
        assertSame(SvetleStavy, stavy(tmave = false, zkusebni = false))
        assertSame(TmaveStavy, stavy(tmave = true, zkusebni = false))
        assertEquals(SvetleBarvy.background, barvy(false, false).background)
    }
}
