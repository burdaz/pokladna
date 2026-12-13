@file:OptIn(ExperimentalAtomicApi::class, DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.core.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.time.Clock

/**
 * Neblokující předsazení před souborový writer (kermit-io `RollingFileLogWriter`).
 *
 * Proč (ověřeno ve zdroji kermit-io 2.2.1): `RollingFileLogWriter.log()` posílá do kanálu o kapacitě
 * 64 přes `trySendBlocking`. Zapisovací korutina chytá jen `IOException`; jiná výjimka (i `IOException`
 * z `metadataOrNull` mimo `try`) ji ukončí a od té chvíle by každé volání `log()` po zaplnění kanálu
 * zablokovalo volající vlákno navždy (i hlavní vlákno UI). Tady se proto zprávy jen `trySend`-ují do
 * vlastní fronty; plná fronta = zpráva se zahodí a započítá ([zahozeneZpravy]); na místo mezery se pak
 * zapíše řádek `zahozeno N zpráv logu`. Do souboru je předává
 * jediné vlastní vlákno – zablokuje-li se, blokuje jen sebe.
 *
 * Řádek (čas, úroveň, tag) se sestaví už při volání, takže čas odpovídá okamžiku události, ne zápisu:
 * `2026-12-12T09:15:30.123Z Info: (Fronta) zpráva`. Vnitřní writer musí zapisovat zprávu beze změny
 * (`SimpleFormatter`, `prependTimestamp = false`).
 *
 * Log je best-effort: při ukončení procesu se ztratí obsah obou front (≤ [kapacita] + 64 zpráv);
 * pravdou jsou data v DB.
 *
 * Známé omezení kermit-io 2.2.1: při `IOException` (zamčené zařízení, plný disk, chybějící adresář)
 * a při chybě rotace píše `println`/`printStackTrace` na standardní výstup – v release tak do Logcatu
 * (Android) / stderr (iOS) jde text výjimky s cestou k souboru logu. Obsah zpráv logu se tam nedostane.
 */
internal class NeblokujiciLogWriter(
    private val cil: LogWriter,
    private val hodiny: Clock,
    kapacita: Int = KAPACITA,
) : LogWriter() {
    private class Zaznam(val severity: Severity, val radek: String)

    private val fronta = Channel<Zaznam>(kapacita)
    private val zahozenoOdHlaseni = AtomicLong(0)
    private val zahozenoCelkem = AtomicLong(0)
    private val vlakno = newSingleThreadContext("pokladna-log")
    private val scope = CoroutineScope(vlakno + SupervisorJob())

    /** Počet zpráv zahozených kvůli plné frontě od vytvoření. */
    val zahozeneZpravy: Long get() = zahozenoCelkem.load()

    init {
        val prace = scope.launch {
            for (z in fronta) predej(z.severity, z.radek)
        }
        prace.invokeOnCompletion { vlakno.close() }
    }

    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
        val ted = hodiny.now().toEpochMilliseconds()
        // značka o zahozených zprávách jde do fronty na místo mezery, jakmile je ve frontě místo
        // (exchange + vrácení při neúspěchu: dvě vlákna nikdy nenahlásí tytéž zahozené zprávy)
        val cekajici = zahozenoOdHlaseni.exchange(0)
        if (cekajici > 0) {
            val znacka = radek(ted, Severity.Warn, Tagy.LOG, "zahozeno $cekajici zpráv logu (plná fronta)")
            if (fronta.trySend(Zaznam(Severity.Warn, znacka)).isFailure) zahozenoOdHlaseni.fetchAndAdd(cekajici)
        }
        val text = if (throwable == null) message else "$message\n${throwable::class.simpleName}"
        if (fronta.trySend(Zaznam(severity, radek(ted, severity, tag, text))).isFailure) {
            zahozenoOdHlaseni.fetchAndIncrement()
            zahozenoCelkem.fetchAndIncrement()
        }
    }

    /** Ve frontě čekají zprávy (testy). */
    internal fun frontaMaZpravy(): Boolean = !fronta.isEmpty

    /** Ukončí předávání (testy). Zprávy ve frontě se ještě předají; vlákno skončí po nich. */
    fun zavri() {
        fronta.close()
    }

    private fun radek(epochMs: Long, severity: Severity, tag: String, zprava: String): String = buildString {
        append(UtcCas.iso(epochMs))
        append(' ').append(severity.name).append(": ")
        if (tag.isNotEmpty()) append('(').append(tag).append(") ")
        append(zprava)
    }

    // Záměrně obecně a bez použití výjimky: jsme logger, nemáme kam chybu zapsat; zahození se jen spočítá.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun predej(severity: Severity, radek: String) {
        try {
            cil.log(severity, radek, "", null)
        } catch (e: Exception) {
            // nemáme kam logovat (jsme logger); zpráva se ztratí, vlákno pokračuje
            zahozenoCelkem.fetchAndIncrement()
        }
    }

    companion object {
        const val KAPACITA = 256
    }
}
