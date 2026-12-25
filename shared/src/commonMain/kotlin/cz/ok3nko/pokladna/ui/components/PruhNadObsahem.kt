package cz.ok3nko.pokladna.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * [pruh] prostředí nad celým [obsah]em. Pruh si odsadí stavový řádek sám (`statusBarsPadding`), proto se tento inset
 * pro obsah označí za spotřebovaný: `safeDrawingPadding` obrazovek by ho jinak přidal podruhé. Ostatní strany
 * (spodní lišta, klávesnice, výřez na šířku) zůstávají na obrazovkách. Bez pruhu (`null`) se nemění nic.
 */
@Composable
fun PruhNadObsahem(pruh: (@Composable () -> Unit)?, obsah: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        pruh?.invoke()
        val spotrebovano = if (pruh == null) Modifier else Modifier.consumeWindowInsets(WindowInsets.statusBars)
        Box(modifier = spotrebovano) { obsah() }
    }
}
