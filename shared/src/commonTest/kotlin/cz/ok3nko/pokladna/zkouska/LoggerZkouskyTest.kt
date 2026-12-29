package cz.ok3nko.pokladna.zkouska

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import cz.ok3nko.pokladna.prostredi.logovaniProTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** docs/56 Q7 A: řádky zkoušky ve společném logu procesu se poznají podle tagu, obsah se nemění. */
class LoggerZkouskyTest {
    private data class Radek(val uroven: Severity, val zprava: String, val tag: String, val chyba: Throwable?)

    private class Zaznam(private val povoleno: (String, Severity) -> Boolean = { _, _ -> true }) : LogWriter() {
        val radky = mutableListOf<Radek>()

        override fun isLoggable(tag: String, severity: Severity): Boolean = povoleno(tag, severity)

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            radky += Radek(severity, message, tag, throwable)
        }
    }

    @Test
    fun kazdyTagSeOznaciPraveJednou() {
        val cil = Zaznam()
        val w = ZnackovaciWriter(cil)
        for (tag in listOf("DB", "", TAG_ZKOUSKY, "Zkouskax")) w.log(Severity.Info, "z", tag, null)
        assertEquals(listOf("Zkouska.DB", "Zkouska", "Zkouska", "Zkouska.Zkouskax"), cil.radky.map { it.tag })
    }

    @Test
    fun urovenZpravaIChybaProjdouBezeZmeny() {
        val cil = Zaznam()
        val chyba = IllegalStateException("x")
        ZnackovaciWriter(cil).log(Severity.Error, "zpráva", "Fronta", chyba)
        assertEquals(Radek(Severity.Error, "zpráva", "Zkouska.Fronta", chyba), cil.radky.single())
        assertSame(chyba, cil.radky.single().chyba)
    }

    @Test
    fun oZapisuRozhodujeCilPodleOznacenehoTagu() {
        val w = ZnackovaciWriter(Zaznam { tag, s -> tag == "Zkouska.DB" && s >= Severity.Warn })
        assertTrue(w.isLoggable("DB", Severity.Warn))
        assertFalse(w.isLoggable("DB", Severity.Info))
        assertFalse(w.isLoggable("Jiny", Severity.Warn))
    }

    /** Logger zkoušky i ostrý logger píší do týchž writerů procesu; ostré řádky značku nemají. */
    @Test
    fun loggerZkouskyPiseDoLoguProcesuSeZnackou() {
        val udalosti = mutableListOf<String>()
        val logovani = logovaniProTest(udalosti)
        val zkouska = loggerZkousky(logovani)
        zkouska.i(tag = "DB") { "ze zkoušky" }
        zkouska.w { "bez tagu" }
        zkouska.withTag("Fronta").i { "s tagem" }
        logovani.logger.i(tag = "DB") { "ostrý" }
        assertEquals(
            listOf(
                "log:Info:Zkouska.DB:ze zkoušky",
                "log:Warn:Zkouska:bez tagu",
                "log:Info:Zkouska.Fronta:s tagem",
                "log:Info:DB:ostrý",
            ),
            udalosti,
        )
        assertEquals(logovani.minUroven, zkouska.config.minSeverity)
    }
}
