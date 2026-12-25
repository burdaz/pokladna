@file:OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)

package cz.ok3nko.pokladna.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.PlatformWindowInsetsProviderNode
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Obsah pod pruhem prostředí nesmí odsadit stavový řádek podruhé; ostatní okraje mu zůstávají. Měří skutečné
 * rozložení s podvrženými okraji telefonu (jen iOS: na hostiteli Androidu by to chtělo Robolectric).
 * Okraje podvrhuje interním API Compose: když se po jeho aktualizaci nepřeloží, upravit test, ne aplikaci.
 */
class PruhNadObsahemIosTest {
    /** Na výšku: stavový řádek i výřez nahoře, dole lišta. */
    private val naVysku = Okraje(
        statusBars = PlatformInsets(top = STAVOVY_RADEK),
        displayCutout = PlatformInsets(top = STAVOVY_RADEK),
        navigationBars = PlatformInsets(bottom = SPODNI_LISTA),
    )

    @Test
    fun podPruhemSeStavovyRadekNeodsadiPodruhe() {
        val obsah = zmer(naVysku, pruh = { Pruh() })
        assertEquals(oblast(STAVOVY_RADEK + PRUH), obsah)
    }

    @Test
    fun bezPruhuOdsadiStavovyRadekObsah() {
        val obsah = zmer(naVysku, pruh = null)
        assertEquals(oblast(STAVOVY_RADEK), obsah)
    }

    @Test
    fun podPruhemZustaneKlavesniceAVyrezNaSirku() {
        val okraje = Okraje(
            displayCutout = PlatformInsets(left = VYREZ, right = VYREZ),
            navigationBars = PlatformInsets(bottom = SPODNI_LISTA),
            ime = PlatformInsets(bottom = KLAVESNICE),
        )
        val obsah = zmer(okraje, pruh = { Pruh() })
        assertEquals(
            Rect(VYREZ.toFloat(), PRUH.toFloat(), (SIRKA - VYREZ).toFloat(), (VYSKA - KLAVESNICE).toFloat()),
            obsah,
        )
    }

    /** Obsah na výšku přes celou šířku od [shora] po spodní lištu. */
    private fun oblast(shora: Int) = Rect(0f, shora.toFloat(), SIRKA.toFloat(), (VYSKA - SPODNI_LISTA).toFloat())

    /** Stejné odsazení jako `PlaygroundPruh` a `ZkusebniPruh`, bez textu (resources v testovací binárce nejsou). */
    @Composable
    private fun Pruh() = Box(Modifier.fillMaxWidth().statusBarsPadding().height(PRUH.dp))

    private fun zmer(okraje: PlatformWindowInsets, pruh: (@Composable () -> Unit)?): Rect {
        var obsah = Rect.Zero
        val scena = ImageComposeScene(SIRKA, VYSKA) {
            // jako v aplikaci oba zdroje okrajů: `WindowInsets.statusBars` čte lokál, `statusBarsPadding` strom uzlů
            CompositionLocalProvider(LocalPlatformWindowInsets provides okraje) {
                Box(Modifier.fillMaxSize().then(OkrajeElement(okraje))) {
                    PruhNadObsahem(pruh) {
                        Box(
                            Modifier.fillMaxSize().safeDrawingPadding()
                                .onGloballyPositioned { obsah = it.boundsInRoot() },
                        )
                    }
                }
            }
        }
        try {
            // druhý snímek: okraje se k uzlům dostanou až po připojení
            repeat(2) { scena.render(it * SNIMEK_NS).close() }
        } finally {
            scena.close()
        }
        return obsah
    }

    private class Okraje(
        override val statusBars: PlatformInsets = PlatformInsets(0, 0, 0, 0),
        override val displayCutout: PlatformInsets = PlatformInsets(0, 0, 0, 0),
        override val navigationBars: PlatformInsets = PlatformInsets(0, 0, 0, 0),
        override val ime: PlatformInsets = PlatformInsets(0, 0, 0, 0),
    ) : PlatformWindowInsets {
        override val systemBars = PlatformInsets(top = statusBars.top, bottom = navigationBars.bottom)
    }

    private data class OkrajeElement(val okraje: PlatformWindowInsets) : ModifierNodeElement<OkrajeUzel>() {
        override fun create() = OkrajeUzel(okraje)
        override fun update(node: OkrajeUzel) = Unit
    }

    private class OkrajeUzel(private val okraje: PlatformWindowInsets) : PlatformWindowInsetsProviderNode(okraje) {
        override fun calculatePlatformInsets(ancestorWindowInsets: PlatformWindowInsets) = okraje
    }

    private companion object {
        const val SIRKA = 400
        const val VYSKA = 800
        const val STAVOVY_RADEK = 60
        const val SPODNI_LISTA = 34
        const val PRUH = 24
        const val VYREZ = 50
        const val KLAVESNICE = 300
        const val SNIMEK_NS = 16_000_000L
    }
}
