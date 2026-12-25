@file:OptIn(
    ExperimentalNativeApi::class,
    ExperimentalForeignApi::class,
    ExperimentalUuidApi::class,
    ExperimentalAtomicApi::class,
    ObsoleteWorkersApi::class,
)

package cz.ok3nko.pokladna.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.log.ZaznamPadu
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import platform.posix.chmod
import platform.posix.usleep
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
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
import kotlin.time.Clock
import kotlin.time.Instant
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

    @Test
    fun soubeznyPadZViceVlakenZapisePraveJednou() {
        val volani = AtomicInt(0)
        val start = AtomicBoolean(false)
        // pomalé hodiny drží první zápis rozdělaný, dokud nedorazí ostatní vlákna
        val zachyt = ZachytPaduIos(zaznam, "1") {
            volani.fetchAndIncrement()
            usleep(PRODLEVA_US)
            0L
        }
        val vlakna = List(VLAKEN) { Worker.start() }
        try {
            val ulohy = vlakna.map { vlakno ->
                vlakno.execute(TransferMode.SAFE, { zachyt to start }) { (z, s) ->
                    while (!s.load()) usleep(100u)
                    z.zapis(IllegalStateException())
                }
            }
            start.store(true)
            ulohy.forEach { it.result }
        } finally {
            vlakna.forEach { it.requestTermination().result }
        }

        assertEquals(1, volani.load(), "záznam skládá a zapisuje jen první vlákno")
        val radky = assertNotNull(obsah()).lines()
        assertEquals(2, radky.size, "$radky")
        assertContains(radky[1], "vyjimka=kotlin.IllegalStateException")
    }

    @Test
    fun casZaznamuJeSkutecnyCasPaduVUtc() {
        val zachyt = ZachytPaduIos(zaznam, "1")
        // čas pádu, ne vytvoření záchytu
        usleep(PRODLEVA_US)
        val pred = Clock.System.now().toEpochMilliseconds()
        zachyt.zapis(IllegalStateException())
        val po = Clock.System.now().toEpochMilliseconds()

        val cas = assertNotNull(obsah()).lineSequence().first().substringAfter("cas=").substringBefore(' ')
        assertTrue(cas.endsWith("Z"), cas)
        // NSDate má jemnost mikrosekund, po zaokrouhlení na ms stačí rezerva 1 ms
        assertTrue(Instant.parse(cas).toEpochMilliseconds() in pred - 1..po + 1, "$cas mimo $pred..$po")
    }

    @Test
    fun lokalniAAnonymniTridaVyjimkyZaznamNezrusi() {
        class Lokalni(cause: Throwable) : RuntimeException("tajne", cause)
        val anonymni = object : RuntimeException("tajne") {}

        ZachytPaduIos(zaznam, "1") { 0 }.zapis(vyhozena(Lokalni(vyhozena(anonymni))))

        val radky = assertNotNull(obsah(), "bez qualifiedName se nesmí ztratit celý záznam").lines()
        assertEquals(3, radky.size, "$radky")
        assertTrue(radky[1].startsWith("vyjimka="), radky[1])
        assertTrue(radky[2].startsWith("pricina="), radky[2])
        assertTrue(radky.drop(1).all { " < kfun:" in it && "tajne" !in it && '/' !in it }, "$radky")
    }

    @Test
    fun chybaTypuErrorPriZapisuSeNesiri() {
        ZachytPaduIos(zaznam, "1") { throw AssertionError("není Exception") }.zapis(citliva)
        assertNull(obsah())
    }

    @Test
    fun necitelnyZaznamStartNeshodiANevypiseCestu() {
        zaznam.zapis("pad")
        assertEquals(0, chmod(soubor, 0u))
        try {
            prevezmiPadIos(zaznam, logger)
        } finally {
            chmod(soubor, PRAVA_600)
        }
        val radek = zapsano.single()
        assertTrue(radek.startsWith("Warn $TAG_PAD záznam pádu nejde převzít: "), radek)
        // text výjimky souborového systému nese cestu (v ní UUID kontejneru, na Macu jméno uživatele)
        assertFalse('/' in radek, radek)
    }

    @Test
    fun adresarMistoZaznamuNicNeshodi() {
        NSFileManager.defaultManager.createDirectoryAtPath(soubor, true, null, null)
        prevezmiPadIos(zaznam, logger)
        ZachytPaduIos(zaznam, "1").zapis(citliva)
        assertTrue(zapsano.isEmpty(), "$zapsano")
        assertTrue(NSFileManager.defaultManager.fileExistsAtPath(soubor))
    }

    @Test
    fun prazdnyIBinarniZaznamSePrevezmeASmaze() {
        for (bajty in listOf(byteArrayOf(), byteArrayOf(-1, -2, 0, -61))) {
            SystemFileSystem.sink(Path(soubor)).buffered().use { it.write(bajty) }
            prevezmiPadIos(zaznam, logger)
            assertFalse(NSFileManager.defaultManager.fileExistsAtPath(soubor), "${bajty.size} B")
        }
        assertTrue(zapsano.all { it.startsWith("Error $TAG_PAD ") }, "$zapsano")
    }

    @Test
    fun zapnutiPrevezmeMinulyPadANastaviHacek() {
        zaznam.zapis("cas=1970-01-01T00:00:00Z verze=1")
        val puvodni = getUnhandledExceptionHook()
        val nastaveny = try {
            zapniZachytPaduIos(adresar, logger, "1")
            getUnhandledExceptionHook()
        } finally {
            setUnhandledExceptionHook(puvodni)
        }
        assertNotNull(nastaveny)
        assertTrue(nastaveny !== puvodni)
        assertEquals("Error $TAG_PAD předchozí běh skončil pádem: cas=1970-01-01T00:00:00Z verze=1", zapsano.single())
        assertNull(obsah())
    }

    private companion object {
        const val VLAKEN = 8
        const val PRODLEVA_US = 50_000u
        const val PRAVA_600: UShort = 384u
    }
}
