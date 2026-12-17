package cz.ok3nko.pokladna.historie

import kotlin.test.Test
import kotlin.test.assertEquals

class FormatMnozstviTest {
    @Test
    fun celeADesetinne() {
        assertEquals("1", formatMnozstvi(1_000))
        assertEquals("2", formatMnozstvi(2_000))
        assertEquals("0,5", formatMnozstvi(500))
        assertEquals("1,25", formatMnozstvi(1_250))
        assertEquals("0,005", formatMnozstvi(5))
        assertEquals("12,001", formatMnozstvi(12_001))
    }
}
