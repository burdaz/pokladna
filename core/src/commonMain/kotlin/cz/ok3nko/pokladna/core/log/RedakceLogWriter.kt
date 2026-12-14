package cz.ok3nko.pokladna.core.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import kotlinx.coroutines.TimeoutCancellationException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Obaluje KAŽDÝ writer (soubor i Logcat/OSLog): zprávu i výjimku prožene [Redakce] a dál předá
 * jediný text s `throwable = null` – cílový writer tak výjimku sám nevypíše bez redakce.
 *
 * - zpráva: jeden řádek (escapované CR/LF), nejvýš 8 kB;
 * - výjimka na Warn a výš: celý stacktrace (16 kB, řádky s předponou `\t| `);
 *   na nižší úrovni jen `třída: zpráva`;
 * - `CancellationException` není chyba: úroveň nejvýš Info, bez stacktrace. Výjimka:
 *   `TimeoutCancellationException` (vypršel čas, např. odeslání) se loguje jako chyba.
 *
 * Chyba redakce nesmí shodit volajícího: místo zprávy se zapíše jen název třídy chyby.
 */
class RedakceLogWriter(private val cil: LogWriter) : LogWriter() {
    override fun isLoggable(tag: String, severity: Severity): Boolean = cil.isLoggable(tag, severity)

    // Obecný catch je záměrný: chyba redakce nesmí shodit volajícího (zapíše se jen název třídy chyby).
    @Suppress("TooGenericExceptionCaught")
    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
        val (uroven, text) = try {
            sestav(severity, message, throwable)
        } catch (e: Exception) {
            severity to "(redakce zprávy selhala: ${e::class.simpleName})"
        }
        cil.log(uroven, text, Redakce.escapuj(tag), null)
    }

    private fun sestav(severity: Severity, message: String, throwable: Throwable?): Pair<Severity, String> {
        val zprava = Redakce.zprava(message)
        return when {
            throwable == null -> severity to zprava

            throwable is CancellationException && throwable !is TimeoutCancellationException -> {
                val uroven = if (severity > Severity.Info) Severity.Info else severity
                uroven to "$zprava\n${Redakce.PREDPONA_STACKTRACE}zrušeno: ${throwable::class.simpleName}"
            }

            severity >= Severity.Warn -> severity to "$zprava\n${Redakce.stacktrace(throwable.stackTraceToString())}"

            else -> severity to "$zprava\n${Redakce.stacktrace(throwable.toString())}"
        }
    }
}
