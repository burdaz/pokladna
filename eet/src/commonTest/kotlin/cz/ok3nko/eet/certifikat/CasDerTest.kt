package cz.ok3nko.eet.certifikat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `CasDer.utc` (docs/31 kap. 2.1): kalendář, rozsahy, přestupné roky. */
class CasDerTest {

    @Test
    fun platne() {
        assertEquals(0L, CasDer.utc(1970, 1, 1, 0, 0, 0))
        assertEquals(1_778_665_223L, CasDer.utc(2026, 5, 13, 9, 40, 23)) // notBefore PG leaf CZ00000019
        assertEquals(951_782_400L, CasDer.utc(2000, 2, 29, 0, 0, 0)) // 2000 je přestupný (÷ 400)
        assertEquals(-2_208_988_800L, CasDer.utc(1900, 1, 1, 0, 0, 0))
        assertEquals(253_402_300_799L, CasDer.utc(9999, 12, 31, 23, 59, 59))
        assertEquals(2_524_607_999L, CasDer.utc(2049, 12, 31, 23, 59, 59))
    }

    @Test
    fun neplatne() {
        assertNull(CasDer.utc(1900, 2, 29, 0, 0, 0)) // 1900 není přestupný
        assertNull(CasDer.utc(2100, 2, 29, 0, 0, 0))
        assertNull(CasDer.utc(2027, 2, 29, 0, 0, 0))
        assertNull(CasDer.utc(2026, 4, 31, 0, 0, 0))
        assertNull(CasDer.utc(2026, 0, 1, 0, 0, 0))
        assertNull(CasDer.utc(2026, 13, 1, 0, 0, 0))
        assertNull(CasDer.utc(2026, 1, 0, 0, 0, 0))
        assertNull(CasDer.utc(2026, 1, 32, 0, 0, 0))
        assertNull(CasDer.utc(2026, 1, 1, 24, 0, 0))
        assertNull(CasDer.utc(2026, 1, 1, 0, 60, 0))
        assertNull(CasDer.utc(2026, 1, 1, 0, 0, 60)) // přestupná sekunda se nepřijímá
        assertNull(CasDer.utc(2026, 1, 1, -1, 0, 0))
        assertNull(CasDer.utc(0, 1, 1, 0, 0, 0))
        assertNull(CasDer.utc(10_000, 1, 1, 0, 0, 0))
    }
}
