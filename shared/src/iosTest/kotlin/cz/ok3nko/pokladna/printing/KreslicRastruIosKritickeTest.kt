package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Orientace, diakritika, umístění loga a dlouhá účtenka na iOS simulátoru (docs/53 kap. 11.1). */
class KreslicRastruIosKritickeTest {
    private val kreslic = KreslicRastruIos()

    private fun cele(u: Uctenka, sirka: Int = 384): Pair<PlanRastru, ByteArray> {
        val plan = kreslic.plan(u, sirka)
        return plan to plan.pruh(0, plan.vyska)
    }

    private fun uctenka(vararg radky: Radek) = Uctenka(radky.toList())

    private fun bod(data: ByteArray, sirka: Int, x: Int, y: Int): Boolean =
        data[y * (sirka / 8) + x / 8].toInt() and (0x80 shr (x % 8)) != 0

    private fun cerneBody(data: ByteArray, sirka: Int, vyska: Int): List<Pair<Int, Int>> = buildList {
        for (y in 0 until vyska) for (x in 0 until sirka) if (bod(data, sirka, x, y)) add(x to y)
    }

    private fun cernych(data: ByteArray): Int = data.sumOf { it.toInt().and(0xFF).countOneBits() }

    @Test
    fun textNeniZrcadlenyAniVzhuruNohama() {
        // „F“ má svislici vlevo a obě ramena nahoře: zrcadlení prohodí levou a pravou půlku, převrácení horní a dolní
        val (plan, data) = cele(uctenka(Radek.Text("F", tucne = true, velikost = VelikostTextu.L)))
        val body = cerneBody(data, 384, plan.vyska)
        val stredX = (body.minOf { it.first } + body.maxOf { it.first }) / 2
        val stredY = (body.minOf { it.second } + body.maxOf { it.second }) / 2
        val vlevo = body.count { it.first <= stredX }
        val nahore = body.count { it.second <= stredY }
        assertTrue(vlevo > body.size - vlevo, "víc černé vlevo: $vlevo z ${body.size}")
        assertTrue(nahore > body.size - nahore, "víc černé nahoře: $nahore z ${body.size}")
    }

    @Test
    fun hacekACarkaJsouNadPismenem() {
        fun body(text: String): List<Pair<Int, Int>> {
            val (plan, data) = cele(uctenka(Radek.Text(text, velikost = VelikostTextu.L)))
            return cerneBody(data, 384, plan.vyska)
        }
        for ((bez, s) in listOf("C" to "Č", "e" to "ě", "u" to "ů", "a" to "á", "r" to "ř", "z" to "ž")) {
            val zaklad = body(bez)
            val diakritika = body(s)
            val vrch = zaklad.minOf { it.second }
            assertTrue(diakritika.minOf { it.second } < vrch - 1, "$s: znaménko nad písmenem $bez")
            assertTrue(diakritika.count { it.second < vrch } > 3, "$s: znaménko má nějaké body")
            assertEquals(zaklad.maxOf { it.second }, diakritika.maxOf { it.second }, "$s: účaří stejné")
        }
    }

    @Test
    fun logoMeziTextyNeniZrcadleneAniPrevraceneANicNeprekryva() {
        // vzor bez symetrie: 0xA5 ve všech řádcích zrcadlení ani převrácení neodhalí
        val l = logoZBodu(64, 40) { x, y -> x < 8 || y < 4 || ((x * 7 + y * 13) % 11 == 0 && x > y) }
        val (plan, data) = cele(uctenka(Radek.Text("HORE"), Radek.Obrazek(l), Radek.Text("DOLE")))
        val x0 = (384 - 64) / 2
        fun sediNa(y0: Int) = (0 until 40).all { y ->
            (0 until 384).all { x -> bod(data, 384, x, y0 + y) == (x - x0 in 0 until 64 && l.cerny(x - x0, y)) }
        }
        val mista = (0..plan.vyska - 40).filter(::sediNa)
        assertEquals(1, mista.size, "logo právě jednou a bez přimíšeného textu: $mista")
        val y0 = mista.single()
        val body = cerneBody(data, 384, plan.vyska)
        assertTrue(body.any { it.second < y0 }, "text nad logem")
        assertTrue(body.any { it.second >= y0 + 40 }, "text pod logem")
    }

    @Test
    fun logoSirsiNezPapirSeZmensiCeleNeOrizne() {
        // černé krajní třetiny z 384 bodů; po zmenšení na 256 musí být vidět obě, oříznutí by to nesplnilo
        val l = logoZBodu(384, 30) { x, _ -> x < 128 || x >= 256 }
        val (plan, data) = cele(uctenka(Radek.Obrazek(l)), sirka = 256)
        val radky = (0 until plan.vyska).filter { y -> (0 until 256).any { x -> bod(data, 256, x, y) } }
        assertEquals(20, radky.size, "výška zmenšená ve stejném poměru")
        val y = radky.first()
        for (x in listOf(0, 40, 80, 175, 220, 255)) assertTrue(bod(data, 256, x, y), "černá v $x")
        for (x in listOf(90, 128, 165)) assertFalse(bod(data, 256, x, y), "bílá v $x")
    }

    @Test
    fun dlouhaUctenkaPoPruzichDavaStejnyObrazITisk() {
        val polozky = List(300) { Radek.Polozka("Položka č. $it – Žďárská klobása", "2 × 45,00", "90,00 Kč") }
        val u = Uctenka(listOf(Radek.Nadpis("Stánek")) + polozky + Radek.Text("KONEC DLOUHÉ ÚČTENKY"))
        val (plan, data) = cele(u)
        assertTrue(plan.vyska > 8_000, "dlouhá: ${plan.vyska}")
        // náhodný přístup ke konci a doprostřed, bez předchozích pruhů
        for (od in listOf(plan.vyska - 40, plan.vyska / 2 + 3)) {
            val pruh = plan.pruh(od, 37)
            assertContentEquals(data.copyOfRange(od * 48, (od + 37) * 48), pruh, "od $od")
            assertTrue(cernych(pruh) > 0, "od $od není prázdný")
        }
        val sber = mutableListOf<Byte>()
        EscPos.rastr(plan, 384, PrikazRastru.GS_V_0, preskakovat = false).forEach { d -> d.bajty.forEach(sber::add) }
        val dekoder = DekoderEscPos(384).dekoduj(sber.toByteArray())
        assertTrue(dekoder.chyby.isEmpty(), "${dekoder.chyby.take(3)}")
        assertFalse(dekoder.utrzeno)
        assertEquals(plan.vyska, dekoder.radky.size)
        var rozdilu = 0
        for (y in 0 until plan.vyska) {
            for (x in 0 until 384) if (dekoder.radky[y][x] != bod(data, 384, x, y)) rozdilu++
        }
        // smí se lišit jen body rozbité kvůli sekvencím `DLE EOT` uvnitř dat obrazu
        assertTrue(rozdilu <= cernych(data) / 1_000, "rozdílných bodů $rozdilu z ${cernych(data)} černých")
    }

    private fun logoZBodu(sirka: Int, vyska: Int, cerny: (Int, Int) -> Boolean): LogoUctenky {
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val d = ByteArray(naRadek * vyska)
        for (y in 0 until vyska) {
            for (x in 0 until sirka) {
                if (!cerny(x, y)) continue
                val i = y * naRadek + x / 8
                d[i] = (d[i].toInt() or (0x80 shr (x % 8))).toByte()
            }
        }
        return checkNotNull(LogoUctenky.z(sirka, vyska, d))
    }
}
