package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Texty o rozměrech loga (docs/51 kap. 7.2): zástupné znaky `%1$d`, `%2$d`, `%3$d` a čísla dosazovaná v `LogoObsah`.
 * Kontroluje se `strings_uctenka_logo.xml` a zdroj, Compose se na hostiteli nevykresluje.
 */
class LogoTextyRozmeruZdrojTest {
    private val texty = Regex("""<string name="(\w+)">(.*?)</string>""")
        .findAll(File("src/commonMain/composeResources/values/strings_uctenka_logo.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    private val obsah = File("src/commonMain/kotlin/cz/ok3nko/pokladna/nastaveni/uctenka/logo/LogoObsah.kt")
        .readText().replace(Regex("""\s+"""), " ")

    private fun dosad(klic: String): String {
        val cisla = listOf(LogoUctenky.MAX_SIRKA, LogoUctenky.MAX_VYSKA, MezeRozmeru.MAX_STRANA)
        return cisla.foldIndexed(texty.getValue(klic)) { i, t, c -> t.replace("%${i + 1}\$d", c.toString()) }
    }

    @Test
    fun obaTextyMajiPresneTriZastupneZnaky() {
        for (klic in listOf("receipt_logo_help_size", "receipt_logo_err_dimensions")) {
            val z = Regex("""%\d+\$\w""").findAll(texty.getValue(klic)).map { it.value }.toList()
            assertEquals(listOf("%1\$d", "%2\$d", "%3\$d"), z.sorted(), klic)
        }
    }

    @Test
    fun poDosazeniObsahujeRamecekA2000() {
        for (klic in listOf("receipt_logo_help_size", "receipt_logo_err_dimensions")) {
            val t = dosad(klic)
            assertTrue("%" !in t, "nedosazené: $t")
            assertTrue("384 × 240" in t, t)
            assertTrue("2000" in t, t)
        }
        assertEquals(
            "Obrázek má víc než 2000 px na stranu. Ideálně 384 × 240 px, černobílý obrázek ve formátu PNG.",
            dosad("receipt_logo_err_dimensions"),
        )
    }

    @Test
    fun obsahDosazujeCislaVeSpravnemPoradi() {
        for (klic in listOf("help_size", "err_dimensions")) {
            val volani = Regex("""Res\.string\.receipt_logo_$klic,(.*?)\)""").find(obsah)?.groupValues?.get(1)
            assertEquals(
                "LogoUctenky.MAX_SIRKA, LogoUctenky.MAX_VYSKA, MezeRozmeru.MAX_STRANA,".replace(" ", ""),
                volani?.replace(" ", ""),
                klic,
            )
        }
    }
}
