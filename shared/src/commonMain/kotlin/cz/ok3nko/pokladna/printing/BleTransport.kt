package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * Inzerát zařízení v okolí, nezávislý na BLE knihovně. `toString` bez adresy a názvu.
 *
 * @property sluzby inzerovaná UUID služeb (jakákoli velikost písmen)
 */
class InzeratBle(val adresa: String, val nazev: String?, val rssi: Int?, val sluzby: List<String>) {
    override fun toString() = "InzeratBle(sluzeb=${sluzby.size})"
}

/** Co BLE transport potřebuje od platformy (Android: Kable nad `BluetoothDevice`); oddělené kvůli testům. */
interface PlatformaBle {
    /**
     * Inzeráty v okolí, dokud se sběr nezruší; zrušení sken zastaví. Chybu (oprávnění, vypnutý Bluetooth) hlásí
     * výjimkou toku.
     */
    fun inzeraty(): Flow<InzeratBle>

    /**
     * Zařízení z profilu, ještě nepřipojené; `null` = adresa v profilu není platná. Smí krátce hledat (typ adresy
     * zná až inzerát), musí jít zrušit. Chyba = výjimka.
     */
    suspend fun periferie(p: ProfilTiskarny): PeriferieBle?
}

/** Jedno zařízení BLE. Chyby = výjimky (i `RuntimeException` knihovny); transport je převede. */
interface PeriferieBle {
    /** Připojí se a projde služby. [mtu] = vyžádat větší MTU (`null` = nechat výchozí 23). */
    suspend fun pripoj(mtu: Int?)

    /**
     * `false` = spojení se rozpadlo. Jen pro platformu, kde zápis po odpojení nehlásí chybu (iOS); jinde `true`,
     * chybu nese sám [zapis].
     */
    val spojena: Boolean get() = true

    fun charakteristiky(): List<GattCharakteristika>

    /** Nejdelší zápis daného typu (Android: MTU − 3). */
    suspend fun maxZapis(sOdezvou: Boolean): Int

    /** Android: priorita spojení HIGH (kratší interval); `false` = nešlo nebo platforma neumí. */
    fun vysokaPriorita(): Boolean

    /** Vyjednané MTU, jen do logu; `null` = neznámo. */
    val mtu: Int?

    suspend fun zapis(cil: BleCil, data: ByteArray)

    /** Odpojí a uvolní. */
    suspend fun zavri()
}

/** Chyba BLE spojení nebo zápisu (obyčejná výjimka: služba z ní udělá „přerušeno“). Nenese text. */
class ChybaSpojeniBle : Exception()

/**
 * Bluetooth LE (GATT) podle docs/47 kap. 5.1: sken pro výběr, připojení k uložené tiskárně, výběr charakteristiky
 * ([VyberCharakteristiky]), priorita spojení HIGH. Do logu jen počty, typy a MTU, nikdy adresa, název ani data.
 */
class BleTransport(private val platforma: PlatformaBle, logger: Logger? = null) : TransportTisku {
    private val log = logger?.withTag(Tagy.TISK)

    /** Běžící hledání; [zastavHledani] je ukončí před připojením. */
    private val hledani = MutableStateFlow<Set<Job>>(emptySet())

    override val druh = DruhPripojeni.BLE

    /**
     * Zařízení v okolí po dobu [trvaniMs], nejvýš [SberKandidatu.MAX]. Skrytá jsou zařízení bez názvu, kromě těch se
     * známou tiskovou službou. Kandidát se známou službou je „pravděpodobně tiskárna“ (B1).
     */
    override fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>> = callbackFlow {
        val sber = SberKandidatu()
        // co UI ukazuje; inzeráty jen se signálem (desítky za sekundu) seznam znovu neposílají
        var poslano: List<Triple<String, String, Boolean>>? = null
        val sken = launch {
            withTimeoutOrNull(trvaniMs) {
                platforma.inzeraty().collect { i ->
                    val tiskarna = i.sluzby.any(VyberCharakteristiky::jeZnamaSluzba)
                    val nazev = ocistiNazev(i.nazev.orEmpty())
                    if (nazev.isNotEmpty() || tiskarna || sber.zna(i.adresa)) {
                        val seznam = sber.pridej(druh, i.adresa, nazev, i.rssi, tiskarna)
                        val otisk = seznam.map { Triple(it.adresa, it.nazev, it.pravdepodobneTiskarna) }
                        if (otisk != poslano) {
                            poslano = otisk
                            send(seznam)
                        }
                    }
                }
            }
        }
        // zastavení ([zastavHledani]) ruší jen sken: sběratel dostane běžný konec toku, ne zrušení; chyba skenu
        // dojde jako výjimka
        sken.invokeOnCompletion { pricina -> channel.close(pricina?.takeUnless { it is CancellationException }) }
        hledani.update { it + sken }
        awaitClose {
            hledani.update { it - sken }
            sken.cancel()
        }
    }.conflate()

