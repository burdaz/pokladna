package cz.ok3nko.pokladna

import android.app.Application
import androidx.work.Configuration
import cz.ok3nko.pokladna.di.startPokladnaDi
import cz.ok3nko.pokladna.pozadi.jeHlavniProces
import cz.ok3nko.pokladna.pozadi.pokladnaWorkConfiguration
import cz.ok3nko.pokladna.pozadi.spustPraciNaPozadi
import cz.ok3nko.pokladna.vyvoj.vyvojoveModuly

/**
 * Start grafu DI jednou za proces (přežije rekreaci Activity) a práce na pozadí (WorkManager se inicializuje na
 * požádání přes [workManagerConfiguration], docs/32 kap. 7.4). Mimo hlavní proces se nic nestartuje.
 */
class PokladnaApplication :
    Application(),
    Configuration.Provider {
    override fun onCreate() {
        super.onCreate()
        if (!jeHlavniProces(getProcessName(), packageName)) return
        // vyvojoveModuly(): debug = náhrady platformních služeb, release = prázdný seznam (jen při Povoleno).
        startPokladnaDi(this, vyvojoveModuly())
        spustPraciNaPozadi(this)
    }

    override val workManagerConfiguration: Configuration
        get() = pokladnaWorkConfiguration(this)
}
