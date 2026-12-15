package cz.ok3nko.pokladna.core.qr

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NastaveniQrTest {
    @Test
    fun klic() {
        assertEquals("qr.okamzita", NastaveniQr.KLIC_OKAMZITA)
    }

    @Test
    fun okamzitaVychoziZapnuto() {
        assertTrue(NastaveniQr.okamzita(null))
        assertTrue(NastaveniQr.okamzita("1"))
        assertFalse(NastaveniQr.okamzita("0"))
        for (h in listOf("", "true", "false", "2", " 0", "ano")) assertTrue(NastaveniQr.okamzita(h), h)
    }

    @Test
    fun zapisACteniSouhlasi() {
        for (z in listOf(true, false)) assertEquals(z, NastaveniQr.okamzita(NastaveniQr.hodnota(z)))
        assertEquals("1", NastaveniQr.hodnota(true))
        assertEquals("0", NastaveniQr.hodnota(false))
    }
}
