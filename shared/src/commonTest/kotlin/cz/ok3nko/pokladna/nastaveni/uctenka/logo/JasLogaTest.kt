package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import kotlin.test.Test
import kotlin.test.assertEquals

class JasLogaTest {
    @Test
    fun jasRec709NadBilou() {
        assertEquals(0, jasNadBilou(0, 0, 0))
        assertEquals(255, jasNadBilou(255, 255, 255))
        assertEquals(255, jasNadBilou(0, 0, 0, 0))
        assertEquals(54, jasNadBilou(255, 0, 0))
        assertEquals(182, jasNadBilou(0, 255, 0))
        assertEquals(18, jasNadBilou(0, 0, 255))
    }

    @Test
    fun polopruhlednaCernaJeSedaNadBilou() {
        assertEquals(127, jasNadBilou(0, 0, 0, 128))
    }
}
