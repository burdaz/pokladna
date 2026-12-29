package cz.ok3nko.pokladna.zkouska

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.log.Logovani

/**
 * Logger zkušebního grafu na iPhonu (docs/56 Q7 A): píše do logu procesu, který sdílí s ostrou evidencí, a každý řádek
 * označí tagem `Zkouska.…`. Volající tag uvádějí výslovně, proto nestačí `withTag`.
 */
internal fun loggerZkousky(logovani: Logovani): Logger = Logger(
    StaticConfig(minSeverity = logovani.minUroven, logWriterList = logovani.writery.map(::ZnackovaciWriter)),
    "",
)

internal class ZnackovaciWriter(private val cil: LogWriter) : LogWriter() {
    override fun isLoggable(tag: String, severity: Severity): Boolean = cil.isLoggable(oznac(tag), severity)

    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) =
        cil.log(severity, message, oznac(tag), throwable)

    private fun oznac(tag: String): String = when (tag) {
        "", TAG_ZKOUSKY -> TAG_ZKOUSKY
        else -> "$TAG_ZKOUSKY.$tag"
    }
}
