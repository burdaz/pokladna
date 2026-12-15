package cz.ok3nko.pokladna.potvrzeni

import kotlin.test.Test
import kotlin.test.assertEquals

class TextFsTest {
    @Test
    fun odstraniRidiciABidiZnaky() {
        // U+202E (RLO, Cf), U+200B (ZWSP, Cf), U+0007 (BEL, Cc)
        assertEquals("Datum tržby", ocistiTextFs("Datum‮ tržby​\u0007"))
    }

    @Test
    fun konceRadkuNahradiMezerouAZkrati() {
        assertEquals("a b c", ocistiTextFs("a\r\nb\n\nc"))
        assertEquals(200, ocistiTextFs("x".repeat(500)).length)
    }
}
