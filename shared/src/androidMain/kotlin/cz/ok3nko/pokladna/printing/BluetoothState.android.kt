package cz.ok3nko.pokladna.printing

import android.bluetooth.BluetoothAdapter
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Android: `BluetoothAdapter.isEnabled` nevyžaduje oprávnění; sken sám hlídá BLUETOOTH_SCAN. */
internal actual suspend fun awaitBluetoothOn(timeoutMillis: Long): Boolean {
    // getDefaultAdapter() je od API 31 deprecated ve prospěch BluetoothManager (vyžaduje Context),
    // ale vrací stejný adaptér; shared modul Context nemá.
    @Suppress("DEPRECATION")
    val adapter = BluetoothAdapter.getDefaultAdapter() ?: return false
    return withTimeoutOrNull(timeoutMillis) {
        while (!adapter.isEnabled) delay(POLL_MILLIS)
        true
    } ?: false
}

private const val POLL_MILLIS = 200L
