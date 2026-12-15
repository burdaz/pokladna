package cz.ok3nko.pokladna.uctenka

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Instrumentovaný test PDF účtenky na zařízení / emulátoru (docs/34 kap. 10): `%PDF-`, 1 stránka široká 227 b,
 * název podle vzoru, limit výšky, úklid po 24 h. Spouští se RUČNĚ lokálně (`:shared:connectedAndroidDeviceTest`),
 * v CI se jen kompiluje (`:shared:compileAndroidDeviceTest`).
 *
 * Nezkoušeno zde: že `FileKitFileProvider` sdílí jen `cacheDir/uctenky` (cesty jsou v `androidApp`, ne v testovací
 * aplikaci knihovny) – ruční kontrola na zařízení při sdílení PDF z aplikace (Gmail).
 */
class PdfUctenkyAndroidTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val adresar = File(context.cacheDir, "uctenky-test-" + UUID.randomUUID())
    private val pdf = PdfUctenkyAndroid(adresar)

    private val texty = TextyUctenky(
        testovaciProstredi = "x",
        kopie = "x",
        ico = "x",
        neplatceDph = "x",
        stornoDokladu = "x",
        stornoVraceni = "x",
        doklad = "x",
        celkem = "x",
        zaplacenoHotove = "x",
        zaplacenoQr = "x",
        vracenoHotove = "x",
        vracenoQr = "x",
        platbaQrVs = "x",
        eetPok = "x",
        eetCeka = "x",
        ej = "x",
        pokladna = "x",
        eic = "x",
        vraceniKDokladu = "x",
        vraceni = "x",
        zbozi = "x",
        mena = "x",
        pdfNazev = "Účtenka",
        pdfNazevTest = "Účtenka TEST",
    )

    private fun uctenka(radku: Int = 5) = Uctenka(List(radku) { Radek.Text("Řádek účtenky číslo $it") })

    @AfterTest
    fun uklid() {
        adresar.deleteRecursively()
    }

    private fun vytvor(poradi: Int = 1, prostredi: EetEnvironment = EetEnvironment.PRODUKCE) = runBlocking {
        pdf.vytvor(uctenka(), "2710000123", prostredi, poradi, texty)
    }

    @Test
    fun vznikneJednostrankovePdfSirky227() {
        val ok = assertIs<VysledekPdf.Ok>(vytvor())
        val soubor = File(ok.cesta)
        assertEquals("%PDF-", soubor.readBytes().copyOf(5).decodeToString())
        ParcelFileDescriptor.open(soubor, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                assertEquals(1, renderer.pageCount)
                renderer.openPage(0).use { assertEquals(227, it.width) }
            }
        }
    }

    @Test
    fun nazevOdpovidaVzoruAZapisJeAtomicky() {
        val ok = assertIs<VysledekPdf.Ok>(vytvor(poradi = 3, prostredi = EetEnvironment.PLAYGROUND))
        assertEquals("uctenka-test-2710000123-kopie-3.pdf", File(ok.cesta).name)
        assertTrue(NazvyPdf.jeNazevUctenky(File(ok.cesta).name))
        assertEquals(listOf(File(ok.cesta).name), adresar.list()!!.toList(), "žádný .tmp nezůstal")
    }

    @Test
    fun neplatnyVstupNevytvoriSoubor() {
        assertEquals(VysledekPdf.Chyba("NeplatnyNazev"), vytvor(poradi = 0))
        assertFalse(adresar.exists())
    }

    @Test
    fun prilisDlouhaUctenkaSeNezapise() {
        val obri = Uctenka(List(3_000) { Radek.Text("Řádek $it") })
        val v = runBlocking { pdf.vytvor(obri, "2710000123", EetEnvironment.PRODUKCE, 1, texty) }
        assertEquals(VysledekPdf.PrilisDlouha, v)
        assertFalse(File(adresar, "uctenka-2710000123.pdf").exists())
    }

    @Test
    fun uklidSmazeJenStareUctenky() {
        vytvor()
        val stary = File(adresar, "uctenka-2710000001.pdf").apply { writeText("x") }
        val rozepsany = File(adresar, "uctenka-2710000002.pdf.tmp").apply { writeText("x") }
        val cizi = File(adresar, "jiny-soubor.txt").apply { writeText("x") }
        val mladsi = File(adresar, "uctenka-2710000003.pdf").apply { writeText("x") }
        val predDvemaDny = System.currentTimeMillis() - 48L * 3600 * 1000
        listOf(stary, rozepsany, cizi).forEach { assertTrue(it.setLastModified(predDvemaDny)) }
        val dalsi = assertIs<VysledekPdf.Ok>(vytvor(poradi = 2))
        assertFalse(stary.exists(), "starý PDF se smaže")
        assertFalse(rozepsany.exists(), "starý rozepsaný soubor se smaže")
        assertTrue(cizi.exists(), "cizí soubor se nemaže")
        assertTrue(mladsi.exists(), "čerstvý PDF zůstane")
        assertTrue(File(dalsi.cesta).exists())
    }
}
