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
    fun identitaObjcPoPruchoduJeRovnostNeIdentita() {
        val pole = NSMutableArray()
        pole.addObject(picker)
        val zpet = pole.objectAtIndex(0u) as UIViewController
        assertTrue(zpet == picker, "isEqual: platí pro tentýž objekt")
        // pojistka předpokladu: `===` po průchodu přes ObjC vrací false (nový kotlinový obal, ověřeno pokusem
        // 25. 12. 2026). Kdyby Kotlin/Native začal obaly sdílet, tento řádek selže a regresní test prezentace je
        // potřeba přehodnotit.
        assertFalse(zpet === picker, "=== nad objektem ObjC po průchodu ObjC")
    }

    @Test
    fun prezentujPoznaPickerPoPruchoduPresVrstvuObjc() {
        val pole = NSMutableArray()
        pole.addObject(picker)
        val odkaz = OdkazNaPicker()
        val ok = prezentuj(
            zobraz = {},
            prezentovany = { pole.objectAtIndex(0u) as UIViewController },
            picker = picker,
            odkaz = odkaz,
        )
        assertTrue(ok)
        assertFalse(prezentuj(zobraz = {}, prezentovany = { null }, picker = picker, odkaz = odkaz))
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
    fun nazevZastupceJakoFileKit() {
        assertEquals("zaloha.zip", nazevZastupce("zaloha", "zip"))
        assertEquals("zaloha.csv", nazevZastupce("zaloha", " .csv "))
        assertEquals("zaloha", nazevZastupce("zaloha", null))
        assertEquals("zaloha", nazevZastupce("zaloha", "  "))
        assertEquals("a:b.zip", nazevZastupce("a/b", "zip"))
        assertEquals("a.z:ip", nazevZastupce("a", "z/ip"))
    }
}
