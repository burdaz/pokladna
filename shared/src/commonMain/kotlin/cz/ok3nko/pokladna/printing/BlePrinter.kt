package cz.ok3nko.pokladna.printing

import com.juul.kable.Advertisement
import com.juul.kable.DiscoveredCharacteristic
import com.juul.kable.Peripheral
import com.juul.kable.Scanner
import com.juul.kable.WriteType
import com.juul.kable.write
import com.juul.kable.writeWithoutResponse
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/** Nalezené BLE zařízení. */
class FoundDevice(val advertisement: Advertisement, val name: String, val id: String, val rssi: Int)

/**
 * Tisk na termotiskárnu přes Bluetooth Low Energy (Kable – Android i iOS).
 *
 * iPhone neumí klasický Bluetooth SPP bez MFi, proto BLE. Levné 58mm tiskárny posílají ESC/POS
 * přes „sériovou“ GATT charakteristiku; UUID se liší podle výrobce čipu, proto hledáme známé
 * služby a jinak první zapisovatelnou charakteristiku mimo standardní služby.
 */
object BlePrinter {

    /** Služby tiskáren, které známe (malá písmena). */
    // Pořadí podle docs/10-vyber-tiskarny.md: tiskárny často inzerují víc služeb a tisknou jen přes jednu.
    private val knownPrinterServices = listOf(
        "e7810a71-73ae-499d-8c15-faa9aef0c3f2", // Gprinter, Xprinter, Munbyn (char. bef8d6c9…)
        "49535343-fe7d-4ae5-8fa9-9fafd205e455", // Microchip ISSC – GOOJPRT a mnoho 58mm (char. 49535343-8841…)
        "000018f0-0000-1000-8000-00805f9b34fb", // generic / Epson-kompatibilní (char. 2af1)
        "0000ffe0-0000-1000-8000-00805f9b34fb", // HM-10 (char. ffe1)
        "0000ff00-0000-1000-8000-00805f9b34fb", // Telink UART (char. ff02)
    )

    /**
     * Velikost BLE paketu. 20 B je bezpečná pro všechny tiskárny (Gprinter s většími pakety tiskne
     * nesmysly – docs/10). Větší hodnota jen po ověření konkrétní tiskárny.
     */
    var packetSize: Int = 20

    /** Standardní GATT služby, do kterých se netiskne. */
    private val standardServices = setOf(
        "00001800-0000-1000-8000-00805f9b34fb", // Generic Access
        "00001801-0000-1000-8000-00805f9b34fb", // Generic Attribute
        "0000180a-0000-1000-8000-00805f9b34fb", // Device Information
        "0000180f-0000-1000-8000-00805f9b34fb", // Battery
    )

    /** Skenuje [millis] ms a vrací zařízení podle síly signálu. */
    suspend fun scan(millis: Long = 8_000, onUpdate: (List<FoundDevice>) -> Unit = {}): List<FoundDevice> {
        // iOS: dokud CoreBluetooth nehlásí „zapnuto“ (např. během dialogu s oprávněním), sken selže
        when (awaitBluetooth(5_000)) {
            BluetoothStatus.On -> Unit
            BluetoothStatus.Off -> error("Bluetooth je vypnutý – zapněte ho a hledejte znovu")
            BluetoothStatus.Unauthorized -> error("Aplikace nemá oprávnění k Bluetooth – povolte ho v Nastavení")
            BluetoothStatus.Unsupported -> error("Zařízení nepodporuje Bluetooth LE")
            BluetoothStatus.Timeout -> error("Bluetooth neohlásil stav včas – zkuste to znovu")
        }
        val found = LinkedHashMap<String, FoundDevice>()
        withTimeoutOrNull(millis) {
            Scanner().advertisements
                .onEach { adv ->
                    val id = adv.identifier.toString()
                    found[id] = FoundDevice(adv, adv.name ?: "(bez názvu)", id, adv.rssi)
                    onUpdate(found.values.sortedByDescending { it.rssi })
                }
                .collect()
        }
        return found.values.sortedByDescending { it.rssi }
    }

    /** Připojí se, najde zapisovatelnou charakteristiku a pošle [data] po blocích. */
    suspend fun print(device: FoundDevice, data: ByteArray, log: (String) -> Unit) {
        val peripheral = Peripheral(device.advertisement)
        try {
            log("Připojuji k ${device.name} …")
            peripheral.connect()
            val services = peripheral.services.value ?: error("Služby nebyly nalezeny")
            services.forEach { s ->
                log(
                    "Služba ${s.serviceUuid}: " +
                        s.characteristics.joinToString {
                            "${it.characteristicUuid.toString().take(8)}[${it.properties}]"
                        },
                )
            }
            val target = pickCharacteristic(services.flatMap { it.characteristics })
                ?: error("Nenalezena zapisovatelná charakteristika – tiskárna asi nepodporuje BLE tisk")
            val type = if (target.properties.writeWithoutResponse) WriteType.WithoutResponse else WriteType.WithResponse
            val chunk = minOf(packetSize, peripheral.maximumWriteValueLengthForType(type)).coerceAtLeast(20)
            log("Tisk do ${target.characteristicUuid} ($type), blok $chunk B, celkem ${data.size} B")

            var offset = 0
            while (offset < data.size) {
                val end = minOf(offset + chunk, data.size)
                peripheral.write(target, data.copyOfRange(offset, end), type)
                // bez potvrzení nesmíme zahltit buffer tiskárny
                if (type == WriteType.WithoutResponse) delay(15)
                offset = end
            }
            log("Odesláno ${data.size} B ✔")
            delay(500)
        } finally {
            try {
                peripheral.disconnect()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
            peripheral.close()
        }
    }

    private fun pickCharacteristic(all: List<DiscoveredCharacteristic>): DiscoveredCharacteristic? {
        fun writable(c: DiscoveredCharacteristic) = c.properties.write || c.properties.writeWithoutResponse
        val svc = { c: DiscoveredCharacteristic -> c.serviceUuid.toString().lowercase() }
        knownPrinterServices.forEach { known ->
            all.firstOrNull { svc(it) == known && writable(it) }?.let { return it }
        }
        return all.firstOrNull { svc(it) !in standardServices && writable(it) }
    }
}
