package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported

/**
 * iOS: stav `CBCentralManager`. Ten je po vytvoření „unknown“ a teprve asynchronně (na hlavní
 * frontě) přejde do skutečného stavu – např. až uživatel odpoví na dialog s oprávněním.
 * Vypnutý Bluetooth čekáme do [timeoutMillis] (uživatel ho může zapnout), bez oprávnění
 * nebo podpory končíme hned.
 */
internal actual suspend fun awaitBluetoothOn(timeoutMillis: Long): Boolean {
    val manager = CBCentralManager(delegate = null, queue = null)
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
