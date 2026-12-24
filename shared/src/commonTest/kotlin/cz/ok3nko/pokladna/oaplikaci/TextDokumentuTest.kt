package cz.ok3nko.pokladna.oaplikaci

import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextDokumentuTest {

    @Test
    fun rozdeliDokumentNaBloky() {
        val text = "# Nadpis\n\nPrvní\nodstavec.\n\n- jedna\n- dvě\n\n---\n\n## Druhý\n"
        assertEquals(
            listOf(
                Blok.Nadpis(1, "Nadpis"),
                Blok.Odstavec("První odstavec."),
                Blok.Bod("jedna"),
                Blok.Bod("dvě"),
                Blok.Predel,
                Blok.Nadpis(2, "Druhý"),
            ),
            blokyMarkdownu(text),
        )
    }

    @Test
    fun prostyTextSpojiZalomeneRadky() {
        assertEquals(
            listOf(Blok.ProstyText("A b"), Blok.ProstyText("- c * d")),
            blokyProstehoTextu("   A\n     b\n\n   - c\n   * d\n"),
        )
    }

    /** Licence obsahují hvězdičky, závorky a „odkazy“ v Markdownu (libjpeg-turbo): musí zůstat doslova. */
    @Test
    fun prostyTextNeniMarkdown() {
        val text = "# *a* **b** `c` [README.ijg](README.ijg)"
        assertEquals(listOf(Blok.ProstyText(text)), blokyProstehoTextu(text))
    }

    @Test
    fun formatujeZnackyAOdkazy() {
        val t = formatovanyText("*A* **b [c](https://d.cz)** `e.*` f", SpanStyle())
        assertEquals("A b c e.* f", t.text)
        assertEquals(1, t.spanStyles.count { it.item.fontStyle == FontStyle.Italic })
        assertEquals(1, t.spanStyles.count { it.item.fontWeight == FontWeight.Bold })
        val odkazy = t.getLinkAnnotations(0, t.length)
        assertEquals(listOf("https://d.cz"), odkazy.map { (it.item as LinkAnnotation.Url).url })
    }

    @Test
    fun adresuKterouTelefonNeotevreNabidneKOpsani() {
        var umi = false
        val odkazy = Odkazy(
            object : UriHandler {
                override fun openUri(uri: String) = require(umi) { "žádná aplikace" }
            },
        )
        odkazy.otevri("mailto:$EMAIL_OSOBNI_UDAJE")
        assertEquals(EMAIL_OSOBNI_UDAJE, odkazy.nejdeOtevrit)
        umi = true
        odkazy.otevri(URL_HLASENI)
        assertNull(odkazy.nejdeOtevrit)
    }
}
