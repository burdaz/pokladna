package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
internal actual fun ZachytZpet(aktivni: Boolean, onZpet: () -> Unit) {
    BackHandler(enabled = aktivni, onBack = onZpet)
}
