package cz.ok3nko.pokladna.prostredi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlatnostBuilduTest {
    private val sestaveno = 1_800_000_000L
    private val platnost = PlatnostBuildu.zSestaveni(sestaveno)
    private val konec = sestaveno + 90 * 86_400L

    @Test
    fun konecJeSestavenoPlus90Dni() {
        assertEquals(konec, platnost.konecS)
    }

    @Test
    fun pruhPresneSedmDniPredKoncem() {
        assertTrue(platnost.maSePruh(konec - PRUH_PRED_KONCEM_S))
    }

    @Test
    fun pruhOSekunduDrivNe() {
        assertFalse(platnost.maSePruh(konec - PRUH_PRED_KONCEM_S - 1))
    }

    @Test
    fun pruhZustavaPoKonci() {
        assertTrue(platnost.maSePruh(konec))
        assertTrue(platnost.maSePruh(konec + 100 * 86_400L))
    }

    @Test
    fun poKonciHranice() {
        assertFalse(platnost.jePoKonci(konec - 1))
        assertTrue(platnost.jePoKonci(konec))
    }

    @Test
    fun vsechnyTriTerminy() {
        val t = platnost.terminyOznameni(sestaveno)
        assertEquals(listOf(48, 24, 2), t.map { it.hodinPredKoncem })
        assertEquals(listOf(konec - 48 * 3600, konec - 24 * 3600, konec - 2 * 3600), t.map { it.terminS })
    }

    @Test
    fun jenCastTerminuVBudoucnosti() {
        val t = platnost.terminyOznameni(konec - 30 * 3600)
        assertEquals(listOf(24, 2), t.map { it.hodinPredKoncem })
    }

    @Test
    fun terminPresneTedNeniVBudoucnosti() {
        val t = platnost.terminyOznameni(konec - 24 * 3600)
        assertEquals(listOf(2), t.map { it.hodinPredKoncem })
    }

    @Test
    fun zadnyTerminPoPosledniHodineAPoKonci() {
        assertEquals(emptyList(), platnost.terminyOznameni(konec - 2 * 3600))
        assertEquals(emptyList(), platnost.terminyOznameni(konec + 1))
    }
}
