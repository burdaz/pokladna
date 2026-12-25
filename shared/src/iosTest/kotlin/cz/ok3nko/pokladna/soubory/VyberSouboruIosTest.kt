@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import cz.ok3nko.pokladna.export.smazCil
import cz.ok3nko.pokladna.export.vytvorZastupce
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSMutableArray
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIPresentationController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** Delegát a spouštěč výběru souboru bez UIKit prezentace (pád po dvojím volání delegáta, docs/53 kap. 2.1). */
class VyberSouboruIosTest {
    private val adresa = NSURL.fileURLWithPath("/tmp/a.p12")
    private val druha = NSURL.fileURLWithPath("/tmp/b.p12")
    private val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOfNotNull(UTTypeItem))

    private fun delegat(vysledky: MutableList<List<NSURL>?>) = DelegatVyberu { vysledky += it }

    @Test
    fun dvojiVyberDoruciJedenVysledek() {
        val v = mutableListOf<List<NSURL>?>()
        val d = delegat(v)
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(druha))
        assertEquals(1, v.size)
        assertSame(adresa, v.single()?.single())
    }

    @Test
    fun vyberPoZruseniSeIgnoruje() {
        val v = mutableListOf<List<NSURL>?>()
        val d = delegat(v)
        d.documentPickerWasCancelled(picker)
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        assertEquals(listOf<List<NSURL>?>(null), v)
    }

    @Test
    fun zruseniVratiNull() {
        val v = mutableListOf<List<NSURL>?>()
        delegat(v).documentPickerWasCancelled(picker)
        assertEquals(listOf<List<NSURL>?>(null), v)
    }

    @Test
    fun prazdnySeznamVratiNull() {
        val v = mutableListOf<List<NSURL>?>()
        delegat(v).documentPicker(picker, didPickDocumentsAtURLs = emptyList<NSURL>())
        assertEquals(listOf<List<NSURL>?>(null), v)
    }

    @Test
    fun zavreniGestemJeZruseniAJednorazove() {
        val v = mutableListOf<List<NSURL>?>()
        val d = delegat(v)
        val prezentace = UIPresentationController(presentedViewController = picker, presentingViewController = null)
        d.presentationControllerDidDismiss(prezentace)
        d.documentPickerWasCancelled(picker)
        assertEquals(listOf<List<NSURL>?>(null), v)
    }

    @Test
    fun vyjimkaZDoruceniNevyleti() {
        var volani = 0
        val d = DelegatVyberu {
            volani++
            error("chyba v obsluze")
        }
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        assertEquals(1, volani)
    }

    @Test
    fun nacitajiciSePickerPlatiZaViditelny() {
        // UIKit zobrazuje picker asynchronně: než se načte, nikde visící není (naměřeno 4 s)
        val cas = TestTimeSource()
        val odkaz = OdkazNaPicker(cas, jeVidet = { false })
        assertFalse(odkaz.visi(), "nic se nespustilo")
        odkaz.nastav(picker)
        assertTrue(odkaz.visi())
        cas += OdkazNaPicker.NACITANI_NEJVYS - 1.seconds
        assertTrue(odkaz.visi(), "stále se načítá")
        cas += 1.seconds
        assertFalse(odkaz.visi(), "tichý neúspěch: příznak je zastaralý")
    }

    @Test
    fun poZobrazeniRozhodujeSkutecnyStavPickeru() {
        var vidi = true
        val odkaz = OdkazNaPicker(TestTimeSource(), jeVidet = { vidi })
        odkaz.nastav(picker)
        odkaz.zobrazen(pruchodObjc(picker))
        assertTrue(odkaz.visi())
        vidi = false
        assertFalse(odkaz.visi(), "zobrazený picker, který zmizel bez výsledku")
    }

    @Test
    fun pozdniZobrazeniStarehoPickeruSeIgnoruje() {
        val odkaz = OdkazNaPicker(TestTimeSource(), jeVidet = { false })
        odkaz.nastav(UIDocumentPickerViewController(forOpeningContentTypes = listOfNotNull(UTTypeItem)))
        odkaz.zobrazen(picker)
        assertTrue(odkaz.visi(), "nový se dál načítá")
        odkaz.uvolni()
        assertFalse(odkaz.visi())
    }

    /** Objekt z Objective-C dostane nový kotlinový obal: platí `==`, ne `===`. */
    private fun pruchodObjc(vc: UIViewController): UIViewController {
        val pole = NSMutableArray()
        pole.addObject(vc)
        return pole.objectAtIndex(0u) as UIViewController
    }

    /** Regrese 25. 12. 2026: picker se zobrazuje asynchronně a synchronní kontrola uvolnila delegáta. */
    @Test
    fun vyberSeDoruciIKdyzSePickerTeprveNacita() {
        val cas = TestTimeSource()
        val odkaz = OdkazNaPicker(cas, jeVidet = { false })
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it }, pickerVisi = odkaz::visi)
        var delegat: DelegatVyberu? = null
        val predstav = { d: DelegatVyberu ->
            delegat = d
            prezentuj(volny = { true }, zobraz = { /* completion zatím nepřišel */ }, picker, odkaz, d)
        }
        assertTrue(spoustec.spust(predstav))
        val prvni = assertNotNull(delegat)
        cas += 29.seconds
        assertFalse(spoustec.spust(predstav), "načítající se picker blokuje druhý")
        assertTrue(v.isEmpty(), "žádná falešná chyba")
        prvni.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        assertEquals(listOf(adresa), v.single().urls)
    }

    @Test
    fun nezobrazenyPickerPoLimituUzNeblokuje() {
        val cas = TestTimeSource()
        val odkaz = OdkazNaPicker(cas, jeVidet = { false })
        val spoustec = SpoustecVyberu(doruc = {}, pickerVisi = odkaz::visi)
        val predstav = { d: DelegatVyberu -> prezentuj({ true }, {}, picker, odkaz, d) }
        assertTrue(spoustec.spust(predstav))
        cas += OdkazNaPicker.NACITANI_NEJVYS
        assertTrue(spoustec.spust(predstav))
    }

    @Test
    fun obsazenyPresenterDoruciChybuANicNezobrazi() {
        val odkaz = OdkazNaPicker(TestTimeSource(), jeVidet = { false })
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it }, pickerVisi = odkaz::visi)
        var zobrazeno = 0
        assertFalse(spoustec.spust { prezentuj({ false }, { zobrazeno++ }, picker, odkaz, it) })
        assertEquals(0, zobrazeno)
        assertNotNull(v.single().chyba)
        assertFalse(odkaz.visi())
    }

    @Test
    fun opusteniBehemNacitaniZavrePickerAzPoZobrazeni() {
        val zavreno = mutableListOf<UIViewController>()
        val odkaz = OdkazNaPicker(TestTimeSource(), jeVidet = { true }) { p, hotovo ->
            zavreno += p
            hotovo()
        }
        var dokonceno: () -> Unit = {}
        val d = delegat(mutableListOf())
        assertTrue(prezentuj({ true }, { dokonceno = it }, picker, odkaz, d))
        odkaz.opust()
        assertTrue(zavreno.isEmpty(), "ještě není co zavřít")
        dokonceno()
        assertEquals(1, zavreno.size)
        assertFalse(odkaz.visi())
    }

    @Test
    fun opusteniZavreZobrazenyPickerAPoVysledkuUzNic() {
        val zavreno = mutableListOf<UIViewController>()
        val odkaz = OdkazNaPicker(TestTimeSource(), jeVidet = { true }) { p, _ -> zavreno += p }
        odkaz.nastav(picker)
        odkaz.zobrazen(picker)
        odkaz.opust()
        assertEquals(1, zavreno.size)
        val druhy = OdkazNaPicker(TestTimeSource(), jeVidet = { true }) { p, _ -> zavreno += p }
        druhy.nastav(picker)
        druhy.zobrazen(picker)
        druhy.uvolni()
        druhy.opust()
        assertEquals(1, zavreno.size, "po výsledku se nic nezavírá")
    }

    @Test
    fun tichyNeuspechPrezentaceUvolniPriznak() {
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it })
        assertFalse(spoustec.spust { false })
        assertEquals(1, v.size)
        assertTrue(spoustec.spust { true })
    }

    @Test
    fun zastaralyPickerJdePrepsatAStarySDelegatSeIgnoruje() {
        val v = mutableListOf<VysledekVyberu>()
        var visi = true
        val spoustec = SpoustecVyberu(doruc = { v += it }, pickerVisi = { visi })
        val stary = spoustec.otevri()
        assertFalse(spoustec.spust { true }, "picker visí, druhé spuštění se ignoruje")
        visi = false
        val novy = spoustec.otevri()
        visi = true
        stary.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        assertTrue(v.isEmpty(), "pozdní výsledek přepsaného delegáta se nedoručí")
        assertFalse(spoustec.spust { true }, "nový výběr stále běží")
        novy.documentPickerWasCancelled(picker)
        assertEquals(1, v.size)
    }

    @Test
    fun zastupceJePrazdnyKorenovySoubor() {
        val adresar = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true)
        val url = assertNotNull(vytvorZastupce("zaloha-test-vyber", "zip", adresar))
        val cesta = assertNotNull(url.path)
        try {
            assertEquals(NSTemporaryDirectory().trimEnd('/') + "/zaloha-test-vyber.zip", cesta)
            val atributy = NSFileManager.defaultManager.attributesOfItemAtPath(cesta, null)
            assertEquals(0L, (atributy?.get(NSFileSize) as? NSNumber)?.longLongValue)
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(cesta, null)
        }
    }

    @Test
    fun smazCilSmazeJenRegularniSoubor() {
        val tmp = NSTemporaryDirectory().trimEnd('/')
        val soubor = "$tmp/smaz-cil-test.bin"
        val adresar = "$tmp/smaz-cil-test-dir"
        val fm = NSFileManager.defaultManager
        fm.createFileAtPath(soubor, null, null)
        fm.createDirectoryAtPath(adresar, true, null, null)
        try {
            assertTrue(smazCil(NSURL.fileURLWithPath(soubor)))
            assertFalse(fm.fileExistsAtPath(soubor))
            assertFalse(smazCil(NSURL.fileURLWithPath(adresar, isDirectory = true)))
            assertTrue(fm.fileExistsAtPath(adresar))
        } finally {
            fm.removeItemAtPath(adresar, null)
            fm.removeItemAtPath(soubor, null)
        }
    }

    @Test
    fun druheSpusteniBehemOtevrenehoPickeruSeIgnoruje() {
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it })
        var prezentaci = 0
        val delegat = spoustec.otevri { prezentaci++ }
        assertFalse(spoustec.spust { prezentaci++ > -1 })
        assertEquals(1, prezentaci)
        delegat.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        assertEquals(1, v.size)
        // po výsledku jde výběr spustit znovu
        val druhy = spoustec.otevri { prezentaci++ }
        assertEquals(2, prezentaci)
        druhy.documentPickerWasCancelled(picker)
        assertEquals(2, v.size)
        assertNull(v[1].urls)
    }

    @Test
    fun selhaniPrezentaceDoruciChybuAUvolniStav() {
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it })
        assertFalse(spoustec.spust { false })
        assertNull(v.single().urls)
        assertNotNull(v.single().chyba)
        assertTrue(spoustec.spust { true }, "po selhání jde výběr spustit znovu")
    }

    @Test
    fun vyjimkaPriPrezentaciSeDoruciJakoChyba() {
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it })
        assertFalse(spoustec.spust { error("nelze") })
        assertEquals("nelze", v.single().chyba?.message)
    }

    @Test
    fun poVyberuBeziJenProSkutecnyVyber() {
        val uklizeno = mutableListOf<NSURL>()
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it }, poVyberu = { uklizeno += it })
        spoustec.otevri().documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa, druha))
        assertEquals(listOf(adresa, druha), uklizeno)
        spoustec.otevri().documentPickerWasCancelled(picker)
        assertEquals(2, uklizeno.size)
        assertEquals(2, v.size)
    }

    @Test
    fun poVyberuKteraHodiVyjimkuNezahodiVysledek() {
        val v = mutableListOf<VysledekVyberu>()
        val spoustec = SpoustecVyberu(doruc = { v += it }, poVyberu = { error("úklid") })
        spoustec.otevri().documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        assertEquals(1, v.size)
    }

    /** Spustí výběr s prezentací, která uspěje; vrátí delegáta, kterého by UIKit volal. */
    private fun SpoustecVyberu.otevri(predPrezentaci: () -> Unit = {}): DelegatVyberu {
        var delegat: DelegatVyberu? = null
        val ok = spust {
            predPrezentaci()
            delegat = it
            true
        }
        assertTrue(ok)
        return checkNotNull(delegat)
    }

    @Test
    fun typyObsahuProLogoJsouJenPngAJpeg() {
        assertEquals(listOf("public.png", "public.jpeg"), typyObsahu(DruhSouboru.OBRAZEK_LOGA).map { it.identifier })
    }

    @Test
    fun typyObsahuProLibovolnySouborJeItemAAzNikdyPrazdne() {
        assertEquals(listOf("public.item"), typyObsahu(DruhSouboru.LIBOVOLNY).map { it.identifier })
        for (druh in DruhSouboru.entries) assertTrue(typyObsahu(druh).isNotEmpty())
    }

    @Test
    fun nazevZastupceJakoFileKit() {
        assertEquals("zaloha.zip", nazevZastupce("zaloha", "zip"))
        assertEquals("zaloha.csv", nazevZastupce("zaloha", " .csv "))
        assertEquals("zaloha", nazevZastupce("zaloha", null))
        assertEquals("zaloha", nazevZastupce("zaloha", "  "))
        assertEquals("a:b.zip", nazevZastupce("a/b", "zip"))
        assertEquals("a.z:ip", nazevZastupce("a", "z/ip"))
    }
}
