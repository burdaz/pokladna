package cz.ok3nko.pokladna.qr

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import cz.ok3nko.pokladna.cas.najdiActivity

@Composable
internal actual fun ZachytitZpet(onZpet: () -> Unit) {
    BackHandler(enabled = true, onBack = onZpet)
}

@Composable
internal actual fun QrObrazovkaRezim() {
    val kontext = LocalContext.current
    DisposableEffect(kontext) {
        val okno = kontext.najdiActivity()?.window
        val puvodniJas = okno?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        okno?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        okno?.attributes = okno?.attributes?.also {
            it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        onDispose {
            okno?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            okno?.attributes = okno?.attributes?.also { it.screenBrightness = puvodniJas }
        }
    }
}
