package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Kritické testy povolených znaků (docs/51 kap. 6.3, 11 „bajty ESC/POS z textu“): sada přesně podle návrhu, náhrada
 * každého povoleného znaku jen v 0x20–0x7E a shoda s rychlým režimem ([BezDiakritiky], [TextovaUctenka]).
 */
class ZnakyUctenkyKritickyTest {
    private fun hex(bod: Int) = "U+" + bod.toString(16).uppercase().padStart(4, '0')

    /** Sada nezávisle sestavená z textu návrhu (docs/51 kap. 6.3), ne z implementace. */
    private fun podleNavrhu(bod: Int): Boolean = bod == 0x0A ||
        bod in 0x20..0x7E ||
        (bod in 0xC0..0xFF && bod != 0xD7 && bod != 0xF7) ||
        bod in 0x100..0x17F ||
        bod in "°§·–—‘’‚“”„•…€".map { it.code }

    private fun jenTisknutelneAscii(s: String) = s.all { it.code in 0x20..0x7E }

    @Test
    fun sadaPresnePodleNavrhuProVsechnyKodoveBody() {
        for (bod in -1..0x10FFFF) assertEquals(podleNavrhu(bod), ZnakyUctenky.povolen(bod), hex(bod))
        assertFalse(ZnakyUctenky.povolen(0x110000))
        assertFalse(ZnakyUctenky.povolen(Int.MAX_VALUE))
        assertFalse(ZnakyUctenky.povolen(Int.MIN_VALUE))
    }

    @Test
    fun nahradaKazdehoPovolenehoZnakuJenTisknutelneAscii() {
        assertEquals("\n", ZnakyUctenky.ascii(0x0A))
        for (bod in (0..0x10FFFF).filter { ZnakyUctenky.povolen(it) && it != 0x0A }) {
            val a = ZnakyUctenky.ascii(bod)
            assertTrue(a.length in 1..3, "${hex(bod)} → '$a'")
            assertTrue(jenTisknutelneAscii(a), "${hex(bod)} → '$a' mimo 0x20–0x7E")
            if (bod != '?'.code) assertFalse('?' in a, "${hex(bod)} → '$a'")
            // ASCII se nemění, písmena zůstanou písmeny (žádný zástupný `_` z tabulky)
            if (bod in 0x20..0x7E) assertEquals(bod.toChar().toString(), a)
            if (bod >= 0xC0 && bod.toChar().isLetter()) assertTrue(a.all { it.isLetter() }, "${hex(bod)} → '$a'")
        }
    }

    @Test
    fun nepovolenyKodovyBodVzdyJedenOtaznik() {
        for (bod in 0..0x10FFFF) if (!ZnakyUctenky.povolen(bod)) assertEquals("?", ZnakyUctenky.ascii(bod), hex(bod))
        assertEquals("?", ZnakyUctenky.ascii(-1))
        assertEquals("?", ZnakyUctenky.ascii(0x110000))
    }

    @Test
    fun velkaAMalaPismenaMajiStejnouNahraduAzNaVelikost() {
        // tabulky jsou ručně psané po řádcích: posun o jednu položku by tu prozradil nesoulad páru velké/malé
        val pary = (0xC0..0x17F).map { it.toChar() }.filter { c ->
            val male = c.lowercaseChar()
            ZnakyUctenky.povolen(c.code) && c.isUpperCase() && male != c && ZnakyUctenky.povolen(male.code)
        }
        assertTrue(pary.size > 80, "párů ${pary.size}")
        for (c in pary) {
            val bod = c.code
            val male = c.lowercaseChar()
            assertEquals(
                ZnakyUctenky.ascii(bod).lowercase(),
                ZnakyUctenky.ascii(male.code).lowercase(),
                "${hex(bod)} / ${hex(male.code)}",
            )
        }
    }

