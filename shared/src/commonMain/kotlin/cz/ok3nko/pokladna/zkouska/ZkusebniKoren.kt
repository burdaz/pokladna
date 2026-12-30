package cz.ok3nko.pokladna.zkouska

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.zk_end_confirm
import cz.ok3nko.pokladna.resources.zk_root_error_text
import cz.ok3nko.pokladna.resources.zk_root_error_title
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.getKoin
import org.koin.compose.koinInject

/**
 * Kořen zkoušky na iPhonu: [obsah] v izolovaném grafu a s ViewModely běhu [beh]. Nesouhlasí-li graf, místo prodeje je
 * karta s ukončením; proces s ostrou evidencí běží dál.
 */
@Composable
internal fun ZkusebniKoren(beh: ZkusebniBeh, rizeni: BehZkousky, obsah: @Composable () -> Unit) {
    key(beh) {
        // první v pořadí: zapomene se až po všem, co strom z grafu drží
        val strom = remember { StromZkousky(beh, rizeni) }
        if (strom.slozen) {
            KoinIsolatedContext(beh.app) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides beh.vlastnikVm) {
                    if (chybaKorene(beh) == null) obsah() else ChybaKoreneObsah(onUkoncit = beh::ukonci)
                }
            }
        }
    }
}

@Composable
private fun chybaKorene(beh: ZkusebniBeh): ChybaKorene? {
    val koin = getKoin()
    val stav = koinInject<StavStartu>()
    val relace = koinInject<RelaceDb>()
    return remember(koin, stav, relace) {
        overKoren(beh, koin, stav, relace)?.also { ch ->
            beh.koin.getOrNull<Logger>()?.e(tag = TAG_ZKOUSKY) { "kořen zkoušky: ${ch.name}" }
        }
    }
}

/**
 * Hlásí řízení zkoušky, že strom z grafu [beh] čte. Graf se zavře až po [onForgotten]; složení, které se neuplatnilo
 * ([onAbandoned]), se odhlásí také, jinak by se na něj čekalo navždy.
 */
private class StromZkousky(private val beh: ZkusebniBeh, private val rizeni: BehZkousky) : RememberObserver {
    /** `false` = běh mezitím skončil, strom se nesmí složit. */
    val slozen: Boolean = rizeni.stromSlozen(beh)

    override fun onRemembered() = Unit

    override fun onForgotten() = rizeni.stromOdebran(beh)

    override fun onAbandoned() = rizeni.stromOdebran(beh)
}

/** Karta místo zkoušky; bez pruhu i palety zkoušky, protože grafu se nedá věřit. */
@Composable
internal fun ChybaKoreneObsah(onUkoncit: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.safeDrawingPadding().padding(PokladnaTheme.rozmery.okraj)) {
        KartaBlokace(
            titulek = stringResource(Res.string.zk_root_error_title),
            text = stringResource(Res.string.zk_root_error_text),
        ) {
            PlnaAkce(stringResource(Res.string.zk_end_confirm), onUkoncit)
        }
    }
}
