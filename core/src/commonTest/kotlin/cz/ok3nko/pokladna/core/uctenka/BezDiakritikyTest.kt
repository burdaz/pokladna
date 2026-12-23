package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BezDiakritikyTest {
    private fun over(u: Uctenka, znaku: Int): String {
        val s = TextovaUctenka.vykresliAscii(u, znaku)
        assertTrue(s.all { it == '\n' || it.code in 0x20..0x7E }, s)
        s.split('\n').forEach { assertTrue(it.length <= znaku, "$znaku: '$it'") }
        return s
    }

    @Test
    fun cestinaASlovenstina() {
        assertEquals(
            "Prilis zlutoucky kun upel dabelske ody",
            BezDiakritiky.preved("Příliš žluťoučký kůň úpěl ďábelské ódy"),
        )
        assertEquals("LLL lrAa o", BezDiakritiky.preved("ĹĽĽ ľŕÄä ô"))
    }

    @Test
    fun sousedniJazyky() {
        assertEquals("Muller Strasse Lodz Gyor", BezDiakritiky.preved("Müller Straße Łódź Győr"))
        assertEquals("-5 a-b", BezDiakritiky.preved("\u22125 a\u2011b"))
    }

    @Test
    fun znamenkaATypografie() {
        assertEquals("2 x 3 - - - ... \"a\" 'b'", BezDiakritiky.preved("2 × 3 – — · … „a“ ‚b‘"))
    }

    @Test
    fun rozlozenyVstupAOstatniZnaky() {
        // NFD: c + háček
        assertEquals("c", BezDiakritiky.preved("č"))
        // náhradní pár = jeden otazník, stejně jako jeden neznámý znak
        assertEquals("? EUR ?", BezDiakritiky.preved("😀 € \u0001"))
        assertEquals("a\nb\nc d", BezDiakritiky.preved("a\r\nb\rc\td"))
    }

    @Test
    fun castkaSPevnouMezerouSeNelame() {
        val u = Uctenka(listOf(Radek.Hodnota("Celkem částka k zaplacení", "1\u00A0234\u202F567,00\u2009Kč")))
        val s = over(u, 16)
        assertTrue(s.contains("1 234 567,00 Kc"), s)
    }

    @Test
    fun sirkaSeDodrziIPoRozsireni() {
        val u = Uctenka(
            listOf(
                Radek.Nadpis("Stánek … … … … … … … … … … … … … … …"),
                Radek.Polozka("Párek…".repeat(10), "2 × 45,00", "90,00"),
                Radek.Kod("EET POK", "ab12-cd34-ef56-7890-ab12-cd34-ef56-7890"),
                Radek.Upozorneni("KOPIE"),
                Radek.Oddelovac,
            ),
        )
        for (znaku in listOf(1, 16, 32, 48)) over(u, znaku)
    }
}
