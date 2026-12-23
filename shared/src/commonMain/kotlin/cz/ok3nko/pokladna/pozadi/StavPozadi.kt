package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Může aplikace odesílat tržby na pozadí? (docs/52 kap. 4.3, Q8 A.) iOS: [OMEZENE], je-li vypnutá „Aktualizace na
 * pozadí“ nebo zapnutý úsporný režim. Android: vždy [DOSTUPNE]. Pruh v Prodeji a kartu v Nastavení z toho skládá UI.
 */
internal enum class StavPozadi { DOSTUPNE, OMEZENE }

/** Zdroj [StavPozadi] pro ViewModely (Koin). */
internal interface StavPozadiPlatformy {
    val stav: StateFlow<StavPozadi>
}

/** Android a zkouška: pozadí omezené není (WorkManager), stav se nikdy nemění. */
internal object StavPozadiVzdyDostupne : StavPozadiPlatformy {
    override val stav: StateFlow<StavPozadi> = MutableStateFlow(StavPozadi.DOSTUPNE)
}
