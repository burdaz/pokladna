package cz.ok3nko.pokladna.vyvoj

import android.os.SystemClock
import cz.ok3nko.pokladna.core.platform.Hodiny

/**
 * VÝVOJOVÉ [Hodiny] (docs/32 kap. 8a.2): `ted` = systémový čas, `monotonicMs` = `elapsedRealtime`. Kontraktní test
 * spánku neprošel, proto [monotonicVcetneSpanku] = `false` (core z kotvy neextrapoluje, `StavCasu.zivy = false`).
 */
class VyvojoveHodiny : Hodiny {
    override fun ted(): Long = System.currentTimeMillis() / MS_NA_S

    private companion object {
        const val MS_NA_S = 1000L
    }

    override fun monotonicMs(): Long = SystemClock.elapsedRealtime()

    override val monotonicVcetneSpanku: Boolean = false
}
