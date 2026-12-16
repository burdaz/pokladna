package cz.ok3nko.pokladna.qr

import androidx.compose.runtime.Composable

/**
 * Režim QR obrazovky (docs/36 kap. 5.3 [D], docs/34): displej nezhasíná a jas je na maximu, **jen dokud je obrazovka
 * v kompozici** (R12: vybíjí baterii). Android: `FLAG_KEEP_SCREEN_ON` + jas okna (bez oprávnění, bez změny manifestu,
 * systémový jas se nemění); iOS: `idleTimerDisabled` + jas obrazovky. Po opuštění se původní stav vrátí.
 */
@Composable
internal expect fun QrObrazovkaRezim()

/**
 * Systémové Zpět (Android; iOS ho nemá, tam slouží šipka v hlavičce) po dobu, kdy je obrazovka v kompozici: zavolá
 * [onZpet] místo opuštění obrazovky.
 */
@Composable
internal expect fun ZachytitZpet(onZpet: () -> Unit)
