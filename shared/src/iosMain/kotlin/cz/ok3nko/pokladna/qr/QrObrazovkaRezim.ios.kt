package cz.ok3nko.pokladna.qr

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIApplication
import platform.UIKit.UIScreen

@Composable
internal actual fun ZachytitZpet(onZpet: () -> Unit) = Unit

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun QrObrazovkaRezim() {
    DisposableEffect(Unit) {
        val aplikace = UIApplication.sharedApplication
        val obrazovka = UIScreen.mainScreen
        val puvodniUsporaDispleje = aplikace.idleTimerDisabled
        val puvodniJas = obrazovka.brightness
        aplikace.idleTimerDisabled = true
        obrazovka.brightness = 1.0
        onDispose {
            aplikace.idleTimerDisabled = puvodniUsporaDispleje
            obrazovka.brightness = puvodniJas
        }
    }
}
