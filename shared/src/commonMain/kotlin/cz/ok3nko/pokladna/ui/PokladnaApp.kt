package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.components.PruhNadObsahem
import cz.ok3nko.pokladna.ui.components.ZkusebniPruh
import cz.ok3nko.pokladna.ui.navigation.PokladnaNavHost
import cz.ok3nko.pokladna.ui.prostredi.ChybaProstrediRoute
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.BranaNavratu
import cz.ok3nko.pokladna.zkouska.KonecZkousky
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.koin.compose.getKoin
import org.koin.compose.koinInject

/**
 * Kořen UI aplikace. Graf Koinu musí být spuštěný (startPokladnaDi) před první kompozicí.
 * Při blokaci pojistkou prostředí (docs/27) jen chybová obrazovka – navigace, diagnostika ani SpikeEet nevzniknou.
 * V ladicím sestavení je nad celou aplikací pruh „TEST – PLAYGROUND“ (nejde zavřít). Ve zkušebním režimu (docs/45
 * kap. 3.4) je tu **jediné místo** pro oranžovou paletu a velký pruh „ZKUŠEBNÍ REŽIM“: žádná obrazovka (ani nová)
 * je nemůže vynechat. Dialogy a spodní listy dědí paletu z tématu; pruh zůstává vidět pod nimi.
 */
@Composable
fun PokladnaApp() {
    val zkusebni = getKoin().getOrNull<SestaveniInfo>()?.jeZkusebni == true
    PokladnaTheme(zkusebni = zkusebni) {
        CompositionLocalProvider(LocalZkusebni provides zkusebni) {
            Surface(modifier = Modifier.fillMaxSize()) {
                when (koinInject<StavStartu>()) {
                    is StavStartu.Povoleno -> PruhNadObsahem(pruh = pruhProstredi(koinInject())) {
                        // po zkoušce: místo ostré navigace přechodová obrazovka (docs/45 kap. 3.5)
                        BranaNavratu { PokladnaNavHost() }
                    }

                    is StavStartu.Zablokovano -> ChybaProstrediRoute()
                }
            }
        }
    }
}

/** Pruh podle sestavení; v běžném ostrém provozu žádný (`null`). */
private fun pruhProstredi(sestaveni: SestaveniInfo): (@Composable () -> Unit)? = when {
    sestaveni.jeZkusebni -> {
        {
            val konec = koinInject<KonecZkousky>()
            ZkusebniPruh(onUkoncit = konec::pozadej)
        }
    }

    sestaveni.jeTest -> {
        { PlaygroundPruh() }
    }

    else -> null
}