    /** Zastaví hledání v tomto procesu (Android doporučuje nehledat při připojování, docs/47 kap. 5.2). */
    override suspend fun zastavHledani() {
        val bezici = hledani.value
        bezici.forEach { it.cancel() }
        bezici.forEach { it.join() }
    }

    @Suppress("ReturnCount") // neplatná adresa, nespojeno, bez cíle a úspěch
    override suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni {
        zastavHledani()
        val periferie = try {
            platforma.periferie(p)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Tisk: BLE zařízení (${e::class.simpleName})" }
            return VysledekPripojeni.Chyba(e::class.simpleName ?: "Exception")
        } ?: return VysledekPripojeni.Nekompatibilni
        var predano = false
        try {
            // výchozí blok 20 B se vejde do MTU 23; větší jen po „Zrychlit tisk“ a ověří ho zkušební tisk
            val mtu = if (p.paketB > ProfilTiskarny.PAKET_BLE) minOf(p.paketB + HLAVICKA_ATT, MTU_MAX) else null
            periferie.pripoj(mtu)
            val cil = VyberCharakteristiky.vyber(periferie.charakteristiky(), p.ble)
            if (cil == null) {
                log?.w { "Tisk: BLE bez zapisovatelné charakteristiky" }
                return VysledekPripojeni.Nekompatibilni
            }
            val priorita = periferie.vysokaPriorita()
            val max = periferie.maxZapis(cil.sOdezvou)
            log?.i {
                "Tisk: BLE spojeno (mtu=${periferie.mtu ?: "?"}, vyzadano=${mtu ?: "ne"}, maxZapisB=$max, " +
                    "sOdezvou=${cil.sOdezvou}, priorita=${if (priorita) "HIGH" else "ne"})"
            }
            predano = true
            return VysledekPripojeni.Ok(PripojeniBle(periferie, cil), cil, max, zabezpecene = null)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log?.w { "Tisk: BLE připojení (${e::class.simpleName})" }
            return VysledekPripojeni.Nedostupna
        } finally {
            if (!predano) zavriTise(periferie)
        }
    }

    private suspend fun zavriTise(periferie: PeriferieBle) = withContext(NonCancellable) {
        withTimeoutOrNull(ZAVRENI_MS) {
            try {
                periferie.zavri()
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                log?.w { "Tisk: BLE zavření (${e::class.simpleName})" }
            }
        }
    }

    /** Otevřené spojení; z tiskárny se nečte ([prijem] `null`, docs/47 kap. 13.4). */
    private inner class PripojeniBle(private val periferie: PeriferieBle, private val cil: BleCil) : PripojeniTisku {
        override val spojeno: Boolean get() = periferie.spojena

        override suspend fun zapis(blok: ByteArray) {
            val chyba = try {
                // bez odezvy se čeká jen na předání do zásobníku; s odezvou nejvýš 5 s (docs/47 kap. 5.1)
                withTimeoutOrNull(ZAPIS_MS) { periferie.zapis(cil, blok) }
                    .let { if (it == null) "bez odezvy do ${ZAPIS_MS / MS_NA_S} s" else null }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                e::class.simpleName
            }
            if (chyba != null) {
                log?.w { "Tisk: BLE zápis ($chyba)" }
                throw ChybaSpojeniBle()
            }
        }

        override suspend fun zavri() {
            try {
                periferie.zavri()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                throw ChybaSpojeniBle()
            }
        }
    }

    companion object {
        /** Hlavička ATT zápisu: MTU = blok + 3. */
        const val HLAVICKA_ATT = 3

        /** Největší MTU podle specifikace (Android 14+ žádá vždy toto). */
        const val MTU_MAX = 517

        /** Hledání ve výběru tiskárny (docs/47 kap. 5.3). */
        const val HLEDANI_MS = 8_000L

        /** Nejdelší čekání na jeden zápis; limit knihovny na platformě musí být delší, aby rozhodl tento. */
        internal const val ZAPIS_MS = 5_000L
        private const val ZAVRENI_MS = 5_000L
        private const val MS_NA_S = 1_000L
    }
}
