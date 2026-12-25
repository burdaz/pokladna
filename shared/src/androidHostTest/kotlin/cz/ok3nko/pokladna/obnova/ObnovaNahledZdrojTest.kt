package cz.ok3nko.pokladna.obnova

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Čekající tržby na obrazovce náhledu (docs/43 kap. 2.8, R11). Kontroluje se zdroj a `strings_obnova.xml`, Compose se
 * na hostiteli nevykresluje.
 */
class ObnovaNahledZdrojTest {
    private val texty = Regex("""<string name="(\w+)">(.*?)</string>""")
        .findAll(File("src/commonMain/composeResources/values/strings_obnova.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    /** Bez komentářů a bílých znaků, ať test není křehký na formátování. */
    private fun zdroj(soubor: String) = File("src/commonMain/kotlin/cz/ok3nko/pokladna/obnova/$soubor").readText()
        .replace(Regex("""//[^\n]*"""), "")
        .replace(Regex("""\s+"""), "")

    @Test
    fun nahledUkazeSouctyAObdobiCekajicich() {
        val nahled = zdroj("ObnovaNahled.kt")
        assertTrue("Pocty(n)}" in nahled.substringAfter("funNahledZalohy(").substringBefore("privatefunPocty("))
        // jen v části Pocty, pod podmínkou čekajících a před otevřenou QR
        val cekajici = nahled.substringAfter("privatefunPocty(").substringAfter("n.cekajici?.let{c->", "")
            .substringBefore("n.qr?.let")
        assertTrue("restore_preview_waiting_sums,formatKc(c.kladne),formatKc(c.zaporne))" in cekajici)
        assertTrue("restore_preview_waiting_period,obdobi(c.od,c.doo))" in cekajici)
        assertEquals("Čekající částky: prodeje %1\$s, storna %2\$s", texty["restore_preview_waiting_sums"])
        assertEquals("Čekající tržby z období: %1\$s", texty["restore_preview_waiting_period"])
    }

    /** `NahledObnovy` tu nejde vyrobit (interní token), proto se převod do `NahledUi` kontroluje ve zdroji. */
    @Test
    fun prevodZJadraPredaCekajici() {
        val prevod = zdroj("ObnovaPristup.kt").substringAfter("NahledObnovy.naUi()=NahledUi(", "").substringBefore(")")
        assertTrue(",ceka=ceka," in prevod)
        assertTrue(",cekajici=cekajici," in prevod)
    }

    @Test
    fun varovaniJePrvniAJenPriCekajicich() {
        val varovani = zdroj("ObnovaObsah.kt").substringAfter("privatefunVarovani(")
        val pruh = "if(n.cekajici!=null){StavovyPruh(UrovenStavu.VAROVANI," +
            "stringResource(Res.string.restore_warning_waiting))}"
        assertTrue(pruh in varovani)
        assertTrue(varovani.indexOf(pruh) < varovani.indexOf("VarovaniNahledu.PRODEJE_PO_ZALOZE"))
        val text = texty.getValue("restore_warning_waiting")
        for (cast in listOf("odešlou", "pod vaším certifikátem", "jen vlastní zálohu")) assertTrue(cast in text, cast)
    }
}
