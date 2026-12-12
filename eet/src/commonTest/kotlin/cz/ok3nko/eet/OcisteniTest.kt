package cz.ok3nko.eet

import cz.ok3nko.eet.xml.Ocisteni
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Očištění textů ze sítě – docs/18, kap. 3.6. */
class OcisteniTest {

    private fun t(s: String, limit: Int = 300) = Ocisteni.text(s, limit)

    @Test
    fun limity() {
        assertEquals(300, Ocisteni.LIMIT_TEXT)
        assertEquals(100, Ocisteni.LIMIT_FAULTCODE)
        assertEquals(200, Ocisteni.LIMIT_POPIS)
        assertEquals(64, Ocisteni.LIMIT_ID)
    }

    @Test
    fun ridiciZnakyNahradiMezerou() {
        // C0, DEL, C1 – hranice rozsahů
        for (k in (0x00..0x1F) + 0x7F + (0x80..0x9F)) {
            assertEquals("a b", t("a" + k.toChar() + "b"), "U+${k.toString(16)}")
        }
        // těsně za hranicemi zůstává (0x7E, NBSP 0xA0, 0xA1)
        assertEquals("a~b", t("a~b"))
        assertEquals("a\u00A0b", t("a\u00A0b"))
        assertEquals("a¡b", t("a¡b"))
    }

    @Test
    fun bidiAFormatovaciZnaky() {
        val nahradit = listOf(0x061C) + (0x200B..0x200F) + (0x202A..0x202E) + (0x2066..0x2069) + 0x2028 + 0x2029 + 0xFEFF
        for (k in nahradit) assertEquals("a b", t("a" + k.toChar() + "b"), "U+${k.toString(16)}")
        // sousední znaky mimo rozsahy zůstávají
        for (k in listOf(0x200A, 0x2010, 0x202F, 0x205F, 0x2070, 0x2027, 0xFEFE, 0xFF00)) {
            assertEquals("a${k.toChar()}b", t("a" + k.toChar() + "b"), "U+${k.toString(16)}")
        }
    }

    @Test
    fun surrogaty() {
        val emoji = "😀"
        assertEquals("a${emoji}b", t("a${emoji}b"))
        assertEquals("a b", t("a\uD800b"))         // osamocený vysoký
        assertEquals("a b", t("a\uDC00b"))         // osamocený nízký
        assertEquals("a", t("a\uD800"))            // vysoký na konci
        assertEquals("a b", t("a\uDE00\uD83Db"))  // obrácené pořadí = dva osamocené
        assertEquals(emoji, t("\uD800$emoji"))     // osamocený před párem
        // výsledek nikdy neobsahuje osamocený surrogát
        val vstup = "\uD800x\uDC00😀\uD83D"
        val vysledek = t(vstup)
        var i = 0
        while (i < vysledek.length) {
            val c = vysledek[i]
            if (c.isHighSurrogate()) {
                assertTrue(i + 1 < vysledek.length && vysledek[i + 1].isLowSurrogate(), vysledek)
                i += 2
            } else {
                assertTrue(!c.isSurrogate(), vysledek)
                i++
            }
        }
    }

    @Test
    fun slouceniAOrez() {
        assertEquals("a b c", t("  a \t\r\n b\u0000\u0001c  "))
        assertEquals("", t(" \n\t\u202E\uFEFF "))
        assertEquals("", t(""))
        // jen ASCII mezera a nahrazené znaky se slučují; NBSP zůstává obsahem
        assertEquals("a \u00A0 b", t("a \u00A0 b"))
    }

    @Test
    fun zkraceniPoKodovychBodech() {
        val emoji = "😀"
        // 3 kódové body = 6 UTF-16 jednotek
        assertEquals(emoji.repeat(3), t(emoji.repeat(10), 3))
        assertEquals("ab$emoji", t("ab$emoji$emoji", 3))
        assertEquals("ab", t("ab$emoji", 2))
        // přesně na limitu se nic neztratí
        assertEquals("x".repeat(300), t("x".repeat(300)))
        assertEquals("x".repeat(300), t("x".repeat(301)))
        // řídicí znaky a mezery na začátku se do limitu nepočítají
        assertEquals("abc", t("\u0001\u0002   abcdef", 3))
        // dlouhý vstup ze samých řídicích znaků → prázdný výsledek, lineárně
        assertEquals("", t("\u0001".repeat(1_000_000), 300))
        // výstup nikdy nepřekročí limit kódových bodů
        for (limit in listOf(1, 2, 63, 64, 100, 200, 300)) {
            val r = t("a b\u202Ec$emoji ".repeat(200), limit)
            var body = 0
            var i = 0
            while (i < r.length) {
                i += if (r[i].isHighSurrogate()) 2 else 1
                body++
            }
            assertTrue(body <= limit, "limit $limit: $body")
        }
    }

