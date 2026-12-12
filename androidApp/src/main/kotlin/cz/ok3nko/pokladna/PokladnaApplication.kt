package cz.ok3nko.pokladna

import android.app.Application
import cz.ok3nko.pokladna.di.startPokladnaDi

/** Start grafu DI jednou za proces (přežije rekreaci Activity; později i práce na pozadí). */
class PokladnaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startPokladnaDi(this)
    }
}
