@file:OptIn(ExperimentalKermitApi::class)

package cz.ok3nko.pokladna.core.log

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Celé logování nad skutečným souborem (kermit-io `RollingFileLogWriter` + neblokující fronta +
 * redakce). Zápis je asynchronní, proto se čeká na značku s časovým limitem.
 */
class RotaceLogTest {
    private fun logovani(
        adresar: Path,
        ladici: Boolean = false,
        hodiny: TestHodiny = TestHodiny(),
        platformni: TestLogWriter? = null,
    ) = Logovani.vytvor(
        NastaveniLogu(adresar.toString(), ladiciBuild = ladici, velikostSouboru = 1024, pocetSouboru = 3),
        { checkNotNull(platformni) { "platformní writer se nesmí vytvořit" } },
        hodiny,
    )

    @Test
    fun rotaceAPojmenovaniSouboru() = runTest {
        vAdresariS { adr ->
            val l = logovani(adr)
            try {
                repeat(60) { l.logger.i(tag = Tagy.FRONTA) { "zpráva %03d ".format(it) + "x".repeat(70) } }
                l.logger.i { "konec" }
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("konec") }
                // pevné pojmenování kermit-io 2.2.1 (ochrana při upgradu): name.log, name-1.log, name-2.log
                assertEquals(setOf("pokladna.log", "pokladna-1.log", "pokladna-2.log"), nazvy(adr))
                assertEquals(
                    listOf("pokladna-2.log", "pokladna-1.log", "pokladna.log").map { Path(adr, it).toString() },
                    l.soubory(),
                )
                // soubor přeteče nejvýš o jeden řádek
                l.soubory().forEach { assertTrue(SystemFileSystem.metadataOrNull(Path(it))!!.size <= 1024 + 200, it) }
                // pořadí řádků napříč soubory je chronologické
                val vse = l.soubory().joinToString("") { cti(Path(it)) }.lines().filter { it.isNotEmpty() }
                val cisla = vse.mapNotNull { Regex("zpráva (\\d{3})").find(it)?.groupValues?.get(1)?.toInt() }
                assertEquals(cisla.sorted(), cisla)
                assertEquals(59, cisla.last())
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun startNadExistujicimSouboremTesnePodLimitem() = runTest {
        vAdresariS { adr ->
            val stary = "stary radek\n".repeat(83) // 996 B, těsně pod limitem 1024 B
            zapis(Path(adr, "pokladna.log"), stary)
            val l = logovani(adr)
            try {
                l.logger.i { "první " + "a".repeat(100) }
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("první") }
                l.logger.i { "druhá" }
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("druhá") }
                // první zpráva se připsala ke starému obsahu, druhá už po rotaci do nového souboru
                val jedna = cti(Path(adr, "pokladna-1.log"))
                assertTrue(jedna.startsWith(stary))
                assertTrue("první" in jedna)
                val nula = cti(Path(adr, "pokladna.log"))
                assertFalse("stary" in nula)
                assertFalse("první" in nula)
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun tvarRadkuVSouboru() = runTest {
        vAdresariS { adr ->
            val l = logovani(adr)
            try {
                l.logger.withTag(Tagy.FRONTA).i { "pokus OK trzba=42 porad_cis=2610000123 http=200 312 ms" }
                l.logger.e(IllegalStateException("adresát jan@example.cz"), tag = Tagy.EET) { "selhání" }
                l.logger.i { "konec" }
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("konec") }
                // stacktrace je delší než limit 1 kB, "konec" už může být po rotaci v novém souboru
                val obsah = l.soubory().joinToString("") { cti(Path(it)) }
                val radky = obsah.lines()
                assertEquals(
                    "2026-12-12T09:15:30.123Z Info: (Fronta) pokus OK trzba=42 porad_cis=2610000123 http=200 312 ms",
                    radky[0],
                )
                assertEquals("2026-12-12T09:15:30.123Z Error: (Eet) selhání", radky[1])
                assertTrue(
                    radky[2].startsWith("\t| ") && radky[2].endsWith("IllegalStateException: adresát <email>"),
                    radky[2],
                )
                assertFalse(obsah.contains("jan@example.cz"))
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun releaseJenSouborOdInfo() = runTest {
        vAdresariS { adr ->
            val l = logovani(adr, ladici = false)
            try {
                assertEquals(Severity.Info, l.minUroven)
                assertEquals(1, l.writery.size)
                l.logger.v { "verbose" }
                l.logger.d { "debug" }
                l.logger.i { "info" }
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("info") }
                val obsah = cti(Path(adr, "pokladna.log"))
                assertFalse("verbose" in obsah)
                assertFalse("debug" in obsah)
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun debugOdVerboseSPlatformnimWriterem() = runTest {
        vAdresariS { adr ->
            val platformni = TestLogWriter(Severity.Verbose)
            val l = logovani(adr, ladici = true, platformni = platformni)
            try {
                assertEquals(Severity.Verbose, l.minUroven)
                assertEquals(2, l.writery.size)
                l.logger.v(tag = Tagy.UI) { "verbose jan@example.cz" }
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("verbose") }
                assertTrue("Verbose: (Ui) verbose <email>" in cti(Path(adr, "pokladna.log")))
                // i platformní writer dostane redigovaný text
                assertEquals("verbose <email>", platformni.logs.single().message)
                assertEquals(Tagy.UI, platformni.logs.single().tag)
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun nedostupnyAdresarNeblokuje() = runTest {
        vAdresariS { adr ->
            val l = logovani(adr)
            try {
                // adresář zmizí: kermit-io dostane IOException a zprávy zahazuje, volající neblokuje
                smazStrom(adr)
                val start = TimeSource.Monotonic.markNow()
                repeat(200) { l.logger.i { "zpráva $it" } }
                assertTrue(start.elapsedNow() < 2.seconds, "200× log() trvalo ${start.elapsedNow()}")
                assertFalse(SystemFileSystem.exists(Path(adr, "pokladna.log")))
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun adresarNejdeVytvoritAplikaceBeziDal() = vAdresari { adr ->
        // místo adresáře logů je soubor → createDirectories selže
        val misto = Path(adr, "logs").also { zapis(it, "soubor") }
        val platformni = TestLogWriter(Severity.Verbose)
        val debug = Logovani.vytvor(NastaveniLogu(misto.toString(), ladiciBuild = true), { platformni }, TestHodiny())
        assertEquals(1, debug.writery.size) // jen platformní
        assertEquals(1, debug.problemy.size)
        val zprava = platformni.logs.single().message
        assertTrue(zprava.startsWith("soubor logu nelze použít"), zprava)
        // jen název třídy výjimky, ne zpráva s cestou
        assertFalse(debug.problemy.single().contains(adr.toString()), debug.problemy.single())
        debug.logger.e { "jde to dál" }
        assertEquals(0, debug.zahozeneZpravy)
        assertEquals(emptyList(), debug.soubory())
        // export bez souborů vysvětlí proč
        val export = runBlocking {
            debug.pripravExport(HlavickaExportu("1", "OS", "m", "debug", "UTC"), Path(adr, "export-logu").toString())
        }
        val obsahExportu = cti(Path(export))
        val maProblem = obsahExportu.lines().any { it.startsWith("problémy logování: soubor logu nelze použít") }
        assertTrue(maProblem, obsahExportu)

        val nastaveniRelease = NastaveniLogu(misto.toString(), ladiciBuild = false)
        val release = Logovani.vytvor(nastaveniRelease, { error("release") }, TestHodiny())
        assertEquals(0, release.writery.size)
        release.logger.e { "nikam" }
        release.zavri()
        debug.zavri()
    }

    @Test
    fun instanceJeJednaNaProces() = runTest {
        vAdresariS { adr ->
            val drzak = InstanceLogovani()
            var vytvoreno = 0
            val n = NastaveniLogu(adr.toString(), ladiciBuild = false)
            val vytvor: (NastaveniLogu) -> Logovani = {
                vytvoreno++
                Logovani.vytvor(it, { error("release") }, TestHodiny())
            }
            val instance = coroutineScope {
                (0 until 8).map { async(Dispatchers.Default) { drzak.ziskej(n, vytvor) } }.awaitAll()
            }
            try {
                assertEquals(1, vytvoreno)
                assertEquals(1, instance.toSet().size)
                assertSame(instance[0], drzak.aktualni)
                assertSame(instance[0], drzak.ziskej(NastaveniLogu(adr.toString(), ladiciBuild = false), vytvor))
                assertFailsWith<IllegalStateException> { drzak.ziskej(n.copy(ladiciBuild = true), vytvor) }
                assertFailsWith<IllegalStateException> { drzak.ziskej(n.copy(adresar = "$adr/jinde"), vytvor) }
                assertEquals(1, vytvoreno)
            } finally {
                instance[0].zavri()
            }
        }
    }

    @Test
    fun prostrediSeZapise() = runTest {
        vAdresariS { adr ->
            val l = logovani(adr)
            try {
                assertEquals(null, l.prostredi)
                l.zaznamenejProstredi(cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND)
                assertEquals("playground", l.prostredi)
                cekej { ctiNeboPrazdne(Path(adr, "pokladna.log")).contains("Info: (Log) prostředí=playground") }
            } finally {
                l.zavri()
            }
        }
    }
}

private fun String.format(n: Int): String = replace("%03d", n.toString().padStart(3, '0'))
