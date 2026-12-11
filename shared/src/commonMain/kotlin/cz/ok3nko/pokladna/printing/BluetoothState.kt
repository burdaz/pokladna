package cz.ok3nko.pokladna.printing

/** Výsledek čekání na Bluetooth před skenem tiskáren. */
internal enum class BluetoothStatus { On, Off, Unauthorized, Unsupported, Timeout }

/**
 * Zjistí, zda je Bluetooth zapnutý a použitelný; na iOS počká, než systém stav ohlásí.
 *
 * Náhrada za `Bluetooth.availability` z Kable (od 0.46 deprecated s úrovní ERROR, chová se
 * na platformách různě – https://github.com/JuulLabs/kable/issues/737). Stav se proto čte
 * přímo z platformy:
 * - **Android:** stav adaptéru hned, bez čekání. Oprávnění `BLUETOOTH_SCAN` nekontroluje –
 *   při jeho zamítnutí selže až sken (`SecurityException`). [Unauthorized] tu nenastane.
 * - **iOS:** čeká na stav od `CBCentralManager` nejvýš [timeoutMillis] ms; dokud uživatel
 *   neodpověděl na dialog s oprávněním, čeká déle (viz actual).
 */
internal expect suspend fun awaitBluetooth(timeoutMillis: Long): BluetoothStatus
