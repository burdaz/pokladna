package cz.ok3nko.eet.odesilani

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.Test
import kotlin.test.assertEquals

/** `popisSite` se skutečnými výjimkami JDK (B7, docs/20 kap. 3.2): `message` jen u povolených typů. */
class PopisSiteJvmTest {

    @Test
    fun povoleneTypyJdkSeZpravou() {
        assertEquals("UnknownHostException: pg.trzbyeet.gov.cz", popisSite(UnknownHostException("pg.trzbyeet.gov.cz")))
        assertEquals("ConnectException: Connection refused", popisSite(ConnectException("Connection refused")))
        assertEquals("NoRouteToHostException: No route", popisSite(NoRouteToHostException("No route")))
        assertEquals("SocketTimeoutException: Read timed out", popisSite(SocketTimeoutException("Read timed out")))
    }

    @Test
    fun ostatniTypyJenJmeno() {
        assertEquals("SocketException", popisSite(SocketException("Connection reset by peer CZ00000019")))
        assertEquals("SSLHandshakeException", popisSite(SSLHandshakeException("PKIX path TAJNE")))
        assertEquals(
            "IOException<SSLHandshakeException",
            popisSite(IOException("unexpected end of stream on http://127.0.0.1/", SSLHandshakeException("x"))),
        )
    }
}
