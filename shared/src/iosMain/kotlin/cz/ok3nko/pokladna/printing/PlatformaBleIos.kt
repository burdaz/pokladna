package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import com.juul.kable.DiscoveredCharacteristic
import com.juul.kable.Peripheral
import com.juul.kable.PeripheralBuilder
import com.juul.kable.PlatformAdvertisement
import com.juul.kable.Scanner
import com.juul.kable.WriteType
import com.juul.kable.indicate
import com.juul.kable.notify
import com.juul.kable.write
import com.juul.kable.writeWithoutResponse
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

/** Kable staví `CBCentralManager` už při konstrukci `Scanner`, proto se vytváří jen po akci obsluhy. */
internal fun skenerKable(log: Logger?): Scanner<PlatformAdvertisement> = Scanner { logging(logovaniKable(log)) }

/**
 * BLE na iPhonu přes Kable nad CoreBluetooth (docs/47 kap. 5.1, docs/53 kap. 6.2, 6.4). Adresa profilu je UUID,
 * které systém přidělil periferii na tomto telefonu. Konstruktor CoreBluetooth nepoužije. Logování Kable jen
 * varování, bez identifikátoru.
 *
 * Kable stav svého centrálu nezveřejňuje a centrál musí být zapnutý dřív, než vznikne periferie; na to čeká jen
 * hledání. Proto se před připojením **nejdřív krátce hledá** (jako na Androidu) a `retrievePeripherals`
 * (`Peripheral(uuid)`) je až záloha, když tiskárna neinzeruje.
 *
 * @param skener továrna na hledání Kable (test ověří, že vzniká jen po akci obsluhy)
 */
internal class PlatformaBleIos(
    private val central: CentralBluetooth,
    logger: Logger? = null,
    private val skener: (Logger?) -> Scanner<PlatformAdvertisement> = ::skenerKable,
) : PlatformaBle {
    private val log = logger?.withTag(Tagy.TISK)

    override fun inzeraty(): Flow<InzeratBle> {
        sledujRadio()
        return skener(log).advertisements.map { it.inzerat() }
    }

    override suspend fun periferie(p: ProfilTiskarny): PeriferieBle? {
        val id = uuid(p.adresa) ?: return null
        sledujRadio()
        val inzerat = najdi(id)
        // neznámé UUID vyhodí `NoSuchElementException` až při připojení: tiskárna je nedostupná
        val vytvor: (Nastaveni) -> Peripheral = if (inzerat != null) {
            { n: Nastaveni -> Peripheral(inzerat, n) }
        } else {
            { n: Nastaveni -> Peripheral(id, n) }
        }
        return PeriferieIos(vytvor, log)
    }

    /** Stav rádia pro UI (vypnutý Bluetooth); jen když systém nebude dotaz na oprávnění ukazovat. */
    private fun sledujRadio() {
        if (central.opravneni() == OpravneniBt.POVOLENO) central.zajisti()
    }

    private fun uuid(adresa: String): Uuid? = try {
        Uuid.parse(adresa)
    } catch (@Suppress("SwallowedException") e: IllegalArgumentException) {
        null
    }

    /** Krátké hledání podle UUID; `null` = nenalezeno včas nebo hledání selhalo. */
    private suspend fun najdi(id: Uuid): PlatformAdvertisement? = try {
        withTimeoutOrNull(HLEDANI_ADRESY_MS) {
            skener(log).advertisements.firstOrNull { it.identifier == id }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Tisk: BLE hledání podle UUID (${e::class.simpleName})" }
        null
    }

    private fun PlatformAdvertisement.inzerat() =
        InzeratBle(identifier.toString(), name, rssi, uuids.map { it.toString() })

    private companion object {
        const val HLEDANI_ADRESY_MS = 5_000L
    }
}

/** Nastavení Kable `Peripheral` (logování, čekání na volné místo pro zápis). */
private typealias Nastaveni = PeripheralBuilder.() -> Unit

/** Jedna periferie; Kable `Peripheral` vzniká až při připojení. MTU na iOS vyjednává systém. */
private class PeriferieIos(private val vytvor: (Nastaveni) -> Peripheral, private val log: Logger?) : PeriferieBle {
    private var periferie: Peripheral? = null
    private var objevene: List<DiscoveredCharacteristic> = emptyList()

    override suspend fun pripoj(mtu: Int?) {
        val nova = vytvor {
            logging(logovaniKable(log))
            // výchozích 30 ms Kable po vypršení zapíše i do plného bufferu a iOS by data zahodil
            writeWithoutResponseTimeout = CEKANI_NA_VOLNO
        }
        periferie = nova
        nova.connect() // včetně discovery
        objevene = nova.services.value.orEmpty().flatMap { it.characteristics }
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

    override fun vysokaPriorita(): Boolean = false

    override val mtu: Int? get() = null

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

    private companion object {
        /** Kratší než limit zápisu v `BleTransport` (5 s). */
        val CEKANI_NA_VOLNO = 2.seconds
    }
}
