package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSProcessInfoPowerStateDidChangeNotification
import platform.Foundation.lowPowerModeEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationBackgroundRefreshStatusDidChangeNotification
import platform.UIKit.UIBackgroundRefreshStatus

/** Zdroj omezení práce na pozadí (v testech náhrada). */
internal interface ZdrojOmezeniPozadi {
    /** Čte se na hlavním vlákně. */
    fun omezeno(): Boolean

    /** Zavolá [zmena] při každé změně nastavení; vrací funkci pro odhlášení. */
    fun pozoruj(zmena: () -> Unit): () -> Unit
}

/** `backgroundRefreshStatus != Available` (vypnutá „Aktualizace na pozadí“, omezení) nebo úsporný režim. */
internal object UIKitOmezeniPozadi : ZdrojOmezeniPozadi {
    // Bez `UIApplication` (testovací proces bez aplikace) se omezení nezjistí: bere se jako nepotvrzené.
    override fun omezeno(): Boolean = NSProcessInfo.processInfo.lowPowerModeEnabled || obnovaNaPozadiVypnuta()

    private fun obnovaNaPozadiVypnuta(): Boolean = try {
        val dostupna = UIBackgroundRefreshStatus.UIBackgroundRefreshStatusAvailable
        UIApplication.sharedApplication.backgroundRefreshStatus != dostupna
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        false
    }

    override fun pozoruj(zmena: () -> Unit): () -> Unit {
        val odhlaseni = listOf(
            pozorujOznameni(UIApplicationBackgroundRefreshStatusDidChangeNotification, zmena),
            pozorujOznameni(NSProcessInfoPowerStateDidChangeNotification, zmena),
        )
        return { odhlaseni.forEach { it() } }
    }
}

/**
 * [StavPozadi] na iOS (docs/52 kap. 4.3, Q8 A): `OMEZENE`, když iOS nebude spouštět úlohy na pozadí. Změny
 * přicházejí na hlavním vlákně (`UIApplicationBackgroundRefreshStatusDidChange`, `NSProcessInfoPowerStateDidChange`).
 * Instanci vytváří `platformaPozadi()` v `startPokladnaDi()` na hlavním vlákně.
 */
internal class StavPozadiIos(private val zdroj: ZdrojOmezeniPozadi = UIKitOmezeniPozadi) : StavPozadiPlatformy {
    private val hodnota = MutableStateFlow(urci())
    override val stav: StateFlow<StavPozadi> = hodnota.asStateFlow()

    init {
        zdroj.pozoruj { hodnota.value = urci() }
    }

    private fun urci(): StavPozadi = if (zdroj.omezeno()) StavPozadi.OMEZENE else StavPozadi.DOSTUPNE
}
