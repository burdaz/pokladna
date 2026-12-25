package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Dvojitá čára, okraje loga a přeskakování prvků mimo pruh (docs/53 kap. 11.1). */
class KreslicRastruIosOkrajeTest {
    private val kreslic = KreslicRastruIos()

    private fun bod(data: ByteArray, x: Int, y: Int): Boolean = data[y * 48 + x / 8].toInt() and (0x80 shr (x % 8)) != 0

    /** Skupiny po sobě jdoucích řádků, které jsou černé přes celou šířku obsahu. */
    private fun cary(u: Uctenka): List<List<Int>> {
        val plan = kreslic.plan(u, 384)
        val data = plan.pruh(0, plan.vyska)
        val plne = (0 until plan.vyska).filter { y -> (10 until 374).all { x -> bod(data, x, y) } }
        return plne.fold(mutableListOf<MutableList<Int>>()) { skupiny, y ->
            if (skupiny.lastOrNull()?.last() == y - 1) skupiny.last() += y else skupiny += mutableListOf(y)
            skupiny
        }
    }

    /** Upozornění je v rámečku z dvojitých čar (nad a pod textem). */
    @Test
    fun ramecekUpozorneniMaDveDvojiteCarySMezerou() {
        assertEquals(1, cary(Uctenka(listOf(Radek.Oddelovac))).size)
        val skupiny = cary(Uctenka(listOf(Radek.Upozorneni("POZOR"))))
        assertEquals(4, skupiny.size, "$skupiny")
        for ((horni, dolni) in listOf(skupiny[0] to skupiny[1], skupiny[2] to skupiny[3])) {
            val mezera = dolni.first() - horni.last() - 1
            assertTrue(mezera in 2..6, "mezera dvojité čáry $mezera v $skupiny")
        }
        assertTrue(skupiny[2].first() - skupiny[1].last() > 10, "mezi čarami je text: $skupiny")
    }

    @Test
    fun logoSOkrajovymVzoremSedíNaKazdemBodu() {
        val sirka = 101
        val vyska = 33
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val data = ByteArray(naRadek * vyska)
        for (y in 0 until vyska) {
            for (x in 0 until sirka) {
                val okraj = x in setOf(0, sirka - 1) || y in setOf(0, vyska - 1)
                if (okraj || (x + y) % 7 == 0) {
                    data[y * naRadek + x / 8] = (data[y * naRadek + x / 8].toInt() or (0x80 shr (x % 8))).toByte()
                }
            }
        }
        val logo = checkNotNull(LogoUctenky.z(sirka, vyska, data))
        val plan = kreslic.plan(Uctenka(listOf(Radek.Obrazek(logo))), 384)
        val rastr = plan.pruh(0, plan.vyska)
        val x0 = (384 - 2 * 4 - sirka) / 2 + 4
        for (y in 0 until plan.vyska) {
            for (x in 0 until 384) {
                assertEquals(logo.cerny(x - x0, y - 4), bod(rastr, x, y), "bod $x,$y")
            }
        }
    }

    @Test
    fun dlouhaUctenkaPoPruzichSeShodujeSCelkem() {
        val radky = List(40) { i ->
            when (i % 4) {
                0 -> Radek.Text("Ř ŽÁ gjpqy $i", velikost = VelikostTextu.L, tucne = true)
                1 -> Radek.Oddelovac
                2 -> Radek.Nadpis("ĚŠČŘŽÝÁÍÉ $i")
                else -> Radek.Hodnota("Položka $i", "1 234,00 Kč", tucne = true)
            }
        }
        val plan = kreslic.plan(Uctenka(radky), 384)
        val cele = plan.pruh(0, plan.vyska)
        for (krok in listOf(13, 24, 200)) {
            var slozene = ByteArray(0)
            var y = 0
            while (y < plan.vyska) {
                val v = minOf(krok, plan.vyska - y)
                slozene += plan.pruh(y, v)
                y += v
            }
            assertContentEquals(cele, slozene, "pruh $krok")
        }
    }
}
