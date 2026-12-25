package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import com.juul.kable.logs.Logging
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Redakce logu Kable (docs/53 kap. 6.2, Q10): jen varování a chyby, typ výjimky bez textu, bez identifikátoru. */
class LogKableTest {
    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<Pair<Severity, String>>()
        val vyjimky = mutableListOf<Throwable?>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += severity to message
            vyjimky += throwable
        }
    }

    private val zaznam = Zaznam()
    private val log = Logger(loggerConfigInit(zaznam, minSeverity = Severity.Verbose), "test")

    @Test
    fun nastaveniKableJenVarovaniAPevnyIdentifikator() {
        val nastaveni = Logging().apply(logovaniKable(log))
        assertEquals(Logging.Level.Warnings, nastaveni.level)
        assertEquals("tiskarna", nastaveni.identifier)
        assertIs<EngineKable>(nastaveni.engine)
    }

    @Test
    fun nizsiUrovneSeZahodi() {
        val engine = EngineKable(log)
        engine.verbose(null, "Kable", "data 01 02 03")
        engine.debug(null, "Kable", "data 01 02 03")
        engine.info(null, "Kable", "připojeno")
        assertTrue(zaznam.zpravy.isEmpty())
    }

    @Test
    fun zVyjimkyJenTypNikdyText() {
        val engine = EngineKable(log)
        val chyba = IllegalStateException("Peripheral 1b0e8c4a-3d9f-4f6e-9b2a-7c1d2e3f4a5b PT-210")
        engine.warn(chyba, "Kable", "první")
        engine.error(chyba, "Kable", "druhá")
        engine.assert(chyba, "Kable", "třetí")
        engine.warn(null, "Kable", "bez výjimky")
        assertEquals(4, zaznam.zpravy.size)
        assertTrue(zaznam.zpravy.all { it.first == Severity.Warn }, "vše jako varování")
        assertEquals("Kable: první (IllegalStateException)", zaznam.zpravy[0].second)
        assertEquals("Kable: bez výjimky", zaznam.zpravy[3].second)
        assertTrue(zaznam.vyjimky.all { it == null }, "výjimka se zapisovači nepředává (nesla by text)")
        assertFalse(zaznam.zpravy.any { "1b0e8c4a" in it.second || "PT-210" in it.second })
    }

    @Test
    fun dlouhaZpravaSeZkratiABezLoggeruNicNespadne() {
        EngineKable(log).warn(null, "Kable", "x".repeat(1_000))
        assertEquals("Kable: " + "x".repeat(200), zaznam.zpravy.single().second)
        EngineKable(null).error(IllegalStateException(), "Kable", "x")
    }
}
