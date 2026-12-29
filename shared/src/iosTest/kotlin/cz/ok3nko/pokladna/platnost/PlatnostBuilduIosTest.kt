package cz.ok3nko.pokladna.platnost

import cz.ok3nko.pokladna.prostredi.InstalaceIos
import cz.ok3nko.pokladna.prostredi.PlatnostBuildu
import cz.ok3nko.pokladna.prostredi.jeTestFlight
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSNumber
import platform.Foundation.numberWithBool
import platform.Foundation.numberWithDouble
import platform.Foundation.numberWithLongLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Platnost buildu z TestFlightu na iOS (docs/54 kap. 5.4, Q6 A, F10). */
class PlatnostBuilduIosTest {
    // --- sestavenoZHodnoty ---

    @Test
    fun celeKladneCisloSePrijme() {
        assertEquals(1_800_000_000L, sestavenoZHodnoty(NSNumber.numberWithLongLong(1_800_000_000L)))
    }

    @Test
    fun jinakNull() {
        assertNull(sestavenoZHodnoty(null))
        assertNull(sestavenoZHodnoty("1800000000"))
        assertNull(sestavenoZHodnoty(NSNumber.numberWithLongLong(0)))
        assertNull(sestavenoZHodnoty(NSNumber.numberWithLongLong(-5)))
        assertNull(sestavenoZHodnoty(NSNumber.numberWithDouble(Double.NaN)))
        assertNull(sestavenoZHodnoty(NSNumber.numberWithDouble(1.8e9)))
        assertNull(sestavenoZHodnoty(NSNumber.numberWithBool(true)))
        assertNull(sestavenoZHodnoty(Any()))
    }

    // --- jeTestFlight ---

    @Test
    fun testFlightJenObchodASandboxReceipt() {
        assertTrue(jeTestFlight(InstalaceIos.OBCHOD, "sandboxReceipt"))
        assertFalse(jeTestFlight(InstalaceIos.OBCHOD, "receipt"))
        assertFalse(jeTestFlight(InstalaceIos.OBCHOD, null))
        assertFalse(jeTestFlight(InstalaceIos.VYVOJOVA, "sandboxReceipt"))
        assertFalse(jeTestFlight(InstalaceIos.SIMULATOR, "sandboxReceipt"))
        assertFalse(jeTestFlight(InstalaceIos.MAC, "sandboxReceipt"))
        assertFalse(jeTestFlight(InstalaceIos.NEZJISTENO, "sandboxReceipt"))
    }

    // --- zjistiPlatnostBuildu ---

    @Test
    fun platnostJenVTestFlightuSKlicem() {
        val tf = zjistiPlatnostBuildu(InstalaceIos.OBCHOD, { "sandboxReceipt" }, { NSNumber.numberWithLongLong(1000L) })
        assertEquals(PlatnostBuildu.zSestaveni(1000L), tf)
        assertNull(zjistiPlatnostBuildu(InstalaceIos.OBCHOD, { "receipt" }, { NSNumber.numberWithLongLong(1000L) }))
        assertNull(zjistiPlatnostBuildu(InstalaceIos.OBCHOD, { "sandboxReceipt" }, { null }))
        assertNull(zjistiPlatnostBuildu(InstalaceIos.OBCHOD, { error("x") }, { NSNumber.numberWithLongLong(1L) }))
    }

    // --- naplanujOznameniBuildu ---

    private class FakeCentrum : CentrumOznameniBuildu {
        val udalosti = mutableListOf<String>()
        val pridano = mutableListOf<Triple<String, String, Long>>()

        override fun odeberCekajici(ids: List<String>) {
            udalosti += "odeber ${ids.joinToString(",")}"
        }

        override fun pridej(id: String, titulek: String, text: String, zaS: Long) {
            udalosti += "pridej $id"
            pridano += Triple(id, text, zaS)
        }
    }

    private val konec = 1_800_000_000L
    private val texty: suspend (Long) -> Pair<String, String> = { "T" to "X$it" }

    @Test
    fun odebereTriIdAPridaJenBudouci() = runTest {
        val c = FakeCentrum()
        naplanujOznameniBuildu(PlatnostBuildu(konec), konec - 30 * 3600, c, texty)
        assertEquals("odeber pokladna-build-48,pokladna-build-24,pokladna-build-2", c.udalosti.first())
        assertEquals(
            listOf("pokladna-build-24" to 6 * 3600L, "pokladna-build-2" to 28 * 3600L),
            c.pridano.map { it.first to it.third },
        )
        assertEquals(3, c.udalosti.size)
    }

    @Test
    fun vsechnyTriKdyzJeDostCasu() = runTest {
        val c = FakeCentrum()
        naplanujOznameniBuildu(PlatnostBuildu(konec), konec - 100 * 3600, c, texty)
        assertEquals(listOf("pokladna-build-48", "pokladna-build-24", "pokladna-build-2"), c.pridano.map { it.first })
        assertEquals("X$konec", c.pridano.first().second)
    }

    @Test
    fun mimoTestFlightJenOdebere() = runTest {
        val c = FakeCentrum()
        naplanujOznameniBuildu(null, konec, c, texty)
        assertEquals(listOf("odeber pokladna-build-48,pokladna-build-24,pokladna-build-2"), c.udalosti)
    }

    @Test
    fun poKonciJenOdebere() = runTest {
        val c = FakeCentrum()
        naplanujOznameniBuildu(PlatnostBuildu(konec), konec + 1, c, texty)
        assertEquals(1, c.udalosti.size)
        assertTrue(c.pridano.isEmpty())
    }

    @Test
    fun idJsouStabilniAKonzistentni() {
        assertEquals(listOf(48, 24, 2).map(::idOznameniBuildu), ID_OZNAMENI_BUILDU)
    }
}
