package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported

/**
 * Jedna instance jen pro čtení stavu, vytvořená až při prvním použití: teprve tehdy iOS zobrazí
 * dialog s oprávněním (tj. až po klepnutí na hledání tiskárny). Systémový alert „Zapněte Bluetooth“
 * je vypnutý, hlášku zobrazuje aplikace sama.
 */
private val stateManager by lazy {
    CBCentralManager(
        delegate = null,
        queue = null,
        options = mapOf<Any?, Any?>(CBCentralManagerOptionShowPowerAlertKey to false),
    )
}

/**
 * iOS: stav `CBCentralManager`. Ten je po vytvoření „unknown“ a teprve asynchronně (na hlavní
 * frontě) přejde do skutečného stavu – např. až uživatel odpoví na dialog s oprávněním.
 * Vypnutý Bluetooth čekáme do [timeoutMillis] (uživatel ho může zapnout), bez oprávnění
 * nebo podpory končíme hned.
 */
internal actual suspend fun awaitBluetoothOn(timeoutMillis: Long): Boolean {
    val manager = stateManager
    return withTimeoutOrNull(timeoutMillis) {
        var state = manager.state
        while (state != CBManagerStatePoweredOn &&
            state != CBManagerStateUnauthorized &&
            state != CBManagerStateUnsupported
        ) {
            delay(POLL_MILLIS)
            state = manager.state
        }
        state == CBManagerStatePoweredOn
    } ?: false
}

private const val POLL_MILLIS = 100L
