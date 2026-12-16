package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.epochSecondsNow

/**
 * Systémové [Hodiny] (docs/32 kap. 4.1): [ted] = `epochSecondsNow()` (stejný zdroj jako `dat_odesl`, docs/28 DOH-8),
 * [monotonicMs] = platformní monotónní zdroj ([mono]). [monotonicVcetneSpanku] je pevná hodnota platformy; do pilotu
 * je `false` všude (docs/32 Q5 B, docs/29 kap. 2.3).
 */
class SystemoveHodiny internal constructor(private val mono: () -> Long, override val monotonicVcetneSpanku: Boolean) :
    Hodiny {
    override fun ted(): Long = epochSecondsNow()

    override fun monotonicMs(): Long = mono()
}

/** Hodiny platformy: Android `elapsedRealtime`, iOS `CLOCK_MONOTONIC_RAW`, JVM `nanoTime` (jen testy). */
expect fun systemoveHodiny(): Hodiny
