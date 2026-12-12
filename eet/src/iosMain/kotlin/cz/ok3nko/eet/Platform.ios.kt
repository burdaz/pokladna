package cz.ok3nko.eet

import cz.ok3nko.eet.transport.POJISTKA_S
import cz.ok3nko.eet.transport.eetDarwin
import cz.ok3nko.eet.transport.eetVyzva
import cz.ok3nko.eet.transport.eetZaklad
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

internal actual fun defaultHttpClient(): HttpClient = HttpClient(Darwin) {
    eetZaklad()
    engine {
        configureSession { eetDarwin() }
        configureRequest { setTimeoutInterval(POJISTKA_S) }
        handleChallenge(eetVyzva) // výzva 401 by jinak zopakovala POST; ServerTrust beze změny
    }
    // bez usePreconfiguredSession (docs/19 kap. 3.3)
}

actual fun epochSecondsNow(): Long = NSDate().timeIntervalSince1970.toLong()
