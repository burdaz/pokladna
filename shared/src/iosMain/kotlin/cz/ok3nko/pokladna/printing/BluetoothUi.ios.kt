package cz.ok3nko.pokladna.printing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** iOS zatím netiskne (docs/47, „iOS release“): `TiskPlatformy` v grafu není a obrazovka se nenabízí. */
@Composable
internal actual fun rememberBluetooth(): BluetoothStav = remember { BluetoothStav(BezBluetooth) }

private object BezBluetooth : BluetoothPlatformy {
    override fun stav() = StavBluetoothUi.NEDOSTUPNY
    override fun zadejOpravneni() = Unit
    override fun zapni() = false
    override fun otevriParovani() = false
    override fun otevriNastaveniAplikace() = false
}
