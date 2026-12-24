@file:OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class, ExperimentalUuidApi::class)

package cz.ok3nko.pokladna.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.log.ZaznamPadu
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import kotlin.experimental.ExperimentalNativeApi
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class ZachytPaduIosTest {
    private val adresar = NSTemporaryDirectory().trimEnd('/') + "/pad-" + Uuid.random()
    private val soubor = "$adresar/${ZaznamPadu.NAZEV}"
    private val zaznam = ZaznamPadu(adresar)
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

    private val citliva =
        IllegalStateException("EIČ CZ1234567890\nheslo=tajne", IllegalArgumentException("ucet 19-2000145399/0800"))

    @BeforeTest
    fun priprav() {
        NSFileManager.defaultManager.createDirectoryAtPath(adresar, true, null, null)
    }

    @AfterTest
    fun uklid() {
        NSFileManager.defaultManager.removeItemAtPath(adresar, null)
    }

    private fun obsah(): String? = NSString.stringWithContentsOfFile(soubor, NSUTF8StringEncoding, null)

    /** Vyhozená výjimka (se zásobníkem z místa vyhození). */
    private fun vyhozena(e: Throwable): Throwable = runCatching { throw e }.exceptionOrNull()!!

    private fun hluboka(n: Int): Nothing {
        if (n == 0) throw IllegalStateException(citliva)
        hluboka(n - 1)
    }

    @Test
    fun padSeZapiseBezTextuVyjimkyACest() {
        ZachytPaduIos(zaznam, "0.3.0 (300)") { 1_797_066_930_123L }.zapis(vyhozena(citliva))

        val text = assertNotNull(obsah())
        val radky = text.lines()
        assertEquals("cas=2026-12-12T09:15:30.123Z verze=0.3.0 (300)", radky[0])
        assertEquals(3, radky.size)
        assertContains(radky[1], "vyjimka=kotlin.IllegalStateException < kfun:")
        assertContains(radky[2], "pricina=kotlin.IllegalArgumentException")
        for (tajne in listOf("CZ1234567890", "tajne", "heslo", "2000145399", "/", "Users")) {
            assertFalse(tajne in text, "$tajne v záznamu:\n$text")
        }
    }

    @Test
    fun symbolyZeSkutecnehoZasobnikuObsahujiMistoVyhozeni() {
        val e = runCatching { hluboka(3) }.exceptionOrNull()!!
        // skutečný řádek nese adresu i cestu ke zdroji; soukromá funkce má symbol `….hluboka#internal`
        assertContains(popisPaduIos(e, 0, "1"), "< kfun:cz.ok3nko.pokladna.log.ZachytPaduIosTest.hluboka#internal")
    }

    @Test
    fun hlubokyZasobnikMaNejvys20RamcuNaVyjimku() {
        val e = runCatching { hluboka(200) }.exceptionOrNull()!!
        val radky = popisPaduIos(RuntimeException(RuntimeException(e)), 0, "1").lines()
        assertEquals(4, radky.size, "řetěz nejvýš 3 výjimek")
        assertEquals(20, radky[3].split(" < ").size - 1)
        for (radek in radky.drop(1)) {
            val casti = radek.split(" < ").drop(1)
            assertTrue(casti.size <= 20, "$radek")
            assertTrue(casti.all { it.startsWith("kfun:") && it.length <= 160 }, radek)
            assertFalse('/' in radek)
        }
    }

    @Test
    fun dalsiStartPrepisePadDoLoguPraveJednou() {
        zaznam.zapis(popisPaduIos(vyhozena(citliva), 0, "1"))
        prevezmiPadIos(zaznam, logger)
        assertEquals(3, zapsano.size)
        assertTrue(zapsano.all { it.startsWith("Error $TAG_PAD předchozí běh skončil pádem: ") })
        assertNull(obsah())
        prevezmiPadIos(zaznam, logger)
        assertEquals(3, zapsano.size)
    }

    @Test
    fun poskozenyZaznamSeVLoguOmezi() {
        zaznam.zapis((1..50).joinToString("\n") { "x".repeat(10_000) })
        prevezmiPadIos(zaznam, logger)
        assertEquals(4, zapsano.size)
        assertTrue(zapsano.all { it.length < 5_000 })
        assertNull(obsah())
    }

    @Test
    fun druhyPadNeprepisePrvniZaznam() {
        val zachyt = ZachytPaduIos(zaznam, "1") { 0 }
        zachyt.zapis(IllegalStateException("první"))
        zachyt.zapis(ArithmeticException("druhý"))
        val text = assertNotNull(obsah())
        assertContains(text, "IllegalStateException")
        assertFalse("ArithmeticException" in text)
    }

    @Test
    fun selhaniZapisuNebudeVyjimkou() {
        ZachytPaduIos(ZaznamPadu("$adresar/neexistuje"), "1").zapis(citliva)
        assertNull(obsah())
    }

    @Test
    fun selhaniCasuNebudeVyjimkou() {
        ZachytPaduIos(zaznam, "1") { error("hodiny") }.zapis(citliva)
        assertNull(obsah())
    }

    /** Pořadí háčku: zápis → předchozí háček → ukončení; ukončení proběhne i po výjimce z předchozího háčku. */
    @Test
    fun poPaduSeProcesUkonciVzdyAzPoZapisu() {
        val kroky = mutableListOf<String>()
        val vysledek = runCatching {
            poPadu(
                e = citliva,
                zachyt = ZachytPaduIos(zaznam, "1") { 0 },
                predchozi = {
                    kroky += "předchozí, zapsáno=${obsah() != null}"
                    error("předchozí háček")
                },
                ukonci = {
                    assertSame(citliva, it)
                    kroky += "konec"
                },
            )
        }
        assertEquals(listOf("předchozí, zapsáno=true", "konec"), kroky)
        assertTrue(vysledek.isFailure)
    }

    @Test
    fun anonymniVyjimkaMaNeprazdnyDruh() {
        val text = popisPaduIos(object : RuntimeException("tajne") {}, 0, "1")
        assertContains(text, Regex("vyjimka=[A-Za-z]"))
    }

    @Test
    fun konstruktoryVyjimekNezabirajiRamce() {
        val radek = popisPaduIos(vyhozena(IllegalStateException("x")), 0, "1").lines()[1]
        assertContains(radek, "vyjimka=kotlin.IllegalStateException < kfun:cz.ok3nko.pokladna.log.ZachytPaduIosTest")
    }

    @Test
    fun ramecJeJenSymbolKotlinu() {
        val radek = "3   Pokladna.debug.dylib  0x0000000104a1 kfun:cz.ok3nko.X#f(kotlin.String){} + 52 " +
            "(/Users/jmeno/git/X.kt:12:5)"
        assertEquals("kfun:cz.ok3nko.X#f(kotlin.String){}", ramecIos(radek))
    }

    @Test
    fun cestaPrilepenaBezMezerySeNedostaneDovnitr() {
        assertEquals(
            "kfun:cz.ok3nko.X#f(){}",
            ramecIos("1 Pokladna 0x1 kfun:cz.ok3nko.X#f(){}/Users/jmeno/git/X.kt:12:5"),
        )
        assertEquals("kfun:cz.ok3nko.X#f(){}(", ramecIos("kfun:cz.ok3nko.X#f(){}(/Users/jmeno/X.kt)"))
    }

    @Test
    fun radekBezSymboluKotlinuSeVynecha() {
        assertNull(ramecIos("4   UIKitCore  0x00000001 -[UIApplication _run] + 896"))
        assertNull(ramecIos("5   Pokladna   0x00000001 Pokladna + 123 (/Users/jmeno/git/X.swift:1)"))
        assertNull(ramecIos(""))
    }

    @Test
    fun dlouhySymbolSeZkrati() {
        assertEquals(160, assertNotNull(ramecIos("0 x 0x1 kfun:" + "a".repeat(500))).length)
    }
}
