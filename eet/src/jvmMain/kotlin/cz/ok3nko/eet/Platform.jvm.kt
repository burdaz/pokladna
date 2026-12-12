package cz.ok3nko.eet

import cz.ok3nko.eet.transport.eetOkHttp
import cz.ok3nko.eet.transport.eetZaklad
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

internal actual fun defaultHttpClient(): HttpClient = HttpClient(OkHttp) {
    eetZaklad()
    engine { config { eetOkHttp() } } // ne preconfigured: Ktor by ho přepsal (docs/19 F2)
}

actual fun epochSecondsNow(): Long = System.currentTimeMillis() / 1000
