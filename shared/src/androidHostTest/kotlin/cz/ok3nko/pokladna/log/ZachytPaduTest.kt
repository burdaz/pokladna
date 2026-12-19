package cz.ok3nko.pokladna.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ZachytPaduTest {
    private val adresar = createTempDirectory("pad").toFile()
    private val soubor = File(adresar, SOUBOR_PADU)
    private val zapsano = mutableListOf<String>()
    private val logger = Logger(
        StaticConfig(
            logWriterList = listOf(
                object : LogWriter() {
                    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                        zapsano += "$severity $tag $message"
                    }
                },
            ),
        ),
    )

    @AfterTest
    fun uklid() {
        adresar.deleteRecursively()
    }

    private val citliva =
        IllegalStateException("EIČ CZ1234567890\nheslo=tajne", IllegalArgumentException("ucet 19-2000145399/0800"))

    @Test
    fun padSeZapiseBezTextuVyjimkyAPredaPuvodniObsluze() {
        val predano = mutableListOf<Throwable>()
        ZachytPadu(soubor, { _, e -> predano += e }, "0.2.0 (200)") { 1_797_066_930_123L }
            .uncaughtException(Thread.currentThread(), citliva)

        assertEquals(listOf<Throwable>(citliva), predano)
        val radky = soubor.readLines()
        assertEquals("cas=2026-12-12T09:15:30.123Z verze=0.2.0 (200)", radky[0])
        assertContains(radky[1], "vyjimka=java.lang.IllegalStateException < ${javaClass.name}")
        assertContains(radky[2], "pricina=java.lang.IllegalArgumentException < ${javaClass.name}")
        assertEquals(3, radky.size)
        for (tajne in listOf("CZ1234567890", "tajne", "heslo", "2000145399")) assertFalse(tajne in soubor.readText())
    }

    @Test
    fun dalsiStartPrepisePadDoLoguPraveJednou() {
        soubor.writeText(popisPadu(citliva, 0, "0.2.0 (200)"))
        prevezmiPad(soubor, logger)
        assertEquals(3, zapsano.size)
        assertTrue(zapsano.all { it.startsWith("Error $TAG_PAD předchozí běh skončil pádem: ") })
        assertFalse(soubor.exists())
        prevezmiPad(soubor, logger)
        assertEquals(3, zapsano.size)
    }

    @Test
    fun selhaniZapisuNezabraniPuvodniObsluze() {
        var predano = 0
        ZachytPadu(File(adresar, "neexistuje/pad.txt"), { _, _ -> predano++ }, "1")
            .uncaughtException(Thread.currentThread(), citliva)
        assertEquals(1, predano)
    }

    @Test
    fun hlubokyZasobnikIPricinyMajiOmezenouDelku() {
        fun zanor(n: Int): Nothing = if (n == 0) throw IllegalStateException(citliva) else zanor(n - 1)
        val e = runCatching { zanor(500) }.exceptionOrNull()!!
        val text = popisPadu(RuntimeException(RuntimeException(e)), 0, "1")
        assertEquals(4, text.lines().size)
        assertTrue(text.length < 12 * 1024, "${text.length}")
    }

    @Test
    fun poskozenyZaznamSeOmeziASmaze() {
        soubor.writeText((1..50).joinToString("\n") { "x".repeat(10_000) })
        prevezmiPad(soubor, logger)
        assertEquals(4, zapsano.size)
        assertTrue(zapsano.all { it.length < 5_000 })
        assertFalse(soubor.exists())
    }
}
