package cz.ok3nko.pokladna.printing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationOpenSettingsURLString

/**
 * Stav Bluetooth na iPhonu: obnovuje se při návratu do popředí (nastavení, systémový dotaz) a při změně stavu
 * centrálu (Ovládací centrum). Sestavení obrazovky centrál nevytváří.
 */
@Composable
internal actual fun rememberBluetooth(): BluetoothStav {
    val platforma = remember { BluetoothIos(centralProcesu, ::otevriNastaveniAplikace) }
    val bluetooth = remember(platforma) {
        BluetoothStav(platforma).also { platforma.poZadosti = it::poZadosti }
    }
    DisposableEffect(bluetooth) {
        val obnov = { if (!platforma.vyridZadost()) bluetooth.obnov() }
        centralProcesu.pridej(obnov)
        val centrum = NSNotificationCenter.defaultCenter
        // blok běží na hlavní frontě a nesmí vyhodit výjimku
        val pozorovatel = centrum.addObserverForName(
            name = UIApplicationDidBecomeActiveNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ -> runCatching(obnov) }
        onDispose {
            centralProcesu.odeber(obnov)
            centrum.removeObserver(pozorovatel)
        }
    }
    return bluetooth
}

private fun otevriNastaveniAplikace(): Boolean {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return false
    UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any?>(), completionHandler = null)
    return true
}
