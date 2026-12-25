@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIPresentationController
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
        val d = DelegatVyberu { error("chyba v obsluze") }
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
        d.documentPicker(picker, didPickDocumentsAtURLs = listOf(adresa))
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
    }
}
