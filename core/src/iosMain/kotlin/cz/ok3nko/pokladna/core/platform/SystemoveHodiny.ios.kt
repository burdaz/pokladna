package cz.ok3nko.pokladna.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.CLOCK_MONOTONIC_RAW
import platform.posix.clock_gettime_nsec_np

/** iOS (fáze „iOS release“): `CLOCK_MONOTONIC_RAW` (ne `CLOCK_UPTIME_RAW`), příznak `false` do ověření. */
@OptIn(ExperimentalForeignApi::class)
actual fun systemoveHodiny(): Hodiny =
    SystemoveHodiny({ (clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW.toUInt()) / NS_NA_MS).toLong() }, false)

private const val NS_NA_MS = 1_000_000UL