    @Test
    fun nahradaOdpovidaZakladnimuPismenu() {
        // české a slovenské znaky s diakritikou → písmeno bez ní
        val cs = "áčďéěíňóřšťúůýžäľĺôŕÁČĎÉĚÍŇÓŘŠŤÚŮÝŽÄĽĹÔŔ"
        val bez = "acdeeinorstuuyzallorACDEEINORSTUUYZALLOR"
        for ((i, c) in cs.withIndex()) assertEquals(bez[i].toString(), ZnakyUctenky.ascii(c.code), "'$c'")
    }

    @Test
    fun rychlyRezimBezDiakritikyShodnySNahradou() {
        for (bod in 0..0xFFFF) {
            if (!ZnakyUctenky.povolen(bod)) continue
            val c = bod.toChar().toString()
            assertEquals(ZnakyUctenky.ascii(bod), BezDiakritiky.preved(c), hex(bod))
        }
    }

    @Test
    fun rychlyRezimTextoveUctenkyShodnySNahradou() {
        for (bod in 0..0xFFFF) {
            if (!ZnakyUctenky.povolen(bod) || bod == 0x0A) continue
            val u = Uctenka(listOf(Radek.Text("x${bod.toChar()}x", Zarovnani.VLEVO)))
            for (sirka in listOf(32, 48)) {
                assertEquals("x${ZnakyUctenky.ascii(bod)}x", TextovaUctenka.vykresliAscii(u, sirka), hex(bod))
            }
        }
        val lf = Uctenka(listOf(Radek.Text("x\nx", Zarovnani.VLEVO)))
        assertEquals("x\nx", TextovaUctenka.vykresliAscii(lf, 32))
    }

    @Test
    fun rychlyRezimPosilaJenAsciiProLibovolnyVstup() {
        // každý kódový bod BMP (i osamocené surogáty a řídicí znaky) a vzorek mimo BMP, ve všech typech řádků
        val bloky = (0..0xFFFF step 512).map { od ->
            (od until od + 512).joinToString("") { it.toChar().toString() }
        } + listOf("\uD83D\uDE00\uD83C\uDDE8\uD83C\uDDFF\u200D\uD800\uDBFF\uDFFF", "\r\n\r\u001B@\u001D\u0010\u0004")
        for (blok in bloky) {
            val u = Uctenka(
                listOf(
                    Radek.Upozorneni(blok),
                    Radek.Nadpis(blok),
                    Radek.Text(blok, Zarovnani.STRED, tucne = true, velikost = VelikostTextu.L),
                    Radek.Hodnota(blok, blok),
                    Radek.Polozka(blok, blok, blok),
                    Radek.Kod(blok, blok),
                    Radek.Oddelovac,
                ),
            )
            for (sirka in listOf(32, 48)) {
                val s = TextovaUctenka.vykresliAscii(u, sirka)
                val spatne = s.firstOrNull { it != '\n' && it.code !in 0x20..0x7E }
                assertEquals(null, spatne?.code?.let(::hex), "blok od ${hex(blok[0].code)}, šířka $sirka")
            }
        }
    }

    @Test
    fun celaUctenkaSeVsemiPovolenymiZnakyVRychlemRezimuBezOtazniku() {
        val vsechny = (0..0xFFFF).filter { ZnakyUctenky.povolen(it) && it != '?'.code && it != 0x0A }
            .joinToString("") { it.toChar().toString() }
        val odstavce = vsechny.chunked(150).map { OdstavecTextu(it, VelikostTextu.S, true, Zarovnani.VPRAVO) }
        val v = vydani(
            doklad = doklad(prostredi = EetEnvironment.PLAYGROUND),
            jeKopie = true,
            vzhled = VzhledUctenky(odstavce),
        )
        val u = SestaveniUctenky.sestav(v, TEXTY)
        for (sirka in listOf(32, 48)) {
            val s = TextovaUctenka.vykresliAscii(u, sirka)
            assertTrue(s.all { it == '\n' || it.code in 0x20..0x7E })
            assertFalse('?' in s, "žádný povolený znak (ani v pevných textech) nekončí jako `?`")
        }
    }
}