    @Test
    fun identifikator() {
        fun a(s: String) = Ocisteni.identifikator(s)
        // nic se nezahazuje ani neslučuje: každý kódový bod mimo 0x20–0x7E → '?'
        assertEquals("a??c", a("aé😀c"))                // pár surrogátů = jeden kódový bod
        assertEquals("a?b", a("a\u0085b"))
        assertEquals("a?b", a("a\u202Eb"))
        assertEquals("a?b", a("a\u00A0b"))
        assertEquals("a?b", a("a\uD800b"))               // osamocený surrogát
        assertEquals("a?b", a("a\u0301b"))               // kombinující znak
        assertEquals("a?b", a("a\nb"))                   // XML whitespace uvnitř se neořezává
        assertEquals("a  b", a("a  b"))                  // mezery se neslučují
        assertEquals("?abc?", a("\u202Eabc\u0001"))      // řídicí a bidi znak na okraji zůstane vidět
        assertEquals("?abc", a("\u00A0abc"))             // NBSP není XML whitespace
        assertEquals("abc", a(" \t\r\nabc\n\r\t "))      // ořez jen [ \t\r\n]
        assertEquals("!~", a(" !~"))
        assertTrue(a((0..0xFFFF).joinToString("") { it.toChar().toString() }).all { it.code in 0x20..0x7E })
        assertEquals(64, a("x".repeat(100)).length)
        assertEquals("?".repeat(64), a("é".repeat(100) + "x".repeat(100)))
    }

    @Test
    fun id() {
        assertNull(Ocisteni.id(null))
        assertNull(Ocisteni.id(""))
        assertNull(Ocisteni.id("  \r\n"))
        assertEquals("???", Ocisteni.id("éé\u202E"))
        assertEquals("abc", Ocisteni.id(" abc "))
        assertEquals(64, Ocisteni.id("a".repeat(65))!!.length)
    }

    @Test
    fun zkraceniNekonciMezerou() {
        assertEquals("abcd", t("abcd efgh", 5))
        assertEquals("abcd e", t("abcd efgh", 6))
        assertEquals("abcd", t("abcd\u202E\u202Eefgh", 5))
        assertEquals("a", t("a b", 2))
        assertEquals("a b", t("a b", 3))
        for (limit in 1..12) {
            val r = t("ab cd\u0001ef\u00A0g h ".repeat(3), limit)
            assertTrue(r.isEmpty() || (r.first() != ' ' && r.last() != ' '), "limit $limit: '$r'")
        }
    }

    @Test
    fun formatovaciZnakyCf() {
        val cf = listOf(0x00AD, 0x180E) + (0x2060..0x2064) + (0x206A..0x206F) + (0xFFF9..0xFFFB)
        for (k in cf) assertEquals("a b", t("a" + k.toChar() + "b"), "U+${k.toString(16)}")
        // tagové znaky U+E0000–E007F (pár surrogátů U+DB40 U+DC00–DC7F)
        assertEquals("a b", t("a\uDB40\uDC00b"))
        assertEquals("a b", t("a\uDB40\uDC41\uDB40\uDC7Fb"))
        // sousední znaky mimo rozsahy zůstávají
        assertEquals("a\uDB40\uDC80b", t("a\uDB40\uDC80b"))
        assertEquals("a\uDB3F\uDFFFb", t("a\uDB3F\uDFFFb"))
        for (k in listOf(0x00AC, 0x00AE, 0x180D, 0x180F, 0xFFF8, 0xFFFC)) {
            assertEquals("a${k.toChar()}b", t("a" + k.toChar() + "b"), "U+${k.toString(16)}")
        }
    }

    @Test
    fun arabskaZnackaJeBidi() {
        assertEquals("a b", t("a\u061Cb"))
        assertEquals("a\u061Bb", t("a\u061Bb"))
        assertEquals("a\u061Db", t("a\u061Db"))
    }
}
