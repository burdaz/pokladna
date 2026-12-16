package cz.ok3nko.pokladna.qr

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIApplication
import platform.UIKit.UIScreen

@Composable
internal actual fun ZachytitZpet(onZpet: () -> Unit) = Unit

/**
 * Jas a displej se nastavují při `ON_START` a vracejí při `ON_STOP` (aplikace v pozadí nesmí držet max. jas).
 * Původní jas se vrací jen tehdy, když je pořád ten, který jsme nastavili; jas změněný mezitím uživatelem se nepřepíše.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun QrObrazovkaRezim() {
    LifecycleStartEffect(Unit) {
        val aplikace = UIApplication.sharedApplication
        val obrazovka = UIScreen.mainScreen
        val puvodniUsporaDispleje = aplikace.idleTimerDisabled
        val puvodniJas = obrazovka.brightness
        aplikace.idleTimerDisabled = true
        obrazovka.brightness = MAX_JAS
        onStopOrDispose {
            aplikace.idleTimerDisabled = puvodniUsporaDispleje
            if (obrazovka.brightness == MAX_JAS) obrazovka.brightness = puvodniJas
        }
    }
}

private const val MAX_JAS = 1.0
