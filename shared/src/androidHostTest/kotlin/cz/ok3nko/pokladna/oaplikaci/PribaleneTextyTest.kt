package cz.ok3nko.pokladna.oaplikaci

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Texty přibalené v aplikaci proti originálům v repu (testy běží v adresáři `shared/`). */
class PribaleneTextyTest {
    private fun pribaleny(nazev: String) = File("src/commonMain/composeResources/files/$nazev").readText()

    @Test
    fun zasadyJsouKopiePrivacyMd() {
        assertEquals(File("../PRIVACY.md").readText(), pribaleny("zasady.md"), "Změna PRIVACY.md patří i do zasady.md")
    }

    @Test
    fun licenceApacheJeKopieLicense() {
        assertEquals(File("../LICENSE").readText(), pribaleny("apache-2.0.txt"))
    }

    @Test
    fun zasadyObsahujiStejnyKontaktJakoAplikace() {
        val zasady = pribaleny("zasady.md")
        assertTrue(EMAIL_OSOBNI_UDAJE in zasady)
        assertTrue("$URL_KODU/issues" in zasady)
    }

    /**
     * Přibalené texty smí použít jen Markdown, který aplikace umí: žádné nerozpoznané značky ani seznam, tabulka
     * nebo citace slité do odstavce (chybí prázdný řádek před seznamem, číslovaný seznam).
     */
    @Test
    fun pribaleneTextyPouzivajiJenPodporovanyMarkdown() {
        val slity = Regex("""(?m)^\s*(- |\* |\d+\. |\||>|#)""")
        for (nazev in listOf("zasady.md", "licence-knihoven.md")) {
            val casti = pribaleny(nazev).trim().split(Regex("""\n\s*\n"""))
            casti.forEach { cast ->
                val radky = cast.lines()
                val nadpis = radky.size == 1 && cast.startsWith("#")
                val seznam = radky.all { it.startsWith("- ") }
                if (!nadpis && !seznam) assertFalse(slity.containsMatchIn(cast), "$nazev: $cast")
            }
            blokyMarkdownu(pribaleny(nazev)).forEach { blok ->
                val text = zobrazenyText(blok)
                assertFalse("**" in text || "](" in text || "`" in text || text.startsWith("#"), "$nazev: $text")
            }
        }
    }

    /** Text bloku Markdownu tak, jak se zobrazí (po formátování); prostý text a předěl se nekontrolují. */
    private fun zobrazenyText(blok: Blok): String = when (blok) {
        is Blok.Nadpis -> blok.text
        is Blok.Odstavec -> formatovanyText(blok.text, androidx.compose.ui.text.SpanStyle()).text
        is Blok.Bod -> formatovanyText(blok.text, androidx.compose.ui.text.SpanStyle()).text
        is Blok.ProstyText, Blok.Predel -> ""
    }

    /**
     * Knihovny jen v iOS binárce (Skiko, docs/53 kap. 7): každá z přehledu má v `licence-ios.txt` plné znění,
     * kromě licencí Apache 2.0, jejichž text je v `apache-2.0.txt`.
     */
    @Test
    fun licenceIosMajiPlnaZneni() {
        val prehled = pribaleny("licence-knihoven.md")
            .substringAfter("## Jen v aplikaci pro iPhone")
            .substringBefore("---")
        val zneni = pribaleny("licence-ios.txt")
        val oddily = Regex("""(?m)^===== (.+?) \(""").findAll(zneni).map { it.groupValues[1] }.toSet()
        val bezApache = Regex("""(?m)^- \*\*(.+?)\*\*.*$""").findAll(prehled)
            .filterNot { "Apache License 2.0)" in it.value }
            .map { it.groupValues[1] }
            .map { if (it == "runtime Kotlin/Native") "Boost Software License 1.0" else it }
            .toSet()
        assertTrue(bezApache.size >= 10, "přehled iOS knihoven nenalezen: $bezApache")
        assertEquals(emptySet(), bezApache - oddily, "chybí plné znění v licence-ios.txt")
        assertTrue(zneni.length > 40_000, "licence-ios.txt je podezřele krátký")
    }

    /** ThreeTenBP (`kotlin.time` ve stdlib, všechny platformy): přehled v obecné části a doslovné plné znění. */
    @Test
    fun licenceThreeTenBpMaPlneZneni() {
        val obecna = pribaleny("licence-knihoven.md").substringBefore("## Jen v aplikaci pro iPhone")
        assertTrue("**ThreeTenBP**" in obecna)
        val zneni = pribaleny("licence-threetenbp.txt")
        assertTrue("===== ThreeTenBP (BSD 3-Clause License) =====" in zneni)
        assertTrue("Copyright (c) 2007-present, Stephen Colebourne & Michael Nascimento Santos." in zneni)
        assertTrue("* Neither the name of JSR-310 nor the names of its contributors" in zneni)
        assertTrue("SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE." in zneni)
    }

    /** Nová přímá závislost (gradle/libs.versions.toml) musí přibýt i do přehledu licencí. */
    @Test
    fun licenceUvadejiVsechnyPrimeZavislosti() {
        val knihovny = File("../gradle/libs.versions.toml").readText()
            .substringAfter("[libraries]").substringBefore("[plugins]")
        val skupiny = Regex("""module\s*=\s*"([^:"]+):""").findAll(knihovny).map { it.groupValues[1] }.toList()
        val zaznamu = knihovny.lines().count { Regex("""^[\w-]+\s*=""").containsMatchIn(it) }
        assertEquals(zaznamu, skupiny.size, "nečitelný zápis v katalogu")
        val licence = pribaleny("licence-knihoven.md")
        val chybi = (skupiny.toSet() - JEN_NASTROJE).filterNot { s -> nazev(s)?.let { "**$it**" in licence } ?: false }
        assertEquals(emptyList(), chybi, "doplň do licence-knihoven.md a do nazev()")
    }

    /** Název knihovny v přehledu licencí podle skupiny závislosti; `null` = neznámá, ověř licenci a doplň. */
    private fun nazev(skupina: String): String? = when {
        skupina.startsWith("androidx.") -> "AndroidX"
        skupina.startsWith("org.jetbrains.compose.") -> "Compose Multiplatform"
        skupina.startsWith("org.jetbrains.androidx.") -> "Compose Multiplatform"
        else -> NAZVY[skupina.substringAfterLast('.')]
    }

    private companion object {
        /** Lint a testy; do aplikace se nedostanou. */
        val JEN_NASTROJE = setOf("dev.detekt", "com.pinterest.ktlint", "androidx.test")

        /** Podle konce skupiny: celé názvy síťových knihoven nesmí být v `shared` ani v testech (kontrola-site S1). */
        val NAZVY = mapOf(
            "kotlinx" to "Kotlin a knihovny kotlinx",
            "ktor" to "Ktor",
            "sqldelight" to "SQLDelight",
            "insert-koin" to "Koin",
            "touchlab" to "Kermit",
            "kable" to "Kable",
            "vinceglb" to "FileKit",
        )
    }
}
