package cz.ok3nko.pokladna.prostredi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Skutečný iOS adaptér v testovací binárce simulátoru (docs/27 kap. 4.2): binárka je ladicí a ID testovacího
 * bundlu není ID aplikace → Zablokovano (P3 nebo P4). Skutečné `bundleIdentifier` vypíše test do výstupu.
 */
class VstupyPojistkyIosTest {

    @Test
    fun testovaciBinarkaJeLadiciAZablokovana() {
        val vstupy = vstupyPojistky()
        println("VstupyPojistkyIosTest: ladiciBinarka=${vstupy.ladiciBinarka} bundleIdentifier=${vstupy.idAplikace}")
        assertEquals(true, vstupy.ladiciBinarka)
        val stav = assertIs<StavStartu.Zablokovano>(OvereneProstredi.vyhodnot(vstupy))
        assertTrue(stav.duvod == DuvodBlokace.ID_NEZJISTENO || stav.duvod == DuvodBlokace.CIZI_ID, "${stav.duvod}")
    }
}
