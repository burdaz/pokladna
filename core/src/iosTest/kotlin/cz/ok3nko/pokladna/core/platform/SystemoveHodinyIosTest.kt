@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.usleep
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `systemoveHodiny()` na iOS (docs/52 kap. 8, Q15 A): `CLOCK_MONOTONIC` v milisekundách. */
class SystemoveHodinyIosTest {
    @Test
    fun monotonniCasJeKladnyANeklesa() {
        val h = systemoveHodiny()
        val prvni = h.monotonicMs()
        assertTrue(prvni > 0, "$prvni")
        assertTrue(h.monotonicMs() >= prvni)
    }

    @Test
    fun poKratkemSpankuVlaknaPoposkocivMilisekundach() {
        val h = systemoveHodiny()
        val pred = h.monotonicMs()
        usleep(SPANEK_US.toUInt())
        val rozdil = h.monotonicMs() - pred
        // horní mez s rezervou na vytížený stroj; vylučuje mikrosekundy i nanosekundy
        assertTrue(rozdil in SPANEK_US / 1000 - 1..STROP_MS, "rozdíl $rozdil ms")
    }

    @Test
    fun priznakSpankuJeFalse() {
        assertFalse(systemoveHodiny().monotonicVcetneSpanku)
    }

    private companion object {
        const val SPANEK_US = 50_000L
        const val STROP_MS = 10_000L
    }
}
