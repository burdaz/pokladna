package cz.ok3nko.pokladna.ui

import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.formaty.formatPocet
import kotlin.test.Test
import kotlin.test.assertEquals

class FormatPoctuTest {
    @Test
    fun oddelujeTisiceJakoCastky() {
        assertEquals("0", formatPocet(0))
        assertEquals("999", formatPocet(999))
        assertEquals("15\u00A0290", formatPocet(15_290))
        assertEquals("1\u00A0000\u00A0000", formatPocet(1_000_000))
        assertEquals(formatKc(1_529_000L), formatPocet(15_290) + "\u00A0Kč")
    }
}
