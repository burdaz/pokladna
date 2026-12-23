package cz.ok3nko.pokladna.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import co.touchlab.kermit.Logger
import com.juul.kable.AndroidPeripheral
import com.juul.kable.DiscoveredCharacteristic
import com.juul.kable.Peripheral
import com.juul.kable.PeripheralBuilder
import com.juul.kable.PlatformAdvertisement
import com.juul.kable.Scanner
import com.juul.kable.Transport
import com.juul.kable.WriteType
import com.juul.kable.indicate
import com.juul.kable.logs.LogEngine
import com.juul.kable.logs.Logging
import com.juul.kable.notify
import com.juul.kable.write
import com.juul.kable.writeWithoutResponse
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * BLE na Androidu přes Kable (docs/47 kap. 5.1, 13.6). Hledá se jen s `BLUETOOTH_SCAN` (`neverForLocation`, poloha
 * se nepoužívá). Připojení k uložené tiskárně: s `BLUETOOTH_SCAN` krátké hledání podle adresy (inzerát nese typ
 * adresy), jinak nebo bez inzerátu `getRemoteDevice` (veřejná adresa). Logování Kable jen varování, bez adresy
 * (pevný identifikátor) a bez dat.
 */
@SuppressLint("MissingPermission") // CONNECT ověřuje služba a UI, SCAN se ověřuje před hledáním; odebrání = výjimka
internal class PlatformaBleAndroid(private val kontext: Context, logger: Logger? = null) : PlatformaBle {
    private val log = logger?.withTag(Tagy.TISK)
    private val logovani: Logging.() -> Unit = {
        level = Logging.Level.Warnings
        identifier = IDENTIFIKATOR_LOGU
        engine = EngineKable(log)
    }

    override fun inzeraty(): Flow<InzeratBle> {
        // bez oprávnění by Kable hodil IllegalStateException; SecurityException UI ukáže jako chybu hledání
        if (!smiHledat()) throw SecurityException()
        return skener().advertisements.map { it.inzerat() }
    }

    override suspend fun periferie(p: ProfilTiskarny): PeriferieBle? {
        val adapter = kontext.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null || !BluetoothAdapter.checkBluetoothAddress(p.adresa)) return null
        // inzerát nese i typ adresy (veřejná/náhodná); bez SCAN nebo bez inzerátu zbývá veřejná adresa
        val inzerat = if (smiHledat()) najdi(p.adresa) else null
        val vytvor: (Nastaveni) -> Peripheral = if (inzerat != null) {
            { n: Nastaveni -> Peripheral(inzerat, n) }
        } else {
            adapter.getRemoteDevice(p.adresa).let { z -> { n: Nastaveni -> Peripheral(z, n) } }
        }
        return PeriferieAndroid(vytvor, logovani)
    }

    /**
     * Krátké hledání podle adresy; `null` = nenalezeno včas nebo hledání selhalo (`onScanFailed`, např. po mnoha
     * hledáních, odebrané oprávnění): tisk pak zkusí `getRemoteDevice`, místo aby skončil chybou.
     */
    private suspend fun najdi(adresa: String): PlatformAdvertisement? = try {
        withTimeoutOrNull(HLEDANI_ADRESY_MS) {
            skener(adresa).advertisements.firstOrNull { it.address == adresa }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Tisk: BLE hledání podle adresy (${e::class.simpleName})" }
        null
    }

    /** [adresa] = filtr v systému: cizí inzeráty se do aplikace vůbec nedostanou (při tisku). */
    private fun skener(adresa: String? = null) = Scanner {
        logging(logovani)
        scanSettings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        if (adresa != null) filters { match { address = adresa } }
    }

    private fun smiHledat(): Boolean =
        kontext.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED

    private fun PlatformAdvertisement.inzerat() = InzeratBle(address, name, rssi, uuids.map { it.toString() })

    private companion object {
        const val HLEDANI_ADRESY_MS = 5_000L
        const val IDENTIFIKATOR_LOGU = "tiskarna"
    }
}

/** Nastavení Kable `Peripheral` (logování, transport, MTU). */
private typealias Nastaveni = PeripheralBuilder.() -> Unit

/** Jedna periferie; Kable `Peripheral` vzniká až při připojení (MTU se nastavuje v builderu). */
private class PeriferieAndroid(
    private val vytvor: (Nastaveni) -> Peripheral,
    private val logovani: Logging.() -> Unit,
) : PeriferieBle {
    private var periferie: Peripheral? = null
    private var objevene: List<DiscoveredCharacteristic> = emptyList()

    override suspend fun pripoj(mtu: Int?) {
        val nova = vytvor { nastav(mtu) }
        periferie = nova
        nova.connect() // včetně discovery
        objevene = nova.services.value.orEmpty().flatMap { it.characteristics }
    }

    private fun PeripheralBuilder.nastav(mtu: Int?) {
        logging(logovani)
        transport = Transport.Le
        this.mtu = mtu
    }

    override fun charakteristiky(): List<GattCharakteristika> = objevene.map { c ->
        GattCharakteristika(
            sluzba = c.serviceUuid.toString(),
            charakteristika = c.characteristicUuid.toString(),
            write = c.properties.write,
            writeWithoutResponse = c.properties.writeWithoutResponse,
            notifyIndicate = c.properties.notify || c.properties.indicate,
        )
    }

    override suspend fun maxZapis(sOdezvou: Boolean): Int = spojena().maximumWriteValueLengthForType(typ(sOdezvou))

    override fun vysokaPriorita(): Boolean =
        (periferie as? AndroidPeripheral)?.requestConnectionPriority(AndroidPeripheral.Priority.High) == true

    override val mtu: Int? get() = (periferie as? AndroidPeripheral)?.mtu?.value

    override suspend fun zapis(cil: BleCil, data: ByteArray) {
        val c = objevene.firstOrNull {
            it.serviceUuid.toString().equals(cil.sluzba, ignoreCase = true) &&
                it.characteristicUuid.toString().equals(cil.charakteristika, ignoreCase = true)
        } ?: throw ChybaSpojeniBle()
        spojena().write(c, data, typ(cil.sOdezvou))
    }

    override suspend fun zavri() {
        val p = periferie ?: return
        try {
            p.disconnect()
        } finally {
            p.close()
        }
    }

    private fun spojena(): Peripheral = periferie ?: throw ChybaSpojeniBle()

    private fun typ(sOdezvou: Boolean) = if (sOdezvou) WriteType.WithResponse else WriteType.WithoutResponse
}

/** Varování Kable do logu aplikace (Kermit s redakcí): jen text zprávy a typ výjimky, nikdy její text. */
private class EngineKable(private val log: Logger?) : LogEngine {
    override fun verbose(throwable: Throwable?, tag: String, message: String) = Unit

    override fun debug(throwable: Throwable?, tag: String, message: String) = Unit

    override fun info(throwable: Throwable?, tag: String, message: String) = Unit

    override fun warn(throwable: Throwable?, tag: String, message: String) = zapis(throwable, message)

    override fun error(throwable: Throwable?, tag: String, message: String) = zapis(throwable, message)

    override fun assert(throwable: Throwable?, tag: String, message: String) = zapis(throwable, message)

    private fun zapis(throwable: Throwable?, message: String) {
        log?.w { "Kable: ${message.take(MAX_ZPRAVA)}${throwable?.let { " (${it::class.simpleName})" }.orEmpty()}" }
    }

    private companion object {
        const val MAX_ZPRAVA = 200
    }
}
