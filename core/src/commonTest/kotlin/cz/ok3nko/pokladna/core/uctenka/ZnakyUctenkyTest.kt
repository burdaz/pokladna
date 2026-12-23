package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Povolené znaky vlastního textu a jejich náhrada v ASCII (docs/51 kap. 6.3, 12). */
class ZnakyUctenkyTest {
    private fun jeAscii(s: String) = s.all { it == '\n' || it.code in 0x20..0x7E }

    @Test
    fun kazdyPovolenyKodovyBodMaNahraduVAsciiBezOtazniku() {
        var povolenych = 0
        for (bod in 0..0x10FFFF) {
            if (!ZnakyUctenky.povolen(bod)) continue
            povolenych++
            val a = ZnakyUctenky.ascii(bod)
            assertTrue(a.isNotEmpty(), "U+${bod.toString(16)}")
            assertTrue(jeAscii(a), "U+${bod.toString(16)} → '$a'")
            if (bod != '?'.code) assertFalse(a.contains('?'), "U+${bod.toString(16)} → '$a'")
            if (bod != '_'.code) assertNotEquals("_", a, "zástupný znak tabulky, U+${bod.toString(16)}")
        }
        // LF + 95 ASCII + Latin-1 (62) + Latin Extended-A (128) + 14 vyjmenovaných
        assertEquals(1 + 95 + 62 + 128 + 14, povolenych)
    }

    @Test
    fun konkretniNahrady() {
        val ocekavano = mapOf(
            'č' to "c", 'Ř' to "R", 'ß' to "ss", 'æ' to "ae", 'Æ' to "AE", 'ł' to "l", 'Ł' to "L", 'œ' to "oe",
            'Œ' to "OE", 'þ' to "th", 'Þ' to "TH", 'ð' to "d", 'ÿ' to "y", 'ő' to "o", 'ů' to "u", 'ĳ' to "ij",
            'ſ' to "s", '€' to "EUR", '•' to "*", '’' to "'", '‘' to "'", '‚' to "'", '“' to "\"", '”' to "\"",
            '„' to "\"", '–' to "-", '—' to "-", '…' to "...", '°' to "o", '§' to "S", '·' to "-", 'A' to "A",
            ' ' to " ", '~' to "~",
        )
        for ((znak, na) in ocekavano) assertEquals(na, ZnakyUctenky.ascii(znak.code), "'$znak'")
        assertEquals("\n", ZnakyUctenky.ascii('\n'.code))
    }

    @Test
    fun nepovolenaDavaOtaznik() {
        assertEquals("?", ZnakyUctenky.ascii(0x1F600))
        assertEquals("?", ZnakyUctenky.ascii(0x0D))
    }

    @Test
    fun odmitnuteVektory() {
        val odmitnute = listOf(
            0x202E, 0x2066, 0x200B, 0xFEFF, 0x00AD, 0x0085, 0x00A0, 0x2028, 0x2029, 0x0B, 0x0C, 0x0D, 0x09, 0x00,
            0x1B, 0x7F, 0x80, 0x9F, 0x0410, 0x05D0, 0x0301, 0x1F600, 0xD800, 0xDFFF, 0xD7, 0xF7, 0x200E, 0x2060,
            0x10FFFF, -1,
        )
        for (bod in odmitnute) assertFalse(ZnakyUctenky.povolen(bod), "U+${bod.toString(16)}")
    }

    @Test
    fun povoleneHranice() {
        for (bod in listOf(0x0A, 0x20, 0x7E, 0xC0, 0xFF, 0x100, 0x17F, 0xB0, 0xA7, 0xB7, 0x20AC)) {
            assertTrue(ZnakyUctenky.povolen(bod), "U+${bod.toString(16)}")
        }
        for (bod in listOf(0x1F, 0x7F, 0xA0, 0xBF, 0x180, 0x2012, 0x2015, 0x20AB, 0x20AD)) {
            assertFalse(ZnakyUctenky.povolen(bod), "U+${bod.toString(16)}")
        }
    }

    @Test
    fun kombinujiciZnaky() {
        assertTrue(ZnakyUctenky.jeKombinujici(0x0301))
        assertTrue(ZnakyUctenky.jeKombinujici(0x036F))
        assertFalse(ZnakyUctenky.jeKombinujici('a'.code))
        assertFalse(ZnakyUctenky.jeKombinujici(0xA0))
        for (bod in 0..0x10FFFF) if (ZnakyUctenky.jeKombinujici(bod)) assertFalse(ZnakyUctenky.povolen(bod))
    }

    @Test
    fun kodovyBodNaSkladaNahradniPar() {
        assertEquals(0x1F600, ZnakyUctenky.kodovyBodNa("a😀", 1))
        assertEquals(0xD83D, ZnakyUctenky.kodovyBodNa("\uD83D", 0), "osamocený surogát")
        assertEquals('a'.code, ZnakyUctenky.kodovyBodNa("a😀", 0))
    }
}
