package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.ZdrojPlatnostiBuildu
import cz.ok3nko.pokladna.ui.components.PlatnostBuilduPruh
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.components.PruhNadObsahem
import cz.ok3nko.pokladna.ui.components.ZkusebniPruh
import cz.ok3nko.pokladna.ui.navigation.PokladnaNavHost
import cz.ok3nko.pokladna.ui.prostredi.ChybaProstrediRoute
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.BranaNavratu
import cz.ok3nko.pokladna.zkouska.KonecZkousky
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.PruhOstrychUpozorneni
import cz.ok3nko.pokladna.zkouska.UpozorneniOstre
import cz.ok3nko.pokladna.zkouska.ZdrojUpozorneniOstre
import cz.ok3nko.pokladna.zkouska.ZkusebniKoren
import org.koin.compose.getKoin
import org.koin.compose.koinInject

/**
 * Kořen UI aplikace. Graf Koinu musí být spuštěný (startPokladnaDi) před první kompozicí.
 * Při blokaci pojistkou prostředí (docs/27) jen chybová obrazovka – navigace, diagnostika ani SpikeEet nevzniknou.
 * V ladicím sestavení je nad celou aplikací pruh „TEST – PLAYGROUND“ (nejde zavřít). Ve zkušebním režimu (docs/45
 * kap. 3.4) je tu **jediné místo** pro oranžovou paletu a velký pruh „ZKUŠEBNÍ REŽIM“: žádná obrazovka (ani nová)
 * je nemůže vynechat. Dialogy a spodní listy dědí paletu z tématu; pruh zůstává vidět pod nimi.
 *
 * Na iPhonu běží zkouška ve stejném procesu (docs/56 kap. 4.1): její větev má vlastní [Vzhled] a [Pruhy] z **jejího**
 * grafu, takže vzhled vždy odpovídá evidenci, do které se prodává.
 */
@Composable
fun PokladnaApp() {
    Vzhled {
        when (koinInject<StavStartu>()) {
            is StavStartu.Povoleno -> BranaNavratu(
                ram = { obsah -> Pruhy(obsah = obsah) },
                zkusebniCast = { beh, rizeni ->
                    // čte se v ostrém grafu, do zkoušky jde jen hodnota (docs/56 kap. 5.2)
                    val upozorneni by koinInject<ZdrojUpozorneniOstre>().stav.collectAsState()
                    ZkusebniKoren(beh, rizeni) { Vzhled { Pruhy(upozorneni) { PokladnaNavHost() } } }
                },
                // po zkoušce: místo ostré navigace přechodová obrazovka (docs/45 kap. 3.5)
                ostraCast = { PokladnaNavHost() },
            )

            is StavStartu.Zablokovano -> ChybaProstrediRoute()
        }
    }
}

/** Paleta a příznak zkoušky podle grafu, ve kterém se právě skládá. */
@Composable
private fun Vzhled(obsah: @Composable () -> Unit) {
    val zkusebni = getKoin().getOrNull<SestaveniInfo>()?.jeZkusebni == true
    PokladnaTheme(zkusebni = zkusebni) {
        CompositionLocalProvider(LocalZkusebni provides zkusebni) {
            Surface(modifier = Modifier.fillMaxSize(), content = obsah)
        }
    }
}

/** Pruhy nad [obsah]em podle grafu, ve kterém se právě skládá; [upozorneni] ostré evidence jen ve zkoušce. */
@Composable
private fun Pruhy(upozorneni: UpozorneniOstre? = null, obsah: @Composable () -> Unit) {
    val pruhPlatnosti = rememberPruhPlatnostiBuildu()
    PruhNadObsahem(pruh = pruhProstredi(koinInject(), pruhPlatnosti, upozorneni), obsah = obsah)
}

/**
 * Pruh o platnosti buildu z TestFlightu (docs/54 kap. 5.4), nebo `null`. Zdroj je jen na iOS; čas se přepočítá při
 * každém návratu do popředí.
 */
@Composable
private fun rememberPruhPlatnostiBuildu(): PruhPlatnosti? {
    val zdroj = getKoin().getOrNull<ZdrojPlatnostiBuildu>()
    val platnost = remember(zdroj) { zdroj?.platnost() }
    var ted by remember { mutableLongStateOf(epochSecondsNow()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ted = epochSecondsNow() }
    return platnost?.takeIf { it.maSePruh(ted) }?.let { PruhPlatnosti(it.konecS, it.jePoKonci(ted)) }
}

/** Co ukázat v pruhu platnosti buildu: konec platnosti a zda už nastal. */
private data class PruhPlatnosti(val konecS: Long, val poKonci: Boolean)

/**
 * Pruh podle sestavení (zkouška, playground) a platnosti buildu; v běžném ostrém provozu žádný (`null`). Jsou-li
 * dva, jsou pod sebou a stavový řádek odsazuje jen horní.
 */
private fun pruhProstredi(
    sestaveni: SestaveniInfo,
    platnost: PruhPlatnosti?,
    upozorneni: UpozorneniOstre?,
): (@Composable () -> Unit)? {
    val prostredi: (@Composable () -> Unit)? = when {
        sestaveni.jeZkusebni -> {
            {
                val konec = koinInject<KonecZkousky>()
                Column {
                    ZkusebniPruh(onUkoncit = konec::pozadej)
                    if (upozorneni != null) PruhOstrychUpozorneni(upozorneni, onUkoncit = konec::pozadej)
                }
            }
        }

        sestaveni.jeTest -> {
            { PlaygroundPruh() }
        }

        else -> null
    }
    if (platnost == null) return prostredi
    return {
        Column {
            prostredi?.invoke()
            PlatnostBuilduPruh(platnost.konecS, platnost.poKonci, odsadStavovyRadek = prostredi == null)
        }
    }
}
