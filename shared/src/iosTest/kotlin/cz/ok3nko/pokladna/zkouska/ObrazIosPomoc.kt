@file:OptIn(ExperimentalComposeUiApi::class)

package cz.ok3nko.pokladna.zkouska

import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import kotlinx.coroutines.flow.MutableStateFlow

// Pomůcky testů kořene zkoušky: skutečné rozložení a dotyky bez okna aplikace.

/** Obrazovka mimo okno; překreslí se jen na pokyn testu, takže test řídí, kdy se strom složí a odebere. */
internal class ObrazIos(obsah: @Composable () -> Unit) {
    private val scena = ImageComposeScene(SIRKA, VYSKA, content = obsah)
    private var casNs = 0L

    /** Víc snímků: změna stavu, její efekty a rozložení se projeví postupně. */
    fun prekresli(snimku: Int = 4) = repeat(snimku) {
        Snapshot.sendApplyNotifications()
        scena.render(casNs).close()
        casNs += SNIMEK_NS
    }

    fun tukni(x: Int, y: Int) {
        for (druh in listOf(PointerEventType.Press, PointerEventType.Release)) {
            scena.sendPointerEvent(druh, Offset(x.toFloat(), y.toFloat()), type = PointerType.Touch)
            prekresli(1)
        }
    }

    fun zavri() = scena.close()

    companion object {
        const val SIRKA = 400
        const val VYSKA = 800
        private const val SNIMEK_NS = 16_000_000L
    }
}

/** Složí [obsah], vykreslí ho a po [blok]u strom vždy odebere. */
internal inline fun sObrazem(noinline obsah: @Composable () -> Unit, blok: (ObrazIos) -> Unit) {
    val obraz = ObrazIos(obsah)
    try {
        obraz.prekresli()
        blok(obraz)
    } finally {
        obraz.zavri()
    }
}

internal class VlastnikVmTestu : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

/** Řízení zkoušky, které jen zapisuje hlášení kořene; [pusti] = `false` odpovídá skončenému běhu. */
internal class FakeRizeniZkousky(
    private val udalosti: MutableList<String> = mutableListOf(),
    private val pusti: Boolean = true,
    private val nazev: (ZkusebniBeh) -> String = { "" },
) : BehZkousky {
    override val beh = MutableStateFlow<ZkusebniBeh?>(null)
    override val spousti = MutableStateFlow(false)

    override fun predNavratem() = Unit

    override fun stromSlozen(beh: ZkusebniBeh): Boolean {
        udalosti += "slozen${nazev(beh)}"
        return pusti
    }

    override fun stromOdebran(beh: ZkusebniBeh) {
        udalosti += "odebran${nazev(beh)}"
    }
}
