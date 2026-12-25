package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rastr účtenky na iOS simulátoru (docs/47 kap. 6.1, docs/53 kap. 11.1). */
class KreslicRastruIosTest {
    private val kreslic = KreslicRastruIos()

    private fun cele(u: Uctenka, sirka: Int = 384): Pair<PlanRastru, ByteArray> {
        val plan = kreslic.plan(u, sirka)
        return plan to plan.pruh(0, plan.vyska)
    }

    private fun cernych(data: ByteArray): Int = data.sumOf { it.toInt().and(0xFF).countOneBits() }

    private fun uctenka(vararg radky: Radek) = Uctenka(radky.toList())

    @Test
    fun rozmeryPruhuOdpovidajiSirceAVysce() {
        for (sirka in listOf(256, 384, 576)) {
            val plan = kreslic.plan(uctenka(Radek.Nadpis("Stánek"), Radek.Oddelovac), sirka)
            assertTrue(plan.vyska > 0)
            assertEquals(sirka / 8 * 17, plan.pruh(0, 17).size)
            assertEquals(sirka / 8 * plan.vyska, plan.pruh(0, plan.vyska).size)
        }
    }

    @Test
    fun diakritikaNekresliPrazdnoALisiSeOdZnakuBezNi() {
        val (_, s) = cele(uctenka(Radek.Text("Příliš žluťoučký kůň ĚŠČŘŽÝÁÍÉ")))
        val (_, bez) = cele(uctenka(Radek.Text("Prilis zlutoucky kun ESCRZYAIE")))
        assertTrue(cernych(s) > 500, "text se vykreslil")
        assertTrue(!s.contentEquals(bez), "háčky a čárky jsou vidět")
    }

    @Test
    fun velikostiATucnostSeProjevi() {
        val vysky = VelikostTextu.entries.map {
            kreslic.plan(uctenka(Radek.Text("Text", velikost = it)), 384).vyska
        }
        assertTrue(vysky[0] < vysky[1] && vysky[1] < vysky[2], "S < M < L: $vysky")
        val obycejny = cernych(cele(uctenka(Radek.Text("MMMMMMMM"))).second)
        val tucny = cernych(cele(uctenka(Radek.Text("MMMMMMMM", tucne = true))).second)
        assertTrue(tucny > obycejny, "tučné $tucny > $obycejny")
    }

    @Test
    fun zarovnaniPosunujeText() {
        fun prvniSloupec(z: Zarovnani): Int {
            val (plan, data) = cele(uctenka(Radek.Text("II", zarovnani = z)))
            return (0 until 384).first { x ->
                (0 until plan.vyska).any { y -> bod(data, 384, x, y) }
            }
        }
        val vlevo = prvniSloupec(Zarovnani.VLEVO)
        val stred = prvniSloupec(Zarovnani.STRED)
        val vpravo = prvniSloupec(Zarovnani.VPRAVO)
        assertTrue(vlevo < 16 && stred in 150..230 && vpravo > 340, "$vlevo $stred $vpravo")
    }

    @Test
    fun caraJeVodorovnaPresSirkuObsahuADvojitaMaDve() {
        val (plan, data) = cele(uctenka(Radek.Oddelovac))
        val plne = (0 until plan.vyska).filter { y -> (10 until 374).all { x -> bod(data, 384, x, y) } }
        assertTrue(plne.isNotEmpty(), "čára přes celou šířku")
        assertTrue(plne.size <= 4, "tenká čára: $plne")
    }

    @Test
    fun obrazNeniSvisleObraceny() {
        fun radky(u: Uctenka): List<Int> {
            val (plan, data) = cele(u)
            return (0 until plan.vyska).filter { y -> (0 until 384).any { x -> bod(data, 384, x, y) } }
        }
        val apostrof = radky(uctenka(Radek.Text("'''")))
        val podtrzitko = radky(uctenka(Radek.Text("___")))
        assertTrue(apostrof.max() < podtrzitko.min(), "apostrof nahoře $apostrof, podtržítko dole $podtrzitko")
        val (plan, data) = cele(uctenka(Radek.Text("x"), Radek.Oddelovac))
        val cara = (0 until plan.vyska).first { y -> (10 until 374).all { x -> bod(data, 384, x, y) } }
        assertTrue(radky(uctenka(Radek.Text("x"))).max() < cara, "čára je pod textem")
        assertEquals(plan.vyska * 48, data.size)
    }

    @Test
    fun pruhyNavazujiNaCelek() {
        val u = uctenka(
            Radek.Obrazek(logo(200, 40)),
            Radek.Nadpis("Stánek U Žďárské brány"),
            Radek.Oddelovac,
            Radek.Hodnota("Celkem", "123,00 Kč", tucne = true),
            Radek.Text("drobný tisk", velikost = VelikostTextu.S),
            Radek.Oddelovac,
        )
        val (plan, data) = cele(u)
        for (krok in listOf(1, 7, 24)) {
            var slozene = ByteArray(0)
            var y = 0
            while (y < plan.vyska) {
                val v = minOf(krok, plan.vyska - y)
                slozene += plan.pruh(y, v)
                y += v
            }
            assertContentEquals(data, slozene, "pruh $krok")
        }
    }

    @Test
    fun logoZUlozenychPixeluJeBodNaBodNaStred() {
        val l = logo(200, 16)
        val (_, data) = cele(uctenka(Radek.Obrazek(l)))
        val x0 = (384 - 200) / 2
        val y0 = 4 // horní okraj rastru
        for (y in 0 until l.vyska) {
            for (x in 0 until l.sirka) {
                assertEquals(l.cerny(x, y), bod(data, 384, x0 + x, y0 + y), "bod $x,$y")
            }
        }
        assertEquals(cernych(l.data()), cernych(data), "nic mimo logo")
    }

    @Test
    fun logoSirsiNezPapirSeZmensiNeoriznuv() {
        val l = logo(384, 16, bajt = 0xFF)
        val (plan, data) = cele(uctenka(Radek.Obrazek(l)), sirka = 256)
        val radek = (0 until plan.vyska).first { y -> (0 until 256).all { x -> bod(data, 256, x, y) } }
        assertTrue(radek >= 4)
    }

    private fun bod(data: ByteArray, sirka: Int, x: Int, y: Int): Boolean =
        data[y * (sirka / 8) + x / 8].toInt() and (0x80 shr (x % 8)) != 0

    private fun logo(sirka: Int, vyska: Int, bajt: Int = 0xA5): LogoUctenky {
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val maska = 0xFF shl (naRadek * 8 - sirka)
        val d = ByteArray(naRadek * vyska) { i ->
            (if (i % naRadek == naRadek - 1) bajt and maska else bajt).toByte()
        }
        return checkNotNull(LogoUctenky.z(sirka, vyska, d))
    }
}
