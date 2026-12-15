package cz.ok3nko.pokladna

import android.app.Application
import cz.ok3nko.pokladna.di.startPokladnaDi
import cz.ok3nko.pokladna.vyvoj.vyvojoveModuly

/** Start grafu DI jednou za proces (přežije rekreaci Activity; později i práce na pozadí). */
class PokladnaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // vyvojoveModuly(): debug = náhrady platformních služeb, release = prázdný seznam (jen při Povoleno).
        startPokladnaDi(this, vyvojoveModuly())
    }
}
