@file:Suppress("MatchingDeclarationName") // soubor = převod textu na bloky a formátování, Blok je jejich typ

package cz.ok3nko.pokladna.oaplikaci

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/** Část přibaleného dokumentu (zásady soukromí, licence). */
internal sealed interface Blok {
    data class Nadpis(val uroven: Int, val text: String) : Blok
    data class Odstavec(val text: String) : Blok
    data class Bod(val text: String) : Blok

    /** Odstavec prostého textu (plná znění licencí): zobrazí se doslova, bez značek Markdownu. */
    data class ProstyText(val text: String) : Blok
    data object Predel : Blok
}

private val PRAZDNY_RADEK = Regex("""\n\s*\n""")
private val NADPIS = Regex("""^(#{1,3}) (.+)$""")
private val ZNACKY = Regex("""\*\*.+?\*\*|`.+?`|\[(.+?)]\((.+?)\)|\*.+?\*""")

/** Jen podmnožina Markdownu, kterou přibalené texty používají: nadpisy, odrážky, předěl a odstavce. */
internal fun blokyMarkdownu(text: String): List<Blok> = text.trim().split(PRAZDNY_RADEK).flatMap { cast ->
    val radky = cast.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val nadpis = radky.singleOrNull()?.let { NADPIS.matchEntire(it) }
    when {
        nadpis != null -> listOf(Blok.Nadpis(nadpis.groupValues[1].length, nadpis.groupValues[2]))
        radky == listOf("---") -> listOf(Blok.Predel)
        radky.all { it.startsWith("- ") } -> radky.map { Blok.Bod(it.removePrefix("- ")) }
        else -> listOf(Blok.Odstavec(radky.joinToString(" ")))
    }
}

/**
 * Prostý text zalomený na pevnou šířku (plná znění licencí): odstavce bez zalomení, aby se na telefonu četly.
 * Hvězdičky, závorky a obrácené apostrofy jsou součástí textu licence, proto se nevykládají jako Markdown.
 */
internal fun blokyProstehoTextu(text: String): List<Blok> = text.trim().split(PRAZDNY_RADEK).map { cast ->
    Blok.ProstyText(cast.lines().joinToString(" ") { it.trim() })
}

/** Tučně, kurzíva, `kód` a odkazy; ostatní text beze změny. */
internal fun formatovanyText(text: String, odkaz: SpanStyle): AnnotatedString =
    buildAnnotatedString { pripoj(text, TextLinkStyles(style = odkaz)) }

private fun AnnotatedString.Builder.pripoj(text: String, odkaz: TextLinkStyles) {
    var od = 0
    ZNACKY.findAll(text).forEach { m ->
        append(text.substring(od, m.range.first))
        val cele = m.value
        when {
            cele.startsWith("**") ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { pripoj(cele.removeSurrounding("**"), odkaz) }

            cele.startsWith("`") ->
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(cele.removeSurrounding("`")) }

            cele.startsWith("[") -> {
                val (popis, url) = m.destructured
                withLink(LinkAnnotation.Url(url, odkaz)) { append(popis) }
            }

            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { pripoj(cele.removeSurrounding("*"), odkaz) }
        }
        od = m.range.last + 1
    }
    append(text.substring(od))
}
