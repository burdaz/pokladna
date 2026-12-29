package cz.ok3nko.pokladna.prodej

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch

private const val DOBA_ZVYRAZNENI_MS = 800

/** Cíl posunu a síla zvýraznění (1 po přidání, pak zhasne) naposledy přidaného řádku. */
internal class PridanyRadek {
    val pozice = BringIntoViewRequester()
    private val animace = Animatable(0f)
    val sila: Float get() = animace.value

    suspend fun zhasni() = animace.snapTo(0f)

    suspend fun blikni() {
        animace.snapTo(1f)
        animace.animateTo(0f, tween(DOBA_ZVYRAZNENI_MS))
    }
}

/**
 * Každou událost [pridano] zpracuje jen jednou. Volá se nad větvením rozložení: po návratu z karty času nebo z jiné
 * obrazovky se starý řádek neposune ani neblikne. Bez [posunout] jen blikne.
 */
@Composable
internal fun sledujPridane(pridano: Pridano?, posunout: Boolean): PridanyRadek {
    val radek = remember { PridanyRadek() }
    var zpracovano by remember { mutableStateOf(pridano?.poradi ?: 0) }
    LaunchedEffect(pridano) {
        if (pridano == null || pridano.poradi <= zpracovano) {
            radek.zhasni()
            return@LaunchedEffect
        }
        zpracovano = pridano.poradi
        if (posunout) {
            launch {
                withFrameNanos {}
                radek.pozice.bringIntoView()
            }
        }
        radek.blikni()
    }
    return radek
}
