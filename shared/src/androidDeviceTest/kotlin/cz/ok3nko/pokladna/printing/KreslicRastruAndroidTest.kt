package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KreslicRastruAndroidTest {
    private val kreslic = KreslicRastruAndroid()

    private val uctenka = Uctenka(
        listOf(
            Radek.Nadpis("Stánek U Řeky"),
            Radek.Text("Příliš žluťoučký kůň"),
            Radek.Oddelovac,
            Radek.Hodnota("Celkem", "180,00", tucne = true),
        ),
    )

    @Test
    fun vyskaAVelikostPruhu() {
        for (sirka in listOf(ProfilTiskarny.SIRKA_58, ProfilTiskarny.SIRKA_80)) {
            val plan = kreslic.plan(uctenka, sirka)
            assertTrue(plan.vyska > 0)
            assertEquals(sirka / 8 * PRUH, plan.pruh(0, PRUH).size)
            assertEquals(sirka / 8 * plan.vyska, plan.pruh(0, plan.vyska).size)
            assertTrue(plan.pruh(0, plan.vyska).any { it != 0.toByte() })
        }
    }

    @Test
    fun pruhyPoCastechDajiCelek() {
        val plan = kreslic.plan(uctenka, ProfilTiskarny.SIRKA_58)
        val casti = (0 until plan.vyska step PRUH)
            .map { plan.pruh(it, minOf(PRUH, plan.vyska - it)) }
            .fold(ByteArray(0)) { a, b -> a + b }
        assertArrayEquals(plan.pruh(0, plan.vyska), casti)
    }

    @Test
    fun diakritikaSeKresli() {
        fun rastr(text: String): ByteArray {
            val plan = kreslic.plan(Uctenka(listOf(Radek.Text(text))), ProfilTiskarny.SIRKA_58)
            return plan.pruh(0, plan.vyska)
        }
        assertFalse(rastr("Ř").contentEquals(rastr("R")))
    }

    private fun logo(sirka: Int, vyska: Int): LogoUctenky {
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val maska = 0xFF shl (naRadek * 8 - sirka)
        val d = ByteArray(naRadek * vyska) { i ->
            val b = (i * 37 + (i / naRadek) * 11) and 0xFF
            (if (i % naRadek == naRadek - 1) b and maska else b).toByte()
        }
        return LogoUctenky.z(sirka, vyska, d)!!
    }

    private fun bit(rastr: ByteArray, sirkaBodu: Int, x: Int, y: Int): Boolean {
        val b = rastr[y * (sirkaBodu / 8) + x / 8].toInt()
        return (b shr (7 - x % 8)) and 1 == 1
    }

    /** Logo 384 × 240 na papíře 384 bodů: bity v pruhu jsou přesně `logo.data()` (bez filtrace, bod na bod). */
    @Test
    fun logoNejvetsiOdpovidaDatumBodNaBod() {
        val l = logo(384, 240)
        val plan = kreslic.plan(Uctenka(listOf(Radek.Obrazek(l))), ProfilTiskarny.SIRKA_58)
        assertEquals(4 + 240 + 4, plan.vyska)
        assertArrayEquals(l.data(), plan.pruh(4, 240))
        // okraje nad a pod logem jsou bílé
        assertTrue(plan.pruh(0, 4).all { it == 0.toByte() })
        assertTrue(plan.pruh(244, 4).all { it == 0.toByte() })
    }

    /** Menší logo na středu v celých bodech a po částech (pruh po pruhu) dá totéž jako najednou. */
    @Test
    fun logoNaStreduMaBityJakoDataAPruhyDajiCelek() {
        val l = logo(201, 61)
        val plan = kreslic.plan(Uctenka(listOf(Radek.Obrazek(l))), ProfilTiskarny.SIRKA_58)
        val cele = plan.pruh(0, plan.vyska)
        val x0 = (4 + (376 - 201) / 2) // 91
        for (y in 0 until l.vyska) {
            for (x in 0 until l.sirka) {
                assertEquals("($x,$y)", l.cerny(x, y), bit(cele, ProfilTiskarny.SIRKA_58, x0 + x, 4 + y))
            }
        }
        val casti = (0 until plan.vyska step PRUH)
            .map { plan.pruh(it, minOf(PRUH, plan.vyska - it)) }
            .fold(ByteArray(0)) { a, b -> a + b }
        assertArrayEquals(cele, casti)
    }

    /**
     * Úzký profil (256 a 320 bodů) a logo 384: logo se zmenší na šířku papíru se zachováním poměru stran (nejbližší
     * soused), nic se neořízne a výška pruhu pojme zmenšené logo.
     */
    @Test
    fun logoSirsiNezPapirSeZmensiNaSirkuPapiru() {
        val l = logo(384, 16)
        for (papir in listOf(ProfilTiskarny.SIRKA_MIN, 320)) {
            val plan = kreslic.plan(Uctenka(listOf(Radek.Obrazek(l))), papir)
            val vyskaLoga = Math.round(16f * papir / 384)
            assertTrue("výška pojme zmenšené logo ($papir)", plan.vyska >= 4 + vyskaLoga + 4)
            val cele = plan.pruh(0, plan.vyska)
            assertEquals(papir / 8 * plan.vyska, cele.size)
            val cerne = (0 until plan.vyska).sumOf { y -> (0 until papir).count { x -> bit(cele, papir, x, y) } }
            assertTrue("zmenšené logo je vidět ($papir)", cerne > 0)
        }
    }

    private companion object {
        const val PRUH = 24
    }
}
