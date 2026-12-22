package cz.ok3nko.pokladna.mazani

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
internal actual fun BlokujZpet(blokovat: Boolean) {
    BackHandler(enabled = blokovat) {}
}
