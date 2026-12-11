package cz.ok3nko.pokladna.printing

/**
 * Počká, až bude Bluetooth zapnutý a použitelný, nejvýš [timeoutMillis] ms.
 *
 * Náhrada za `Bluetooth.availability` z Kable (od 0.46 deprecated s úrovní ERROR, chová se
 * na platformách různě – https://github.com/JuulLabs/kable/issues/737). Stav se proto čte
 * přímo z platformy.
 *
 * @return `true`, když je Bluetooth zapnutý; `false` po vypršení, bez oprávnění nebo bez podpory BLE.
 */
internal expect suspend fun awaitBluetoothOn(timeoutMillis: Long): Boolean
