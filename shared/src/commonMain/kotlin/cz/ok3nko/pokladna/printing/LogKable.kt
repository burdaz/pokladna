package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import com.juul.kable.logs.LogEngine
import com.juul.kable.logs.Logging

/** Identifikátor periferie v logu Kable místo adresy (Android MAC, iOS UUID). */
internal const val IDENTIFIKATOR_LOGU_KABLE = "tiskarna"

/** Logování Kable na obou platformách: jen varování, bez adresy (pevný identifikátor) a bez dat. */
internal fun logovaniKable(log: Logger?): Logging.() -> Unit = {
    level = Logging.Level.Warnings
    identifier = IDENTIFIKATOR_LOGU_KABLE
    engine = EngineKable(log)
}

/** Varování Kable do logu aplikace (Kermit s redakcí): jen text zprávy a typ výjimky, nikdy její text. */
internal class EngineKable(private val log: Logger?) : LogEngine {
    override fun verbose(throwable: Throwable?, tag: String, message: String) = Unit

    override fun debug(throwable: Throwable?, tag: String, message: String) = Unit

    override fun info(throwable: Throwable?, tag: String, message: String) = Unit

    override fun warn(throwable: Throwable?, tag: String, message: String) = zapis(throwable, message)

    override fun error(throwable: Throwable?, tag: String, message: String) = zapis(throwable, message)

    override fun assert(throwable: Throwable?, tag: String, message: String) = zapis(throwable, message)

    private fun zapis(throwable: Throwable?, message: String) {
        // Kable na iOS varuje při každém hledání bez filtru služeb; tiskárny službu inzerovat nemusí, filtr nejde
        if (HLEDANI_BEZ_FILTRU in message) return
        log?.w { "Kable: ${message.take(MAX_ZPRAVA)}${throwable?.let { " (${it::class.simpleName})" }.orEmpty()}" }
    }

    private companion object {
        const val MAX_ZPRAVA = 200
        const val HLEDANI_BEZ_FILTRU = "populate the serviceUUIDs parameter"
    }
}
