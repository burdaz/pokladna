package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * To, co tisk z RFCOMM socketu potřebuje; oddělené kvůli testům bez Bluetooth. Všechna volání blokují. [close] smí
 * přijít z jiného vlákna, musí uvolnit zablokované [connect] a [write] a po něm obě hodí `IOException`.
 */
internal interface SocketSpp {
    fun connect()

    /** `write` + `flush`. */
    fun write(bajty: ByteArray)

    /** `InputStream.available()`: kolik bajtů jde přečíst bez blokování; po odpojení protistrany 0. */
    fun dostupne(): Int

    /** Přečte nejvýš [max] bajtů do [cil] (jen při `dostupne() > 0`), vrací počet; konec proudu = `IOException`. */
    fun precti(cil: ByteArray, max: Int): Int

    fun close()
}

/**
 * Blokující [blok] na vláknu [this]. Zrušení volajícího nečeká na jeho konec: spustí [uvolni] (zavření socketu), které
 * blokující volání přeruší. I [uvolni] běží na vláknu [this], protože se samo může zaseknout. Spustí se i tehdy, když
 * [blok] uspěl, ale výsledek zrušení zahodilo.
 */
private suspend fun CoroutineScope.blokujici(uvolni: () -> Unit, blok: () -> Unit) {
    currentCoroutineContext().ensureActive()
    suspendCancellableCoroutine { pokracovani ->
        pokracovani.invokeOnCancellation { launch { uvolni() } }
        launch {
            if (!pokracovani.isActive) return@launch
            try {
                blok()
                pokracovani.resume(Unit) { _, _, _ -> launch { uvolni() } }
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                // výjimku dostane volající; po zrušení se zahodí
                pokracovani.resumeWithException(e)
            }
        }
    }
}

/** Zavření, které nesmí nic hodit (běží i z obsluhy zrušení). */
private fun SocketSpp.zavriTise(log: Logger?) {
    try {
        close()
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Tisk: zavření socketu (${e::class.simpleName})" }
    }
}

/**
 * Připojí nejdřív zabezpečený socket a po `IOException` jednou nezabezpečený. Po zrušení se další pokus nedělá a nic
 * otevřeného nezůstane. [io] musí mít vlákna, která smějí blokovat.
 *
 * @param novy `true` = zabezpečený socket
 */
@Suppress("ReturnCount") // úspěch, zamítnuté oprávnění a oba neúspěchy
internal suspend fun pripojSpp(io: CoroutineScope, novy: (Boolean) -> SocketSpp, log: Logger?): VysledekPripojeni {
    for (zabezpecene in listOf(true, false)) {
        currentCoroutineContext().ensureActive()
        var socket: SocketSpp? = null
        var predano = false
        try {
            val s = novy(zabezpecene)
            socket = s
            io.blokujici(uvolni = { s.zavriTise(log) }) { s.connect() }
            predano = true
            return VysledekPripojeni.Ok(
                spojeni = PripojeniSpp(io, s, log),
                zjistenyBle = null,
                maxZapisB = ProfilTiskarny.PAKET_MAX,
                zabezpecene = zabezpecene,
            )
        } catch (e: IOException) {
            log?.w { "Tisk: SPP připojení ${e::class.simpleName} (zabezpecene=$zabezpecene)" }
        } catch (e: SecurityException) {
            return VysledekPripojeni.Chyba(e::class.simpleName ?: "SecurityException")
        } finally {
            // další pokus až po zavření; po zrušení se na zavření nečeká (`join` hned skončí)
            if (!predano) socket?.let { s -> io.launch { s.zavriTise(log) }.join() }
        }
    }
    currentCoroutineContext().ensureActive()
    return VysledekPripojeni.Nedostupna
}

/**
 * Otevřené SPP spojení. Čte se jen potvrzení konce úlohy ([prijem]): `available()` a nejvýš 64 B najednou, takže se
 * nikdy neblokuje na prázdném proudu.
 */
internal class PripojeniSpp(private val io: CoroutineScope, private val socket: SocketSpp, private val log: Logger?) :
    PripojeniTisku {
    override val prijem: PrijemTisku = object : PrijemTisku {
        /** Jako [zapis]: zrušení zavře socket, [SecurityException] znamená odebrané oprávnění. */
        override suspend fun precti(cil: ByteArray): Int {
            var n = 0
            try {
                io.blokujici(uvolni = { socket.zavriTise(log) }) {
                    val k = socket.dostupne()
                    n = if (k > 0) socket.precti(cil, minOf(k, cil.size, MAX_PRECTENI_B)) else 0
                }
            } catch (@Suppress("SwallowedException") e: SecurityException) {
                throw ZapisOdmitnut()
            }
            return n
        }
    }

    /** Zrušení (watchdog) zavře socket, jinak by blokující zápis nešel přerušit. */
    override suspend fun zapis(blok: ByteArray) {
        try {
            io.blokujici(uvolni = { socket.zavriTise(log) }) { socket.write(blok) }
        } catch (@Suppress("SwallowedException") e: SecurityException) {
            throw ZapisOdmitnut()
        }
    }

    /** Zavírání běží mimo volajícího: jeho zrušení (timeout služby) ukončí jen čekání. */
    override suspend fun zavri() {
        io.launch { socket.zavriTise(log) }.join()
    }

    private companion object {
        const val MAX_PRECTENI_B = 64
    }
}
