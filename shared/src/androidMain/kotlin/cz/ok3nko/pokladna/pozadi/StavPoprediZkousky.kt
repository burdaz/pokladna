package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stav popředí zkušebního procesu (docs/45 kap. 3.2): `ProcessLifecycleOwner` se ve zkušebním procesu nepoužívá,
 * proto stav nastavuje `ZkusebniActivity` (`onStart`/`onStop`) přes `ZkusebniProces`.
 */
internal object StavPoprediZkousky : StavPopredi {
    private val aktualni = MutableStateFlow(Popredi(viditelne = false, odemceno = false))

    override val stav: StateFlow<Popredi> = aktualni.asStateFlow()

    fun nastav(viditelne: Boolean, odemceno: Boolean) {
        aktualni.value = Popredi(viditelne = viditelne, odemceno = odemceno)
    }
}
