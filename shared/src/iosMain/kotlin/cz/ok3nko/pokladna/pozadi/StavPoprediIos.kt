package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stav popředí na iOS (docs/52 kap. 4.3, O9). Začíná `(false, false)`: **nečte `applicationState`** při startu procesu,
 * protože proces spuštěný na pozadí (BGTask, oznámení) by se jinak vyhodnotil jako popředí a `PlanovacPopredi` by
 * zavolal `prvniPopredi`. Viditelnost mění jen dvě události hlavního vlákna (docs/52 kap. 4.3):
 * - `didBecomeActive` → `(true, protectedDataAvailable)`;
 * - `didEnterBackground` → `(false, false)`.
 *
 * `willResignActive` (Ovládací centrum, hovor, systémový dialog) popředí **nemění** (O8): aplikace zůstává vidět
 * a návrat z něj není návrat do popředí. Displej při něm vypíná jen `DrzakDispleje` přes [AktivitaAplikaceIos].
 */
internal class StavPoprediIos(zdroj: ZdrojStavuAplikace = UIKitStavAplikace) :
    StavPopredi,
    PosluchacAplikace {
    private val hodnota = MutableStateFlow(Popredi(viditelne = false, odemceno = false))
    override val stav: StateFlow<Popredi> = hodnota.asStateFlow()

    init {
        zdroj.pripoj(this)
    }

    override fun poAktivaci(chranenaData: Boolean) {
        hodnota.value = Popredi(viditelne = true, odemceno = chranenaData)
    }

    override fun poOdchoduNaPozadi() {
        hodnota.value = Popredi(viditelne = false, odemceno = false)
    }
}
