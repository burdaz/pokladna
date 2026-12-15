package cz.ok3nko.pokladna.jadro

import kotlin.test.Test
import kotlin.test.assertEquals

class NapovedaCasuTest {
    @Test
    fun celaHodinaKolem60Minut() {
        assertEquals(NapovedaCasu.CeleHodiny(1), NapovedaCasu.z(3_600, 5))
        assertEquals(NapovedaCasu.CeleHodiny(1), NapovedaCasu.z(-3_580, 5))
    }

    @Test
    fun dvanactHodinAmPm() {
        assertEquals(NapovedaCasu.CeleHodiny(12), NapovedaCasu.z(12 * 3_600L + 10, 5))
    }

    @Test
    fun odTriadvacetiHodinDatum() {
        assertEquals(NapovedaCasu.ZkontrolujteDatum, NapovedaCasu.z(23 * 3_600L, 5))
        assertEquals(NapovedaCasu.ZkontrolujteDatum, NapovedaCasu.z(-3 * 86_400L, 5))
    }

    @Test
    fun nepravidelnaOdchylkaBezNapovedy() {
        assertEquals(NapovedaCasu.Zadna, NapovedaCasu.z(14 * 60L, 5))
        assertEquals(NapovedaCasu.Zadna, NapovedaCasu.z(5_400, 5))
        assertEquals(NapovedaCasu.Zadna, NapovedaCasu.z(null, null))
    }
}
