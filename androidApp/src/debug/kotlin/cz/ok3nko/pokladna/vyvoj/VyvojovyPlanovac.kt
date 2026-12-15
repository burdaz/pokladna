package cz.ok3nko.pokladna.vyvoj

import android.util.Log
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import kotlin.time.Duration

/** VÝVOJOVÝ [PlanovacOdesilani] (docs/32 kap. 8a.2): nic neplánuje, jen zapíše do logu (bez citlivých dat). */
class VyvojovyPlanovac : PlanovacOdesilani {
    override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) {
        Log.d(TAG, "naplanuj ${prostredi.name} (no-op)")
    }

    override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) {
        Log.d(TAG, "naplanujUpozorneni ${prostredi.name} (no-op)")
    }

    override fun zrusUpozorneni(prostredi: EetEnvironment) {
        Log.d(TAG, "zrusUpozorneni ${prostredi.name} (no-op)")
    }

    private companion object {
        const val TAG = "VyvojPlanovac"
    }
}
