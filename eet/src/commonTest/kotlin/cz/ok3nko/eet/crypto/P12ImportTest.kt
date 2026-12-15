package cz.ok3nko.eet.crypto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** [P12Import] bez skutečného `.p12` (všechny platformy; docs/31 kap. 4.2, 4.5). */
class P12ImportTest {

    @Test
    fun prilisVelkyBezOtevreni() {
        val h = "heslo".toCharArray()
        val v = assertIs<VysledekNacteni.Chyba>(P12Import.nacti(ByteArray(MAX_P12_B + 1), h))
        assertEquals(ChybaP12.PRILIS_VELKY, v.druh)
        assertTrue(h.all { it == '\u0000' }, "heslo nevynulováno")
    }

    @Test
    fun nesmyslNeniP12() {
        val h = "heslo".toCharArray()
        val v = assertIs<VysledekNacteni.Chyba>(P12Import.nacti(ByteArray(300) { it.toByte() }, h))
        assertTrue(v.druh == ChybaP12.HESLO_NEBO_SOUBOR || v.druh == ChybaP12.POSKOZENY, "druh ${v.druh}")
        assertTrue(h.all { it == '\u0000' }, "heslo nevynulováno")
        // původ jen simpleName (maska), bez message
        assertEquals(PuvodChyby.maska(v.puvod), v.puvod)
    }

    @Test
    fun prazdny() {
        val v = assertIs<VysledekNacteni.Chyba>(P12Import.nacti(ByteArray(0), CharArray(0)))
        assertTrue(v.druh == ChybaP12.HESLO_NEBO_SOUBOR || v.druh == ChybaP12.POSKOZENY, "druh ${v.druh}")
    }

    @Test
    fun p12LoaderChybaBezObsahu() {
        val e = assertFailsWith<IllegalStateException> { P12Loader.load(ByteArray(10), "tajne-heslo") }
        assertTrue(e.message!!.startsWith("Načtení .p12: "), e.message)
        assertTrue("tajne" !in e.message!!, e.message)
    }
}
