package cz.ok3nko.eet.crypto

import platform.Foundation.NSError
import platform.Foundation.NSOSStatusErrorDomain
import platform.Foundation.NSURLErrorDomain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Převod `NSError` (CFError z `SecKeyCreateSignature`) na `EetPodpisException` (docs/20 kap. 3.3). */
class PodpisChybyIosTest {

    private fun os(kod: Long) = NSError(domain = NSOSStatusErrorDomain, code = kod, userInfo = null)

    @Test
    fun osStatusZDomenyOsStatus() {
        val docasne = chybaPodpisuIos(os(-25308), "SecKeyCreateSignature")
        assertEquals(DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY, docasne.druh)
        assertEquals(-25308L, docasne.platformniKod)
        assertEquals("SecKeyCreateSignature", docasne.puvod)
        assertNull(docasne.cause)
        assertEquals(DruhChybyPodpisu.KLIC_CHYBI, chybaPodpisuIos(os(-25300), "x").druh)
        assertEquals(DruhChybyPodpisu.PODPIS, chybaPodpisuIos(os(-50), "x").druh)
    }

    @Test
    fun jinaDomenaNeboBezChybyJePodpis() {
        val jina = chybaPodpisuIos(NSError(domain = NSURLErrorDomain, code = -25308, userInfo = null), "x")
        assertEquals(DruhChybyPodpisu.PODPIS, jina.druh)
        assertNull(jina.platformniKod)
        assertEquals(DruhChybyPodpisu.PODPIS, chybaPodpisuIos(null, "x").druh)
    }
}
