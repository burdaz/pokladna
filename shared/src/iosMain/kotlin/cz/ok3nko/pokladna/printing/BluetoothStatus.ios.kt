package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey
import platform.CoreBluetooth.CBManager
import platform.CoreBluetooth.CBManagerAuthorizationNotDetermined
import platform.CoreBluetooth.CBManagerState
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateResetting
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnknown
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.darwin.NSObject

/**
 * Vlastní `CBCentralManager` jen pro stav Bluetooth. Stav přichází přes delegáta
 * (`centralManagerDidUpdateState:` je povinná metoda protokolu) na hlavní frontě.
 * Holder drží manager i sebe jako delegáta silnou referencí (`delegate` je weak).
 * Systémový alert „Zapněte Bluetooth“ je vypnutý, hlášku zobrazuje aplikace.
 */
private class BluetoothStateHolder :
    NSObject(),
    CBCentralManagerDelegateProtocol {
    // `state` musí být deklarovaný před `manager`: vytvoření manageru spustí callback delegáta.
    val state = MutableStateFlow<CBManagerState>(CBManagerStateUnknown)
    val manager = CBCentralManager(
        delegate = this,
        queue = null,
        options = mapOf<Any?, Any?>(CBCentralManagerOptionShowPowerAlertKey to false),
    )

    override fun centralManagerDidUpdateState(central: CBCentralManager) {
        state.value = central.state
    }
}

/** Vytvoří se až při prvním hledání tiskárny – teprve tehdy iOS zobrazí dialog s oprávněním. */
private val holder by lazy { BluetoothStateHolder() }

/**
 * iOS: počká na první konečný stav (ne `unknown`/`resetting`). Dokud uživatel neodpověděl
 * na dialog s oprávněním, čeká až [PERMISSION_DIALOG_MILLIS] místo [timeoutMillis].
 */
internal actual suspend fun awaitBluetooth(timeoutMillis: Long): BluetoothStatus {
    val limit = if (CBManager.authorization == CBManagerAuthorizationNotDetermined) {
        maxOf(timeoutMillis, PERMISSION_DIALOG_MILLIS)
    } else {
        timeoutMillis
    }
    val h = holder
    val state = withTimeoutOrNull(limit) {
        h.state.first { it != CBManagerStateUnknown && it != CBManagerStateResetting }
    } ?: return BluetoothStatus.Timeout
    return when (state) {
        CBManagerStatePoweredOn -> BluetoothStatus.On
        CBManagerStatePoweredOff -> BluetoothStatus.Off
        CBManagerStateUnauthorized -> BluetoothStatus.Unauthorized
        CBManagerStateUnsupported -> BluetoothStatus.Unsupported
        else -> BluetoothStatus.Timeout
    }
}

private const val PERMISSION_DIALOG_MILLIS = 60_000L
