package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.ui.navigation.PokladnaNavHost
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

/** Kořen UI aplikace. Graf Koinu musí být spuštěný (startPokladnaDi) před první kompozicí. */
@Composable
fun PokladnaApp() {
    PokladnaTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            PokladnaNavHost()
        }
    }
}
