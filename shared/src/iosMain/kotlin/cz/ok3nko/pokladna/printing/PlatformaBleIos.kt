package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import com.juul.kable.Peripheral
import com.juul.kable.PlatformAdvertisement
import com.juul.kable.Scanner
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.Uuid

/** Kable staví `CBCentralManager` už při konstrukci `Scanner`, proto se vytváří jen po akci obsluhy. */
internal fun skenerKable(log: Logger?): Scanner<PlatformAdvertisement> = Scanner { logging(logovaniKable(log)) }

/** Periferie Kable z inzerátu, bez něj podle UUID; `Peripheral` (a tím centrál) vznikne až při připojení. */
internal fun periferieKableIos(inzerat: PlatformAdvertisement?, id: Uuid, log: Logger?): PeriferieKable =
    PeriferieKableIos(
        if (inzerat != null) {
            { nastaveni -> Peripheral(inzerat, nastaveni) }
        } else {
            // neznámé UUID vyhodí `NoSuchElementException` až při připojení: tiskárna je nedostupná
            { nastaveni -> Peripheral(id, nastaveni) }
        },
        log,
    )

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
 * @param periferieKable periferie z inzerátu, bez něj podle UUID (test ji nahradí); konstrukce nic nepřipojuje
 */
internal class PlatformaBleIos(
    private val central: CentralBluetooth,
    logger: Logger? = null,
    private val skener: (Logger?) -> Scanner<PlatformAdvertisement> = ::skenerKable,
    private val periferieKable: (PlatformAdvertisement?, Uuid, Logger?) -> PeriferieKable = ::periferieKableIos,
) : PlatformaBle {
    private val log = logger?.withTag(Tagy.TISK)

    override fun inzeraty(): Flow<InzeratBle> {
        sledujRadio()
        return skener(log).advertisements.map { it.inzerat() }
    }

    override suspend fun periferie(p: ProfilTiskarny): PeriferieBle? {
        val id = uuid(p.adresa) ?: return null
        sledujRadio()
        return PeriferieIos(periferieKable(najdi(id), id, log))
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
