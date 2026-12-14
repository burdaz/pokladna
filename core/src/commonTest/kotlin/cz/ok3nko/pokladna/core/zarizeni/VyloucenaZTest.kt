package cz.ok3nko.pokladna.core.zarizeni

import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pravidla vylučování Z (docs/24 kap. 5.2, [K4 A]) – čistá funkce. */
class VyloucenaZTest {
    private fun volba(n: List<NalezZ>, rok: Int?) = VolbaZVysledek.Volba(vyloucena(n, rok), emptyList())

    @Test
    fun dbPokladnaVzdyTvrde() {
        assertEquals(
            listOf(VyloucenaZ(3, null, ZdrojZ.DB_POKLADNA, true)),
            vyloucena(listOf(NalezZ(3, null, ZdrojZ.DB_POKLADNA)), 2027),
        )
    }

    @Test
    fun rokyRad() {
        for (zdroj in listOf(ZdrojZ.DB_RADA, ZdrojZ.TREZOR, ZdrojZ.ODLOZENA_RADA)) {
            val v = vyloucena(
                listOf(NalezZ(1, 2027, zdroj), NalezZ(2, 2026, zdroj), NalezZ(3, 2025, zdroj), NalezZ(4, 2099, zdroj)),
                2027,
            )
            assertEquals(
                listOf(
                    VyloucenaZ(1, 2027, zdroj, true),
                    VyloucenaZ(2, 2026, zdroj, false),
                    VyloucenaZ(4, 2099, zdroj, true),
                ),
                v,
                "$zdroj: starší rok se ignoruje, budoucí tvrdě",
            )
        }
    }

    @Test
    fun odlozenaPokladnaPodleRad() {
        val c = CteniZ.Precteno(setOf(5), emptySet(), radyNeverohodne = false, neverohodne = false)
        assertEquals(listOf(NalezZ(5, null, ZdrojZ.ODLOZENA_POKLADNA, false)), c.nalezy(2027), "bez řad → měkce")
        val stare = CteniZ.Precteno(setOf(5), setOf(2025 to 5), radyNeverohodne = false, neverohodne = false)
        assertFalse(
            stare.nalezy(2027).single {
                it.zdroj == ZdrojZ.ODLOZENA_POKLADNA
            }.vynutitTvrde,
            "jen starší roky → měkce",
        )
        val lonske = CteniZ.Precteno(setOf(5), setOf(2026 to 5), radyNeverohodne = false, neverohodne = false)
        assertTrue(lonske.nalezy(2027).single { it.zdroj == ZdrojZ.ODLOZENA_POKLADNA }.vynutitTvrde)
        val necitelne = CteniZ.Precteno(setOf(5), emptySet(), radyNeverohodne = true, neverohodne = true)
        assertTrue(necitelne.nalezy(2027).single().vynutitTvrde, "řady nejdou přečíst → tvrdě")
        assertTrue(c.nalezy(null).single().vynutitTvrde, "nevěrohodné hodiny → tvrdě")
        assertEquals(listOf(VyloucenaZ(5, null, ZdrojZ.ODLOZENA_POKLADNA, false)), vyloucena(c.nalezy(2027), 2027))
    }

    @Test
    fun hodinyNeverohodneVseTvrde() {
        val v = vyloucena(listOf(NalezZ(1, 2020, ZdrojZ.DB_RADA), NalezZ(2, null, ZdrojZ.ODLOZENA_POKLADNA)), null)
        assertTrue(v.all { it.tvrda })
        assertEquals(2, v.size)
    }

    /** [K4 A]: měkká Z jen dokud zbývá volné Z; jinak jen bez tvrdých. */
    @Test
    fun volnaZPriVycerpani() {
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8, 9), volba(listOf(NalezZ(1, 2027, ZdrojZ.DB_RADA)), 2027).volnaZ)
        val vse = (1..9).map { NalezZ(it, if (it <= 5) 2027 else 2026, ZdrojZ.TREZOR) }
        assertEquals(listOf(6, 7, 8, 9), volba(vse, 2027).volnaZ)
        assertEquals(emptyList(), volba((1..9).map { NalezZ(it, 2027, ZdrojZ.DB_RADA) }, 2027).volnaZ)
    }

    @Test
    fun duplicityJednou() {
        val n = listOf(NalezZ(1, 2027, ZdrojZ.DB_RADA), NalezZ(1, 2027, ZdrojZ.DB_RADA))
        assertEquals(1, vyloucena(n, 2027).size)
    }
}
