package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.navigation.PokladnaNavHost
import cz.ok3nko.pokladna.ui.prostredi.ChybaProstrediRoute
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.koin.compose.koinInject

/**
 * Kořen UI aplikace. Graf Koinu musí být spuštěný (startPokladnaDi) před první kompozicí.
 * Při blokaci pojistkou prostředí (docs/27) jen chybová obrazovka – navigace, diagnostika ani SpikeEet nevzniknou.
 * V ladicím sestavení je nad celou aplikací pruh „TEST – PLAYGROUND“ (nejde zavřít).
 */
@Composable
fun PokladnaApp() {
    PokladnaTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            when (koinInject<StavStartu>()) {
                is StavStartu.Povoleno -> Column(modifier = Modifier.fillMaxSize()) {
                    if (koinInject<SestaveniInfo>().jeLadici) PlaygroundPruh()
                    PokladnaNavHost()
                }

                is StavStartu.Zablokovano -> ChybaProstrediRoute()
            }
        }
    }
}
