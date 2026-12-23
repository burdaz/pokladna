package cz.ok3nko.pokladna.qr

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect
import cz.ok3nko.pokladna.pozadi.IdleTimerIos
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIScreen

// TODO(iOS release, docs/36 U8; autor 16. 12. 2026 varianta A): gesto zpět od okraje obejde dialog QR obrazovky
// (Zaplaceno / Zrušit / Zůstat). Opravit společným BackHandlerem (org.jetbrains.compose.ui:ui-backhandler, nová
// závislost). Do té doby rezervaci převezme karta „Nedokončená QR“ v Prodeji, nic se neztratí.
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
        val obrazovka = UIScreen.mainScreen
        val puvodniJas = obrazovka.brightness
        // `idleTimerDisabled` mění jen `IdleTimerIos` (docs/52 kap. 4.6a), QR obrazovka se k němu jen přihlásí
        IdleTimerIos.qrObrazovka(true)
        obrazovka.brightness = MAX_JAS
        onStopOrDispose {
            IdleTimerIos.qrObrazovka(false)
            if (obrazovka.brightness == MAX_JAS) obrazovka.brightness = puvodniJas
        }
    }
}

private const val MAX_JAS = 1.0
