package cz.ok3nko.pokladna.printing

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/**
 * Bluetooth Classic (Serial Port Profile), jen Android (docs/47 kap. 5.2). Pracuje jen se zařízeními spárovanými v
 * systému, v okolí se nehledá. Do logu nikdy adresa, název ani text výjimky.
 */
@SuppressLint("MissingPermission") // BLUETOOTH_CONNECT ověřuje služba a UI; odebrání řeší `SecurityException`
internal class SppTransport(private val kontext: Context, logger: Logger? = null) : TransportTisku {
    private val log = logger?.withTag(Tagy.TISK)

    /** Vlákna pro blokující volání socketu; žijí s procesem, aby je zrušení volajícího neneslo s sebou. */
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val druh = DruhPripojeni.SPP

    /** Jeden snímek spárovaných zařízení; [trvaniMs] se nevyužije. */
    override fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>> = flow {
        emit(TrideniSpp.kandidati(sparovana()))
    }.flowOn(Dispatchers.IO)

    private fun sparovana(): List<ZarizeniSpp> = try {
        adapter()?.bondedDevices.orEmpty()
            .filter { it.type != BluetoothDevice.DEVICE_TYPE_LE }
            .map { d ->
                ZarizeniSpp(
                    adresa = d.address,
                    nazev = d.name.orEmpty(),
                    major = d.bluetoothClass?.majorDeviceClass,
                    maSpp = d.uuids?.any { it.uuid == SPP } == true,
                )
            }
    } catch (e: SecurityException) {
        log?.w { "Tisk: spárovaná zařízení ${e::class.simpleName}" }
        throw e // UI ukáže chybu, ne „žádná spárovaná“
    }

    @Suppress("ReturnCount") // odebrané oprávnění, nespárované zařízení a připojení
    override suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni {
        val zarizeni = try {
            withContext(Dispatchers.IO) { najdi(p.adresa) }
        } catch (e: SecurityException) {
            return VysledekPripojeni.Chyba(e::class.simpleName ?: "SecurityException")
        } ?: return VysledekPripojeni.Nekompatibilni // zrušené spárování: text radí ho zkontrolovat
        // mimo `withContext`: po připojení už nesmí být místo, kde by zrušení hotové spojení zahodilo
        return pripojSpp(io, { SocketAndroid(novySocket(zarizeni, it)) }, log)
    }

    private fun adapter(): BluetoothAdapter? = kontext.getSystemService(BluetoothManager::class.java)?.adapter

    /** Jen mezi spárovanými: cizí adresa v profilu nevyvolá párování. */
    private fun najdi(adresa: String): BluetoothDevice? {
        if (!BluetoothAdapter.checkBluetoothAddress(adresa)) return null
        return adapter()?.bondedDevices.orEmpty().firstOrNull { it.address == adresa }
    }

    private fun novySocket(zarizeni: BluetoothDevice, zabezpecene: Boolean): BluetoothSocket = if (zabezpecene) {
        zarizeni.createRfcommSocketToServiceRecord(SPP)
    } else {
        zarizeni.createInsecureRfcommSocketToServiceRecord(SPP)
    }

    @SuppressLint("MissingPermission")
    private class SocketAndroid(private val socket: BluetoothSocket) : SocketSpp {
        override fun connect() = socket.connect()

        override fun write(bajty: ByteArray) {
            val vystup = socket.outputStream ?: throw IOException()
            vystup.write(bajty)
            vystup.flush()
        }

        override fun dostupne(): Int = socket.inputStream?.available() ?: throw IOException()

        override fun precti(cil: ByteArray, max: Int): Int {
            val vstup = socket.inputStream ?: throw IOException()
            val n = vstup.read(cil, 0, max)
            if (n < 0) throw IOException()
            return n
        }

        override fun close() = socket.close()
    }

    private companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
