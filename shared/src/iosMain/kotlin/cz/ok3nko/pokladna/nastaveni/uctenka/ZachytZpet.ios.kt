package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.compose.runtime.Composable

// TODO(iOS release): gesto zpět od okraje obejde dialog „Zahodit změny?“ (hlídá se jen tlačítko ← v hlavičce).
// Společný BackHandler je v org.jetbrains.compose.ui:ui-backhandler, tedy v nové závislosti (na classpath `shared`
// není), proto stejně jako u QR obrazovky (`QrObrazovkaRezim.ios.kt`) zatím nic. Neuložený text se může ztratit.
@Composable
internal actual fun ZachytZpet(aktivni: Boolean, onZpet: () -> Unit) = Unit
