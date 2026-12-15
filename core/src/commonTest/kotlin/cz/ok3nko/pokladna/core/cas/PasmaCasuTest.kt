package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.pokladna.core.cas.PasmoCasu.KRITICKE
import cz.ok3nko.pokladna.core.cas.PasmoCasu.NEOVERENO
import cz.ok3nko.pokladna.core.cas.PasmoCasu.OK
import cz.ok3nko.pokladna.core.cas.PasmoCasu.VAROVANI
import kotlin.test.Test
import kotlin.test.assertEquals

/** docs/29 kap. 3.1: celá tabulka přechodů pásem (jeden stav hystereze) podle dolní meze `max(0, |o| − n)`. */
class PasmaCasuTest {
    /** Odchylka tak, aby dolní mez byla přesně [m] ms (nejistota 1 000 ms). */
    private fun pasmo(m: Long, z: PasmoCasu, znamenko: Int = 1) = VypocetCasu.pasmo(znamenko * (m + 1_000), 1_000, z)

    @Test
    fun zNeovereneho() {
        assertEquals(OK, pasmo(0, NEOVERENO))
        assertEquals(OK, pasmo(120_000, NEOVERENO))
        assertEquals(VAROVANI, pasmo(120_001, NEOVERENO))
        assertEquals(VAROVANI, pasmo(600_000, NEOVERENO))
        assertEquals(KRITICKE, pasmo(600_001, NEOVERENO))
    }

    @Test
    fun zOk() {
        assertEquals(OK, pasmo(120_000, OK))
        assertEquals(VAROVANI, pasmo(120_001, OK))
        assertEquals(VAROVANI, pasmo(600_000, OK))
        assertEquals(KRITICKE, pasmo(600_001, OK))
    }

    @Test
    fun zVarovaniSHysterezi() {
        assertEquals(OK, pasmo(90_000, VAROVANI))
        assertEquals(VAROVANI, pasmo(90_001, VAROVANI))
        assertEquals(VAROVANI, pasmo(120_000, VAROVANI)) // v pásmu hystereze zůstává
        assertEquals(VAROVANI, pasmo(600_000, VAROVANI))
        assertEquals(KRITICKE, pasmo(600_001, VAROVANI))
    }

    @Test
    fun zKritickeBezHystereze() {
        assertEquals(KRITICKE, pasmo(600_001, KRITICKE))
        // hranice 2a a pásma se nesmí rozcházet: 600 000 už není KRITICKE
        assertEquals(VAROVANI, pasmo(600_000, KRITICKE))
        assertEquals(VAROVANI, pasmo(90_001, KRITICKE))
        assertEquals(OK, pasmo(90_000, KRITICKE))
        assertEquals(OK, pasmo(0, KRITICKE))
    }

    @Test
    fun znamenkoNehraje() {
        for (z in PasmoCasu.entries) {
            for (m in listOf(0L, 90_000L, 90_001L, 120_000L, 120_001L, 600_000L, 600_001L)) {
                assertEquals(pasmo(m, z), pasmo(m, z, znamenko = -1), "z=$z m=$m")
            }
        }
    }

    @Test
    fun nejistotaSnizujeDolniMez() {
        // |o| = 130 s, n = 12 s → m = 118 s → OK; n = 5 s → m = 125 s → VAROVANI
        assertEquals(OK, VypocetCasu.pasmo(130_000, 12_000, NEOVERENO))
        assertEquals(VAROVANI, VypocetCasu.pasmo(130_000, 5_000, NEOVERENO))
        assertEquals(0, VypocetCasu.dolniMez(500, 1_000))
    }
}
