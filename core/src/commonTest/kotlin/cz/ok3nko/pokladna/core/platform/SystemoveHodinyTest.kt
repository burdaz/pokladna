package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.epochSecondsNow
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * docs/32 kap. 4.1 na každé platformě (JVM, iOS simulátor, Android): `systemoveHodiny()` – `ted` je týž zdroj jako
 * `dat_odesl` (`epochSecondsNow`), `monotonicMs` neklesá a příznak spánku je do pilotu všude `false` (Q5 B).
 */
class SystemoveHodinyTest {
    @Test
    fun tedJeEpochSecondsNow() {
        val h = systemoveHodiny()
        val pred = epochSecondsNow()
        val t = h.ted()
        val po = epochSecondsNow()
        assertTrue(t in pred..po, "ted() $t mimo [$pred, $po]")
        assertTrue(t > ROK_2026, "epoch sekundy, ne milisekundy ani nula: $t")
        assertTrue(t < ROK_2100, "epoch sekundy, ne milisekundy: $t")
    }

    @Test
    fun monotonicMsNeklesa() {
        val h = systemoveHodiny()
        var predchozi = h.monotonicMs()
        repeat(10_000) {
            val ted = h.monotonicMs()
            assertTrue(ted >= predchozi, "monotonicMs kleslo: $predchozi → $ted")
            predchozi = ted
        }
    }

    @Test
    fun priznakSpankuJeDoPilotuFalse() {
        assertFalse(systemoveHodiny().monotonicVcetneSpanku)
    }

    private companion object {
        const val ROK_2026 = 1_767_222_000L
        const val ROK_2100 = 4_102_441_200L
    }
}
