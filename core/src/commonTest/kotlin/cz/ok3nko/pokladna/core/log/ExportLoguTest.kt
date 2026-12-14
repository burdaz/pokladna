package cz.ok3nko.pokladna.core.log

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class ExportLoguTest {
    private val ted = Instant.fromEpochMilliseconds(CAS_MS)
    private val hlavicka = HlavickaExportu(
        verzeAplikace = "0.1.0 (100)",
        os = "Android 14 (API 34)",
        model = "Google Pixel 7",
        typBuildu = "debug",
        pasmo = "Europe/Prague",
    )

    private fun nastaveni(adr: Path) = NastaveniLogu(adr.toString(), ladiciBuild = false, pocetSouboru = 3)

    @Test
    fun poradiHlavickaARedakce() = vAdresari { adr ->
        val logy = Path(adr, "logs").also { SystemFileSystem.createDirectories(it) }
        zapis(Path(logy, "pokladna-2.log"), "nejstarší\nstarý záznam pro jan@example.cz\n")
        zapis(Path(logy, "pokladna-1.log"), "prostřední\nodpověď <soap:Envelope eic=\"CZ00000019\">\nřádek za XML\n")
        zapis(Path(logy, "pokladna.log"), "nejnovější\n")
        val cil = ExportLogu.zapis(
            cilovyAdresar = Path(adr, "export-logu"),
            hlavicka = hlavicka,
            prostredi = "playground",
            zahozeno = 3,
            soubory = ExportLogu.souboryLogu(nastaveni(logy)),
            ted = ted,
        )
        assertEquals("pokladna-log-20261212T091530123Z.txt", cil.name)
        // rozpracovaný .tmp po přejmenování nezůstal
        assertEquals(setOf(cil.name), nazvy(Path(adr, "export-logu")))
        val radky = cti(cil).lines()
        assertEquals("Stánková pokladna – export logu", radky[0])
        listOf(
            "vytvořeno: 2026-12-12T09:15:30.123Z",
            "verze aplikace: 0.1.0 (100)",
            "OS: Android 14 (API 34)",
            "zařízení: Google Pixel 7",
            "typ buildu: debug",
            "prostředí: playground",
            "časové pásmo zařízení: Europe/Prague (časy v logu jsou v UTC)",
            "zahozené zprávy (plná fronta): 3",
            "problémy logování: žádné",
        ).forEach { assertTrue(it in radky, "chybí řádek hlavičky: $it") }
        assertTrue(radky.any { it.startsWith("upozornění:") && "chybět" in it })

        val telo = radky.dropWhile { !it.startsWith("=====") }
        assertEquals(
            listOf(
                "===== pokladna-2.log =====", "nejstarší", "starý záznam pro <email>", "",
                "===== pokladna-1.log =====", "prostřední", "odpověď <xml odstraněno>", "řádek za XML", "",
                "===== pokladna.log =====", "nejnovější", "",
            ),
            telo,
        )
    }

    @Test
    fun chybejiciSouborSePreskoci() = vAdresari { adr ->
        val logy = Path(adr, "logs").also { SystemFileSystem.createDirectories(it) }
        zapis(Path(logy, "pokladna.log"), "jediný\n")
        val cil = ExportLogu.zapis(
            Path(adr, "export-logu"),
            hlavicka,
            null,
            0,
            ExportLogu.souboryLogu(nastaveni(logy)),
            ted,
        )
        val obsah = cti(cil)
        assertTrue("prostředí: nezaznamenáno" in obsah)
        assertTrue("===== pokladna-2.log =====\n(soubor neexistuje)\n" in obsah)
        assertTrue("===== pokladna.log =====\njediný\n" in obsah)
    }

    @Test
    fun hlavickaTakeRedigovana() = vAdresari { adr ->
        val h = hlavicka.copy(model = "Telefon jan@example.cz\nPodvržený řádek")
        val cil = ExportLogu.zapis(Path(adr, "export-logu"), h, null, 0, emptyList(), ted)
        assertTrue("zařízení: Telefon <email>\\nPodvržený řádek" in cti(cil).lines())
    }

    @Test
    fun cilMusiKoncitExportLogu() = vAdresari { adr ->
        assertFailsWith<IllegalArgumentException> { ExportLogu.zapis(adr, hlavicka, null, 0, emptyList(), ted) }
        assertFailsWith<IllegalArgumentException> { ExportLogu.uklid(adr, ted) }
    }

    @Test
    fun uklidStarychExportu() = vAdresari { adr ->
        val exp = Path(adr, "export-logu").also { SystemFileSystem.createDirectories(it) }
        val h = 3600L
        fun soubor(staroS: Long) =
            Path(exp, ExportLogu.nazevSouboru(Instant.fromEpochSeconds(ted.epochSeconds - staroS)))
        val s48 = soubor(48 * h).also { zapis(it, "a") }
        val s25 = soubor(25 * h).also { zapis(it, "b") }
        val s23 = soubor(23 * h).also { zapis(it, "c") }
        val s1 = soubor(1 * h).also { zapis(it, "d") }
        val cizi = Path(exp, "jiny.txt").also { zapis(it, "e") }
        val podadresar = Path(exp, "pokladna-log-20200101T000000Z.txt").also { SystemFileSystem.createDirectories(it) }
        val vnoreny = Path(podadresar, "pokladna-log-20200101T000000Z.txt").also { zapis(it, "f") }

        ExportLogu.uklid(exp, ted)

        assertFalse(SystemFileSystem.exists(s48))
        assertFalse(SystemFileSystem.exists(s25))
        listOf(s23, s1, cizi, podadresar, vnoreny).forEach { assertTrue(SystemFileSystem.exists(it), it.toString()) }
    }

    @Test
    fun uklidSmazeJenStareRozpracovane() = vAdresari { adr ->
        val exp = Path(adr, "export-logu").also { SystemFileSystem.createDirectories(it) }
        fun tmp(staroS: Long) = Path(
            exp,
            ExportLogu.nazevSouboru(Instant.fromEpochSeconds(ted.epochSeconds - staroS)).removeSuffix(".txt") + ".tmp",
        )
        val stary = tmp(25 * 3600).also { zapis(it, "a") }
        val cerstvy = tmp(10).also { zapis(it, "b") }
        ExportLogu.uklid(exp, ted)
        assertFalse(SystemFileSystem.exists(stary))
        assertTrue(SystemFileSystem.exists(cerstvy))
    }

    @Test
    fun nazevSPoradimSeParsujeIUklidi() = vAdresari { adr ->
        val exp = Path(adr, "export-logu").also { SystemFileSystem.createDirectories(it) }
        val stary = Instant.fromEpochSeconds(ted.epochSeconds - 30 * 3600)
        val prvni = ExportLogu.zapis(exp, hlavicka, null, 0, emptyList(), stary)
        val druhy = ExportLogu.zapis(exp, hlavicka, null, 0, emptyList(), stary)
        assertEquals(prvni.name.removeSuffix(".txt") + "-2.txt", druhy.name)
        assertEquals(stary.epochSeconds, ExportLogu.casZNazvu(druhy.name))
        ExportLogu.zapis(exp, hlavicka, null, 0, emptyList(), ted)
        ExportLogu.uklid(exp, ted)
        assertFalse(SystemFileSystem.exists(prvni))
        assertFalse(SystemFileSystem.exists(druhy))
    }

    @Test
    fun soubezneExportyMajiRuznaJmenaAJsouCele() = runTest {
        vAdresariS { adr ->
            val hodiny = TestHodiny()
            val logy = Path(adr, "logs")
            val l = Logovani.vytvor(NastaveniLogu(logy.toString(), ladiciBuild = false), { error("release") }, hodiny)
            try {
                SystemFileSystem.createDirectories(logy)
                zapis(Path(logy, "pokladna.log"), (1..2000).joinToString("") { "řádek $it\n" })
                val exp = Path(adr, "export-logu").toString()
                val cesty = coroutineScope {
                    (0 until 5).map {
                        // stejný čas: název se odliší pořadím (-2, -3 …)
                        async(Dispatchers.Default) { l.pripravExport(hlavicka, exp) }
                    }.awaitAll()
                }
                assertEquals(5, cesty.toSet().size)
                cesty.forEach { assertTrue(cti(Path(it)).contains("řádek 2000\n"), it) }
                assertTrue(nazvy(Path(exp)).none { it.endsWith(".tmp") })
            } finally {
                l.zavri()
            }
        }
    }

    @Test
    fun uklidPonechaPosledniExportIStary() = vAdresari { adr ->
        val exp = Path(adr, "export-logu").also { SystemFileSystem.createDirectories(it) }
        val stary = Path(exp, ExportLogu.nazevSouboru(Instant.fromEpochSeconds(ted.epochSeconds - 72 * 3600)))
        val starsi = Path(exp, ExportLogu.nazevSouboru(Instant.fromEpochSeconds(ted.epochSeconds - 96 * 3600)))
        zapis(stary, "a")
        zapis(starsi, "b")
        ExportLogu.uklid(exp, ted)
        assertTrue(SystemFileSystem.exists(stary))
        assertFalse(SystemFileSystem.exists(starsi))
        // neexistující adresář nevadí
        ExportLogu.uklid(Path(adr, "jinde", "export-logu"), ted)
    }

    @Test
    fun pripravExportPresLogovani() = runTest {
        vAdresariS { adr ->
            val hodiny = TestHodiny()
            val nastaveniRelease = NastaveniLogu(Path(adr, "logs").toString(), ladiciBuild = false)
            val l = Logovani.vytvor(nastaveniRelease, { error("release") }, hodiny)
            try {
                l.logger.i(tag = Tagy.PRODEJ) { "prodej OK porad_cis=2610000123" }
                cekej { ctiNeboPrazdne(Path(adr, "logs", "pokladna.log")).contains("prodej OK") }
                // starý export (> 24 h) se při dalším exportu smaže
                val exp = Path(adr, "export-logu")
                SystemFileSystem.createDirectories(exp)
                val stary =
                    Path(exp, ExportLogu.nazevSouboru(Instant.fromEpochSeconds(hodiny.now().epochSeconds - 30 * 3600)))
                val starsi =
                    Path(exp, ExportLogu.nazevSouboru(Instant.fromEpochSeconds(hodiny.now().epochSeconds - 40 * 3600)))
                zapis(stary, "x")
                zapis(starsi, "y")

                val cesta = l.pripravExport(hlavicka, exp.toString())

                assertEquals(Path(exp, "pokladna-log-20261212T091530123Z.txt").toString(), cesta)
                assertTrue("2026-12-12T09:15:30.123Z Info: (Prodej) prodej OK porad_cis=2610000123" in cti(Path(cesta)))
                // úklid proběhl před zápisem: nejnovější starý export zůstal, starší zmizel
                assertTrue(SystemFileSystem.exists(stary))
                assertFalse(SystemFileSystem.exists(starsi))
            } finally {
                l.zavri()
            }
        }
    }
}
