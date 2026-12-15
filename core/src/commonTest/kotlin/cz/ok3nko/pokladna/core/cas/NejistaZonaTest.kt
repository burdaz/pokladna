package cz.ok3nko.pokladna.core.cas

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/29 kap. 1.4: `jisteDo300` a `jisteNad600` na hranách, nejistá zóna mezi `casFs` a 2a. */
class NejistaZonaTest {
    @Test
    fun jisteDo300NaHranach() {
        // |o| + n ≤ 300 000
        assertTrue(VypocetCasu.jisteDo300(298_999, 1_000))
        assertTrue(VypocetCasu.jisteDo300(299_000, 1_000)) // 300 000
        assertFalse(VypocetCasu.jisteDo300(299_001, 1_000)) // 300 001
        assertTrue(VypocetCasu.jisteDo300(-299_000, 1_000))
        assertFalse(VypocetCasu.jisteDo300(-299_001, 1_000))
    }

    @Test
    fun jisteNad600NaHranach() {
        // |o| − n > 600 000
        assertFalse(VypocetCasu.jisteNad600(600_999, 1_000)) // 599 999
        assertFalse(VypocetCasu.jisteNad600(601_000, 1_000)) // 600 000
        assertTrue(VypocetCasu.jisteNad600(601_001, 1_000)) // 600 001
        assertTrue(VypocetCasu.jisteNad600(-601_001, 1_000))
    }

    @Test
    fun casFsA2aSeNeprekryvaji() {
        for (o in 0L..700_000L step 997) {
            for (n in listOf(1_000L, 6_000L, 12_000L)) {
                assertFalse(VypocetCasu.jisteDo300(o, n) && VypocetCasu.jisteNad600(o, n), "o=$o n=$n")
            }
        }
    }

    @Test
    fun nejistaZonaNeniNiCasFsNi2a() {
        // |o| = 400 s, n = 1 s: ani ověřeno (≤ 300), ani blokace (> 600)
        assertFalse(VypocetCasu.jisteDo300(400_000, 1_000))
        assertFalse(VypocetCasu.jisteNad600(400_000, 1_000))
    }

    @Test
    fun mezDbVyplyvaZKonstant() {
        // MEZ_DB_S = floor((MEZ_OVERENI_MS − MAX_NEJISTOTA_MS − 500) / 1 000)
        // MAX_NEJISTOTA_MS = MAX_TRVANI_MS / 2 + 1 000
        val maxNejistota = VypocetCasu.MAX_TRVANI_MS / 2 + 1_000
        assertEquals(maxNejistota, VypocetCasu.MAX_NEJISTOTA_MS)
        assertEquals((VypocetCasu.MEZ_OVERENI_MS - maxNejistota - 500) / 1_000, VypocetCasu.MEZ_DB_S)
        assertEquals(287, VypocetCasu.MEZ_DB_S)
        // nejhorší případ labelu: |odchylka_casu_s| = 287 → |o| ≤ 287 500 ms, n ≤ 12 000 → |o| + n ≤ 300 000
        assertTrue(VypocetCasu.MEZ_DB_S * 1_000 + 500 + VypocetCasu.MAX_NEJISTOTA_MS <= VypocetCasu.MEZ_OVERENI_MS)
        // 288 už mez nesplní
        assertTrue(288 * 1_000 + 500 + VypocetCasu.MAX_NEJISTOTA_MS > VypocetCasu.MEZ_OVERENI_MS)
    }
}
