package cz.ok3nko.pokladna.printing

import android.bluetooth.BluetoothAdapter

/** Android: `BluetoothAdapter.isEnabled` nevyžaduje oprávnění a stav je známý hned. */
internal actual suspend fun awaitBluetooth(timeoutMillis: Long): BluetoothStatus {
    // getDefaultAdapter() je od API 31 deprecated ve prospěch BluetoothManager (vyžaduje Context),
    // ale vrací stejný adaptér; shared modul Context nemá.
    @Suppress("DEPRECATION")
    val adapter = BluetoothAdapter.getDefaultAdapter() ?: return BluetoothStatus.Unsupported
    return if (adapter.isEnabled) BluetoothStatus.On else BluetoothStatus.Off
}
