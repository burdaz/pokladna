@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.CLOCK_MONOTONIC_RAW
import platform.posix.clock_gettime_nsec_np
import platform.posix.usleep
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `systemoveHodiny()` na iOS (docs/52 kap. 8, Q15): `CLOCK_MONOTONIC_RAW` v milisekundách. */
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

    /** Od `CLOCK_UPTIME_RAW` se liší o dobu spánku od startu; záměnu odhalí jen stroj, který už spal. */
    @Test
    fun ctouSeHodinyZahrnujiciSpanek() {
        val h = systemoveHodiny()
        val pred = clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW.toUInt()) / NS_NA_MS
        val mono = h.monotonicMs()
        val po = clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW.toUInt()) / NS_NA_MS
        assertTrue(mono in pred.toLong()..po.toLong(), "$mono mimo $pred..$po")
    }

    @Test
    fun priznakSpankuJeFalse() {
        assertFalse(systemoveHodiny().monotonicVcetneSpanku)
    }

    private companion object {
        const val SPANEK_US = 50_000L
        const val STROP_MS = 10_000L
        const val NS_NA_MS = 1_000_000UL
    }
}
