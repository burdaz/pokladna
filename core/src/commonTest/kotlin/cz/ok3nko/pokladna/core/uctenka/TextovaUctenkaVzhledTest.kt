package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Textový výstup a rychlý režim s vlastním textem: velikost a tučné se ignorují, zarovnání mezerami (docs/51 kap. 6). */
class TextovaUctenkaVzhledTest {
    private fun uc(vararg r: Radek) = Uctenka(r.toList())

    @Test
    fun velikostATucneSeIgnoruji() {
        val prosty = uc(Radek.Text("Dobrou chut", Zarovnani.STRED))
        val ozdobeny = uc(Radek.Text("Dobrou chut", Zarovnani.STRED, tucne = true, velikost = VelikostTextu.L))
        val maly = uc(Radek.Text("Dobrou chut", Zarovnani.STRED, tucne = true, velikost = VelikostTextu.S))
        assertEquals(TextovaUctenka.vykresli(prosty, 32), TextovaUctenka.vykresli(ozdobeny, 32))
        assertEquals(TextovaUctenka.vykresli(prosty, 32), TextovaUctenka.vykresli(maly, 32))
    }

    @Test
    fun zarovnaniMezerami() {
        fun r(z: Zarovnani) = TextovaUctenka.vykresli(uc(Radek.Text("abcd", z)), 10)
        assertEquals("abcd", r(Zarovnani.VLEVO))
        assertEquals("   abcd", r(Zarovnani.STRED))
        assertEquals("      abcd", r(Zarovnani.VPRAVO))
    }

    @Test
    fun prazdnyRadekZustaneVTextu() {
        assertEquals("a\n\nb", TextovaUctenka.vykresli(uc(Radek.Text("a\n\nb", Zarovnani.VLEVO)), 10))
    }

    @Test
    fun rychlyRezimMaJenAsciiALf() {
        val text = "Děkujeme, příště zas – 5 € „super“ ‘x’ … ° § · • ß æ Ł\n\nDruhý řádek"
        val v = vydani(vzhled = VzhledUctenky(listOf(OdstavecTextu(text, VelikostTextu.L, true, Zarovnani.VLEVO))))
        val u = SestaveniUctenky.sestav(v, TEXTY)
        val s = TextovaUctenka.vykresliAscii(u, 200)
        assertTrue(s.all { it == '\n' || it.code in 0x20..0x7E }, s)
        assertTrue(s.contains("Dekujeme, priste zas - 5 EUR \"super\" 'x' ... o S - * ss ae L"), s)
        assertTrue(s.contains("\n\nDruhy radek"), "prázdný řádek zůstane: $s")
        assertTrue(!s.contains('?'), s)
    }

    @Test
    fun vsechnyPovoleneZnakyVRychlemRezimuNekonciOtaznikem() {
        val vsechny = buildString {
            for (bod in 0..0x17F) if (ZnakyUctenky.povolen(bod) && bod != '\n'.code) append(bod.toChar())
            append("°§·–—‘’‚“”„•…€")
        }
        val s = BezDiakritiky.preved(vsechny)
        assertTrue(s.all { it.code in 0x20..0x7E }, s)
        assertEquals(1, s.count { it == '?' }, "jen samotný `?` z ASCII")
    }
}
