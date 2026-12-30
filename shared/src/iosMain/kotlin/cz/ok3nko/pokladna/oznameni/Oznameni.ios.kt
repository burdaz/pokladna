package cz.ok3nko.pokladna.oznameni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import org.koin.compose.getKoin
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatus
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter

/**
 * Oznámení na iPhonu (docs/52 kap. 4.6): žádost o oprávnění (`requestAuthorization`), stav (`getNotificationSettings`)
 * a otevření nastavení aplikace. Stav se čte asynchronně a drží se v paměti: do prvního přečtení platí `ZAPNUTA`
 * (pruh „Oznámení jsou vypnutá“ nesmí problesknout), po každém návratu na obrazovku se obnoví.
 */
@Composable
internal actual fun rememberOznameni(): OznameniStav {
    // Oznámení evidence (R7, připomínka i „lhůta končí“) jsou jen PRODUKCE: v ladicí verzi (playground) a ve zkoušce
    // UI nic neukazuje a systém o oprávnění nežádá.
    // Koin z kompozice, ne globální: ve zkoušce vedle ostrého grafu platí platforma zkoušky (docs/56 kap. 3.3)
    val koin = getKoin()
    val posila = remember(koin) {
        koin.getOrNull<PlatformaPozadi>()?.produkcePovolena == true &&
            koin.getOrNull<RelacePokladny>()?.prostredi == EetEnvironment.PRODUKCE
    }
    val poPovoleni = remember(koin) { koin.getOrNull<PoPovoleniOznameni>() }
    return if (posila) rememberOznameniIos(poPovoleni) else remember { OznameniStav(NepodporovanaOznameni) }
}

/**
 * Co zadat znovu, když obsluha oznámení povolí (docs/54 kap. 5.5): konec platnosti buildu se plánuje jen při startu
 * a bez oprávnění ho systém zahodil. Termíny evidence obnoví odchod z aplikace (`PlanovacBgTask.priOdchodu`).
 */
internal fun interface PoPovoleniOznameni {
    fun povoleno()
}

/**
 * Pozná přechod vypnuto → zapnuto; první přečtený stav není změna. Žije s obrazovkou, která stav ukazuje: povolení
 * v Nastavení iPhonu s návratem jinam zachytí až další start procesu.
 */
internal class ZmenaPovoleni(private val poPovoleni: PoPovoleniOznameni?) {
    private var predchozi: StavOznameni? = null

    fun precteno(stav: StavOznameni) {
        val drive = predchozi
        predchozi = stav
        if (drive != null && drive != StavOznameni.ZAPNUTA && stav == StavOznameni.ZAPNUTA) poPovoleni?.povoleno()
    }
}

@Composable
private fun rememberOznameniIos(poPovoleni: PoPovoleniOznameni?): OznameniStav {
    val platforma = remember(poPovoleni) { OznameniIos(ZmenaPovoleni(poPovoleni)) }
    val oznameni = remember(platforma) { OznameniStav(platforma) }
    platforma.poObnoveni = { oznameni.obnov() }
    platforma.poZadosti = { oznameni.poZadosti() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { platforma.nactiStav() }
    return oznameni
}

private object NepodporovanaOznameni : OznameniPlatformy {
    override fun stav(): StavOznameni = StavOznameni.NEPODPOROVANO

    override fun zadej() = Unit

    override fun otevriNastaveni(): Boolean = false
}

private class OznameniIos(private val zmena: ZmenaPovoleni) : OznameniPlatformy {
    override val jenCekajiciTrzby: Boolean = true
    private var posledni: StavOznameni = StavOznameni.ZAPNUTA
    var poObnoveni: () -> Unit = {}
    var poZadosti: () -> Unit = {}

    override fun stav(): StavOznameni = posledni

    /** Přečte stav v systému a na hlavním vlákně ho předá UI ([ukonceni] běží po obnovení stavu). */
    fun nactiStav(ukonceni: () -> Unit = poObnoveni) {
        UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { nastaveni ->
            val novy = nastaveni?.let { stavZAutorizace(it.authorizationStatus) } ?: StavOznameni.VYPNUTA_V_TELEFONU
            NSOperationQueue.mainQueue.addOperationWithBlock {
                posledni = novy
                zmena.precteno(novy)
                ukonceni()
            }
        }
    }

    override fun zadej() {
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
        ) { _, _ -> nactiStav(poZadosti) }
    }

    override fun otevriNastaveni(): Boolean {
        val url = NSURL.URLWithString(UIApplicationOpenNotificationSettingsURLString) ?: return false
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any?>(), completionHandler = null)
        return true
    }
}

/** Dosud nezeptáno = lze žádat; zamítnuto = jen nastavení telefonu; ostatní (i dočasné a provizorní) = zapnuto. */
internal fun stavZAutorizace(stav: UNAuthorizationStatus): StavOznameni = when (stav) {
    UNAuthorizationStatusNotDetermined -> StavOznameni.CHYBI_OPRAVNENI

    UNAuthorizationStatusDenied -> StavOznameni.VYPNUTA_V_TELEFONU

    UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral ->
        StavOznameni.ZAPNUTA

    else -> StavOznameni.VYPNUTA_V_TELEFONU
}
