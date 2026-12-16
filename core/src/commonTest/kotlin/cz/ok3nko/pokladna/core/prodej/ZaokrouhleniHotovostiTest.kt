package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.model.Halere
import kotlin.test.Test
import kotlin.test.assertEquals

/** Veřejné zaokrouhlení hotovosti (docs/36 REQ 2): polovina od nuly, symetricky pro prodej a storno. */
class ZaokrouhleniHotovostiTest {
    private fun z(x: Long) = zaokrouhleniHotovosti(Halere(x)).hodnota

    @Test
    fun doplnek() {
        assertEquals(0L, z(0))
        assertEquals(0L, z(1_000))
        assertEquals(-49L, z(1_049))
        assertEquals(50L, z(1_050))
        assertEquals(1L, z(1_099))
        assertEquals(-1L, z(1_001))
        assertEquals(50L, z(1_150))
    }

    @Test
    fun symetrieProStorno() {
        for (x in listOf(1L, 49L, 50L, 51L, 99L, 1_050L, 123_456L)) {
            assertEquals(-z(x), z(-x), "x=$x")
        }
        assertEquals(-50L, z(-1_050))
        assertEquals(49L, z(-1_049))
    }

    @Test
    fun vysledekJeCeleKc() {
        for (x in -300L..300L) {
            val doplnek = z(x)
            assertEquals(0L, (x + doplnek) % 100, "x=$x")
            assertEquals(true, kotlin.math.abs(doplnek) <= 50, "x=$x")
            assertEquals(x + doplnek, zaokrouhlenaHotovost(Halere(x)).hodnota)
        }
    }
}
