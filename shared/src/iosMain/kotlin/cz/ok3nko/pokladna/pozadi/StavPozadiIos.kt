package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSProcessInfoPowerStateDidChangeNotification
import platform.Foundation.lowPowerModeEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationBackgroundRefreshStatusDidChangeNotification
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidFinishLaunchingNotification
import platform.UIKit.UIBackgroundRefreshStatus

/** Zdroj omezení práce na pozadí (v testech náhrada). */
internal interface ZdrojOmezeniPozadi {
    /** Čte se na hlavním vlákně. */
    fun omezeno(): Boolean

    /** Zavolá [zmena] při každé změně nastavení; vrací funkci pro odhlášení. */
    fun pozoruj(zmena: () -> Unit): () -> Unit
}

/**
 * `backgroundRefreshStatus != Available` (vypnutá „Aktualizace na pozadí“, omezení) nebo úsporný režim.
 *
 * `startPokladnaDi()` běží v `iOSApp.init()` dřív, než `UIApplicationMain` vytvoří `UIApplication`:
 * `sharedApplication` je tam `nil` a zpráva na `nil` vrací 0 = `Restricted` (ověřeno na simulátoru, iOS 27.2) –
 * dřív z toho vzniklo trvalé falešné `OMEZENE`. Bez aplikace je proto stav obnovy neznámý (nebere se jako omezení)
 * a přepočítá se po `didFinishLaunching` a při každém `didBecomeActive`.
 */
internal object UIKitOmezeniPozadi : ZdrojOmezeniPozadi {
    override fun omezeno(): Boolean = NSProcessInfo.processInfo.lowPowerModeEnabled || obnovaNaPozadiVypnuta()

    private fun obnovaNaPozadiVypnuta(): Boolean =
        stavObnovy()?.let { it != UIBackgroundRefreshStatus.UIBackgroundRefreshStatusAvailable } ?: false

    /**
     * `backgroundRefreshStatus`, nebo `null`, dokud `UIApplication` neexistuje (i testovací proces bez aplikace).
     * Výjimka (budoucí hodnota mimo enum cinteropu, kontrola nenulovosti v novějším Kotlin/Native) = také `null`:
     * volá se i z obsluhy oznámení, kde by nezachycená výjimka ukončila proces.
     */
    fun stavObnovy(): UIBackgroundRefreshStatus? = try {
        aplikace()?.backgroundRefreshStatus
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        null
    }

    /** Surové hodnoty pro ladicí Diagnostiku (docs/52 kap. 4.3). */
    fun popisProDiagnostiku(): String =
        "backgroundRefreshStatus=${stavObnovy()?.name ?: "neznámý (bez UIApplication)"}, " +
            "lowPowerModeEnabled=${NSProcessInfo.processInfo.lowPowerModeEnabled}"

    // Hlavička slibuje nenulovou hodnotu, před UIApplicationMain je ale nil: návratový typ s `?` vynutí skutečnou
    // kontrolu u volajícího (bez ní by se zpráva poslala na nil).
    private fun aplikace(): UIApplication? = UIApplication.sharedApplication

    override fun pozoruj(zmena: () -> Unit): () -> Unit {
        val odhlaseni = listOf(
            pozorujOznameni(UIApplicationBackgroundRefreshStatusDidChangeNotification, zmena),
            pozorujOznameni(NSProcessInfoPowerStateDidChangeNotification, zmena),
            // první platné čtení (i při spuštění na pozadí kvůli BGTask) a pojistka po návratu do popředí
            pozorujOznameni(UIApplicationDidFinishLaunchingNotification, zmena),
            pozorujOznameni(UIApplicationDidBecomeActiveNotification, zmena),
        )
        return { odhlaseni.forEach { it() } }
    }
}

/**
 * [StavPozadi] na iOS (docs/52 kap. 4.3, Q8 A): `OMEZENE`, když iOS nebude spouštět úlohy na pozadí. Přepočet na
 * hlavním vlákně při změně nastavení, po spuštění a po aktivaci aplikace (viz [UIKitOmezeniPozadi]).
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
