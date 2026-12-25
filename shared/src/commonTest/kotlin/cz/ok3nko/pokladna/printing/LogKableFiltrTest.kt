package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import kotlin.test.Test
import kotlin.test.assertEquals

/** Z varování Kable se do logu nepropouští jen hlášení o hledání bez filtru služeb (docs/53 kap. 6.4). */
class LogKableFiltrTest {
    private val zpravy = mutableListOf<String>()
    private val engine = EngineKable(
        Logger(
            loggerConfigInit(
                object : LogWriter() {
                    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                        zpravy += message
                    }
                },
            ),
            "test",
        ),
    )

    @Test
    fun hledaniBezFiltruSluzebSeNeloguje() {
        engine.warn(
            null,
            "Kable/Scanner",
            "tiskarna According to Core Bluetooth documentation: \"The recommended practice is to populate the " +
                "serviceUUIDs parameter rather than leaving it nil.\"",
        )
        assertEquals(emptyList(), zpravy)
        engine.warn(null, "Kable", "tiskarna Timed out waiting for disconnect")
        assertEquals(listOf("Kable: tiskarna Timed out waiting for disconnect"), zpravy)
    }
}
