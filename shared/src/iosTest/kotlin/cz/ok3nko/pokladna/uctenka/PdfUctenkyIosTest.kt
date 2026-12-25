@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.useContents
import kotlinx.coroutines.test.runTest
import platform.CoreFoundation.CFRelease
import platform.CoreGraphics.CGPDFDocumentCreateWithURL
import platform.CoreGraphics.CGPDFDocumentGetNumberOfPages
import platform.CoreGraphics.CGPDFDocumentGetPage
import platform.CoreGraphics.CGPDFDocumentRelease
import platform.CoreGraphics.CGPDFPageGetBoxRect
import platform.CoreGraphics.kCGPDFMediaBox
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingAtomic
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.writeToFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** PDF účtenky na iOS simulátoru (docs/34 kap. 10): `%PDF-`, 1 stránka 227 b, ochrana souboru, název, úklid. */
class PdfUctenkyIosTest {
    private val adresar = NSTemporaryDirectory().trimEnd('/') + "/uctenky-test-" + NSUUID().UUIDString
    private val fm = NSFileManager.defaultManager
    private val pdf = PdfUctenkyIos(adresar)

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
        fm.removeItemAtPath(adresar, error = null)
    }

    private suspend fun vytvor(
        poradi: Int? = 1,
        prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
        jeKopie: Boolean = (poradi ?: 1) > 1,
    ) = pdf.vytvor(uctenka(), "2710000123", prostredi, jeKopie, poradi, texty)

    @Test
    fun vznikneJednostrankovePdfSirky227() = runTest {
        val ok = assertIs<VysledekPdf.Ok>(vytvor())
        val data = checkNotNull(NSData.dataWithContentsOfFile(ok.cesta))
        assertTrue(data.length > 100u)
        val url = CFBridgingRetain(NSURL.fileURLWithPath(ok.cesta))
        val dokument = checkNotNull(CGPDFDocumentCreateWithURL(url?.reinterpret()))
        CFRelease(url)
        try {
            assertEquals(1uL, CGPDFDocumentGetNumberOfPages(dokument))
            val stranka = CGPDFDocumentGetPage(dokument, 1u)
            val sirka = CGPDFPageGetBoxRect(stranka, kCGPDFMediaBox).useContents { size.width }
            assertEquals(227.0, sirka, 0.5)
        } finally {
            CGPDFDocumentRelease(dokument)
        }
        val bajty = checkNotNull(data.bytes).reinterpret<ByteVar>()
        assertEquals("%PDF-", CharArray(5) { bajty[it].toInt().toChar() }.concatToString())
    }

    @Test
    fun souborMaOchranuCompleteANazevOdpovidaVzoru() = runTest {
        val ok = assertIs<VysledekPdf.Ok>(vytvor())
        val nazev = ok.cesta.substringAfterLast('/')
        assertEquals("uctenka-2710000123.pdf", nazev)
        assertTrue(NazvyPdf.jeNazevUctenky(nazev))
        val atributy = checkNotNull(fm.attributesOfItemAtPath(ok.cesta, error = null))
        val adr = checkNotNull(fm.attributesOfItemAtPath(adresar, error = null))
        println("PdfUctenkyIosTest: ochrana souboru = ${atributy[NSFileProtectionKey]}")
        // simulátor ochranu dat souborů nepodporuje (atribut chybí); na zařízení musí být Complete
        val simulator = NSProcessInfo.processInfo.environment["SIMULATOR_DEVICE_NAME"] != null
        for (a in listOf(atributy, adr)) {
            val ochrana = a[NSFileProtectionKey]
            if (simulator && ochrana == null) continue
            assertEquals(NSFileProtectionComplete, ochrana)
        }
    }

    @Test
    fun pdfSLogemObsahujeObrazek() = runTest {
        // 16 × 16, vlevo černý sloupec 8 bodů, vpravo bílý; bez loga PDF obrázek neobsahuje
        val logo = checkNotNull(LogoUctenky.z(16, 16, ByteArray(32) { if (it % 2 == 0) 0xFF.toByte() else 0 }))
        val sLogem = pdf.vytvor(
            Uctenka(listOf(Radek.Obrazek(logo), Radek.Text("Řádek"))),
            "2710000123",
            EetEnvironment.PRODUKCE,
            false,
            1,
            texty,
        )
        val ok = assertIs<VysledekPdf.Ok>(sLogem)
        assertTrue(obsahuje(checkNotNull(NSData.dataWithContentsOfFile(ok.cesta)), "/Image"), "PDF má obrázek")
        val bez = assertIs<VysledekPdf.Ok>(vytvor(poradi = 2))
        assertFalse(obsahuje(checkNotNull(NSData.dataWithContentsOfFile(bez.cesta)), "/Image"), "bez loga bez obrázku")
    }

    private fun obsahuje(data: NSData, hledany: String): Boolean {
        val bajty = checkNotNull(data.bytes).reinterpret<ByteVar>()
        val h = hledany.encodeToByteArray()
        val n = data.length.toInt()
        for (i in 0..n - h.size) {
            if (h.indices.all { bajty[i + it] == h[it] }) return true
        }
        return false
    }

    @Test
    fun playgroundAKopieMajiPlatnyNazev() = runTest {
        val test = assertIs<VysledekPdf.Ok>(vytvor(poradi = 2, prostredi = EetEnvironment.PLAYGROUND))
        assertEquals("uctenka-test-2710000123-kopie-2.pdf", test.cesta.substringAfterLast('/'))
        val nouzove = assertIs<VysledekPdf.Ok>(vytvor(poradi = null, jeKopie = true))
        assertEquals("uctenka-2710000123-kopie.pdf", nouzove.cesta.substringAfterLast('/'))
        val displejPred = assertIs<VysledekPdf.Ok>(vytvor(poradi = 2, jeKopie = false))
        assertEquals("uctenka-2710000123.pdf", displejPred.cesta.substringAfterLast('/'))
    }

    @Test
    fun neplatneCisloAPoradiNevytvoriSoubor() = runTest {
        val vadne = pdf.vytvor(uctenka(), "../x", EetEnvironment.PRODUKCE, false, 1, texty)
        assertEquals(VysledekPdf.Chyba("NeplatnyNazev"), vadne)
        assertEquals(VysledekPdf.Chyba("NeplatnyNazev"), vytvor(poradi = 0))
        assertFalse(fm.fileExistsAtPath(adresar))
    }

    @Test
    fun prilisDlouhaUctenkaSeNezapise() = runTest {
        val obri = Uctenka(List(3_000) { Radek.Text("Řádek $it") })
        assertEquals(VysledekPdf.PrilisDlouha, pdf.vytvor(obri, "2710000123", EetEnvironment.PRODUKCE, false, 1, texty))
        assertFalse(fm.fileExistsAtPath(adresar + "/uctenka-2710000123.pdf"))
    }

    @Test
    fun uklidSmazeJenStareUctenky() = runTest {
        vytvor()
        val stary = "$adresar/uctenka-2710000001.pdf"
        val rozepsany = "$adresar/uctenka-2710000002.pdf.tmp"
        val cizi = "$adresar/jiny-soubor.txt"
        val mladsi = "$adresar/uctenka-2710000003.pdf"
        val data = NSData.dataWithContentsOfFile("$adresar/uctenka-2710000123.pdf")!!
        for (cesta in listOf(stary, rozepsany, cizi, mladsi)) {
            assertTrue(data.writeToFile(cesta, NSDataWritingAtomic, null))
        }
        val pred2Dny = NSDate.dateWithTimeIntervalSinceNow(-48.0 * 3600)
        val predDvemaDny = mapOf<Any?, Any?>(NSFileModificationDate to pred2Dny)
        for (cesta in listOf(stary, rozepsany, cizi)) fm.setAttributes(predDvemaDny, ofItemAtPath = cesta, error = null)
        val dalsi = assertIs<VysledekPdf.Ok>(vytvor(poradi = 2))
        assertFalse(fm.fileExistsAtPath(stary), "starý PDF se smaže")
        assertFalse(fm.fileExistsAtPath(rozepsany), "starý rozepsaný soubor se smaže")
        assertTrue(fm.fileExistsAtPath(cizi), "cizí soubor se nemaže")
        assertTrue(fm.fileExistsAtPath(mladsi), "čerstvý PDF zůstane")
        assertTrue(fm.fileExistsAtPath(dalsi.cesta))
    }
}
