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

    /** Po formátování nesmí v textu zůstat značky Markdownu ani se ztratit část textu. */
    @Test
    fun pribaleneTextyNemajiNerozpoznaneZnacky() {
        for (nazev in listOf("zasady.md", "licence-knihoven.md")) {
            blokyMarkdownu(pribaleny(nazev)).forEach { blok ->
                val text = when (blok) {
                    is Blok.Nadpis -> blok.text
                    is Blok.Odstavec -> formatovanyText(blok.text, androidx.compose.ui.text.SpanStyle()).text
                    is Blok.Bod -> formatovanyText(blok.text, androidx.compose.ui.text.SpanStyle()).text
                    Blok.Predel -> ""
                }
                assertFalse("**" in text || "](" in text || "`" in text || text.startsWith("#"), "$nazev: $text")
            }
        }
    }

    /** Nová přímá závislost (gradle/libs.versions.toml) musí přibýt i do přehledu licencí. */
    @Test
    fun licenceUvadejiVsechnyPrimeZavislosti() {
        val knihovny = File("../gradle/libs.versions.toml").readText()
            .substringAfter("[libraries]").substringBefore("[plugins]")
        val skupiny = Regex("""module = "([^:"]+):([^"]+)"""").findAll(knihovny)
            .map { it.groupValues[1] to it.groupValues[2] }
            .filterNot { (skupina, _) -> skupina in JEN_NASTROJE }
            .map { it.first }.toSet()
        assertTrue(skupiny.size > 10, "katalog se nepodařilo přečíst: $skupiny")
        val uvedene = Regex("`([^`]+)`").findAll(pribaleny("licence-knihoven.md")).map { it.groupValues[1] }.toList()
        val chybi = skupiny.filterNot { s ->
            uvedene.any { u -> if (u.endsWith(".*")) s.startsWith(u.removeSuffix("*")) else s == u }
        }
        assertEquals(emptyList(), chybi, "doplň do licence-knihoven.md")
    }

    private companion object {
        /** Lint a testy; do aplikace se nedostanou. */
        val JEN_NASTROJE = setOf("dev.detekt", "com.pinterest.ktlint", "androidx.test")
    }
}
