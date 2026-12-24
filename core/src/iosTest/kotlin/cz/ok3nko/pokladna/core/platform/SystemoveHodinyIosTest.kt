@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.CLOCK_MONOTONIC
import platform.posix.clock_gettime_nsec_np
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

    /** Záměna za `CLOCK_REALTIME` nebo `CLOCK_UPTIME_RAW`; druhou odhalí jen stroj, který od startu spal. */
    @Test
    fun zdrojJeClockMonotonic() {
        val primo = (clock_gettime_nsec_np(CLOCK_MONOTONIC.toUInt()) / 1_000_000UL).toLong()
        val rozdil = systemoveHodiny().monotonicMs() - primo
        assertTrue(rozdil in 0..1_000, "rozdíl $rozdil ms")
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
