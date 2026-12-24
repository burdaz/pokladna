package cz.ok3nko.pokladna.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.CLOCK_MONOTONIC
import platform.posix.clock_gettime_nsec_np

/** iOS: `CLOCK_MONOTONIC` (docs/52 Q15 A; ne `CLOCK_UPTIME_RAW`), příznak `false` do pilotu. */
@OptIn(ExperimentalForeignApi::class)
actual fun systemoveHodiny(): Hodiny =
    SystemoveHodiny({ (clock_gettime_nsec_np(CLOCK_MONOTONIC.toUInt()) / NS_NA_MS).toLong() }, false)

private const val NS_NA_MS = 1_000_000UL
