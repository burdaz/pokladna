package cz.ok3nko.eet

import cz.ok3nko.eet.format.PragueTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** E8 (docs/16 kap. 10, docs/24 kap. 6.1): rok v ČR stejnou cestou jako `format`. */
class PragueTimeRokTest {

    private fun rokZFormatu(t: Long) = PragueTime.format(t).take(4).toInt()

    @Test
    fun hraniceRokuVZimnimCase() {
        // 31. 12. 22:59:59 UTC = 23:59:59 SEČ; 23:00:00 UTC = 00:00:00 SEČ následujícího roku
        assertEquals(2026, PragueTime.rok(1_798_757_999))
        assertEquals(2027, PragueTime.rok(1_798_758_000))
        assertEquals(2099, PragueTime.rok(4_102_441_199))
        assertEquals(2100, PragueTime.rok(4_102_441_200))
    }

    @Test
    fun zapornyEpoch() {
        assertEquals(1969, PragueTime.rok(-3_601))
        assertEquals(1970, PragueTime.rok(-3_600))
        assertEquals(1970, PragueTime.rok(0))
    }

    @Test
    fun prechodyLetnihoCasu() {
        for (rok in 2026..2099) {
            for (mesic in listOf(3, 10)) {
                val prechod = PragueTime.lastSunday(rok, mesic) * 86_400 + 3_600
                for (d in -1L..1L) {
                    assertEquals(rok, PragueTime.rok(prechod + d))
                    assertEquals(rokZFormatu(prechod + d), PragueTime.rok(prechod + d))
                }
            }
            // silvestr: poslední sekunda roku a první sekunda dalšího (SEČ)
            val novyRok = PragueTime.daysFromCivil(rok + 1, 1, 1) * 86_400 - 3_600
            assertEquals(rok, PragueTime.rok(novyRok - 1))
            assertEquals(rok + 1, PragueTime.rok(novyRok))
        }
    }

    @Test
    fun shodaSFormatemNaVzorku() {
        var t = -86_400L * 400
        while (t < 4_200_000_000L) {
            assertEquals(rokZFormatu(t), PragueTime.rok(t), "t=$t")
            t += 86_399 * 3 + 7 // posun přes různé hodiny dne
        }
    }
}
