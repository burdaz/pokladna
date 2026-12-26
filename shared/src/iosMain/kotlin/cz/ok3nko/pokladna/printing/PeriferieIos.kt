package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import com.juul.kable.DiscoveredCharacteristic
import com.juul.kable.Peripheral
import com.juul.kable.PeripheralBuilder
import com.juul.kable.State
import com.juul.kable.WriteType
import com.juul.kable.indicate
import com.juul.kable.notify
import com.juul.kable.write
import com.juul.kable.writeWithoutResponse
import kotlin.time.Duration.Companion.seconds

/**
 * Jak dlouho Kable čeká na volné místo pro zápis bez odezvy. Po vypršení jen varuje a zapíše i do plné fronty (iOS
 * blok tiše zahodí), výchozích 30 ms je k tomu nebezpečně málo. Musí být **delší než** `BleTransport.ZAPIS_MS`,
 * aby dřív rozhodl jeho limit a zápis skončil chybou.
 */
internal val CEKANI_NA_VOLNO_KABLE = 10.seconds

/** Co [PeriferieIos] potřebuje od Kable `Peripheral` (test ji nahradí bez CoreBluetooth). */
internal interface PeriferieKable {
    /** Stav Kable je `Connected`. */
    val spojena: Boolean

    /** Připojí se a projde služby. */
    suspend fun pripoj()

    fun charakteristiky(): List<GattCharakteristika>

    suspend fun maxZapis(sOdezvou: Boolean): Int

    suspend fun zapis(cil: BleCil, data: ByteArray)

    suspend fun zavri()
}

/**
 * Jedna periferie na iOS; MTU vyjednává systém.
 *
 * Kable po odpojení spojení ani služby nenuluje a zápis bez odezvy do odpojené periferie CoreBluetooth tiše zahodí.
 * Proto se stav spojení ověřuje před každým zápisem i po něm (a [spojena] ho hlásí službě na konci dotisku).
 */
internal class PeriferieIos(private val kable: PeriferieKable) : PeriferieBle {
    override val spojena: Boolean get() = kable.spojena

    override suspend fun pripoj(mtu: Int?) = kable.pripoj()

    override fun charakteristiky(): List<GattCharakteristika> = kable.charakteristiky()

    /**
     * S odezvou CoreBluetooth hlásí i 512 bez ohledu na MTU a delší data jdou dlouhým zápisem, který tiskárna nemusí
     * umět; hodnota bez odezvy odpovídá MTU − 3 (docs/47 kap. 13.7).
     */
    override suspend fun maxZapis(sOdezvou: Boolean): Int {
        val bezOdezvy = kable.maxZapis(sOdezvou = false)
        return if (sOdezvou) minOf(kable.maxZapis(sOdezvou = true), bezOdezvy) else bezOdezvy
    }

    override fun vysokaPriorita(): Boolean = false

    override val mtu: Int? get() = null

    override suspend fun zapis(cil: BleCil, data: ByteArray) {
        overSpojeni()
        kable.zapis(cil, data)
        overSpojeni()
    }

    override suspend fun zavri() = kable.zavri()

    private fun overSpojeni() {
        if (!kable.spojena) throw ChybaSpojeniBle()
    }
}

/** Kable `Peripheral` vzniká až při připojení. */
internal class PeriferieKableIos(
    private val vytvor: (PeripheralBuilder.() -> Unit) -> Peripheral,
    private val log: Logger?,
) : PeriferieKable {
    private var periferie: Peripheral? = null
    private var objevene: List<DiscoveredCharacteristic> = emptyList()

    override val spojena: Boolean get() = periferie?.state?.value is State.Connected

    override suspend fun pripoj() {
        val nova = vytvor {
            logging(logovaniKable(log))
            writeWithoutResponseTimeout = CEKANI_NA_VOLNO_KABLE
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

    override suspend fun maxZapis(sOdezvou: Boolean): Int = pripojena().maximumWriteValueLengthForType(typ(sOdezvou))

    override suspend fun zapis(cil: BleCil, data: ByteArray) {
        val c = objevene.firstOrNull {
            it.serviceUuid.toString().equals(cil.sluzba, ignoreCase = true) &&
                it.characteristicUuid.toString().equals(cil.charakteristika, ignoreCase = true)
        } ?: throw ChybaSpojeniBle()
        pripojena().write(c, data, typ(cil.sOdezvou))
    }

    override suspend fun zavri() {
        val p = periferie ?: return
        try {
            p.disconnect()
        } finally {
            p.close()
        }
    }

    private fun pripojena(): Peripheral = periferie ?: throw ChybaSpojeniBle()

    private fun typ(sOdezvou: Boolean) = if (sOdezvou) WriteType.WithResponse else WriteType.WithoutResponse
}
