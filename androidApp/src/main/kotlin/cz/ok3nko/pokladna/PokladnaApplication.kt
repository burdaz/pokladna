package cz.ok3nko.pokladna

import android.app.Application
import androidx.work.Configuration
import cz.ok3nko.pokladna.di.startPokladnaDi
import cz.ok3nko.pokladna.pozadi.pokladnaWorkConfiguration
import cz.ok3nko.pokladna.pozadi.spustPraciNaPozadi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.vyvoj.vyvojoveModuly
import cz.ok3nko.pokladna.zkouska.ZkusebniProces

/**
 * Start grafu DI jednou za proces (přežije rekreaci Activity) a práce na pozadí (WorkManager se inicializuje na
 * požádání přes [workManagerConfiguration], docs/32 kap. 7.4). Hlavní proces spustí graf vývoje/ostrého provozu,
 * proces `:zkouska` zkušební graf bez práce na pozadí (docs/45 kap. 3.1); v jiném procesu se nic nestartuje.
 */
class PokladnaApplication :
    Application(),
    Configuration.Provider {
    override fun onCreate() {
        super.onCreate()
        // vyvojoveModuly(): debug = náhrady platformních služeb, release = prázdný seznam (jen při Povoleno).
        val stav = startPokladnaDi(this, vyvojoveModuly()) ?: return
        // práce na pozadí jen v hlavním procesu; zkouška ji nemá (zkušební proces neodesílá)
        if (stav is StavStartu.Povoleno && !ZkusebniProces.jeZkusebniProces()) spustPraciNaPozadi(this)
    }

    override val workManagerConfiguration: Configuration
        get() = pokladnaWorkConfiguration(this)
}
