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
import kotlin.test.assertFalse

/** `popisSite` se skutečnými výjimkami JDK (B7, docs/20 kap. 3.2): `message` jen u povolených typů. */
class PopisSiteJvmTest {

    @Test
    fun povoleneTypyJdkSeZpravou() {
        assertEquals("UnknownHostException: pg.trzbyeet.gov.cz", popisSite(UnknownHostException("pg.trzbyeet.gov.cz")))
        assertEquals("ConnectException: Connection refused", popisSite(ConnectException("Connection refused")))
        assertEquals("NoRouteToHostException: No route", popisSite(NoRouteToHostException("No route")))
        assertEquals("SocketTimeoutException: Read timed out", popisSite(SocketTimeoutException("Read timed out")))
    }

    /** Skutečný tvar zpráv Androidu (libcore `IoBridge.connect`): za „from“ je lokální IP a port zařízení. */
    @Test
    fun androidZpravaBezLokalniAdresy() {
        val lokalni = listOf("192.168.1.5", "43210", "fe80::1c2b:3cff:fe4d:5e6f", "wlan0")
        val pripady = mapOf(
            ConnectException(
                "failed to connect to pg.trzbyeet.gov.cz/1.2.3.4 (port 443) from /192.168.1.5 (port 43210) " +
                    "after 10000ms: isConnected failed: ECONNREFUSED (Connection refused)",
            ) to "ConnectException: failed to connect to pg.trzbyeet.gov.cz/1.2.3.4 (port 443)",
            SocketTimeoutException(
                "failed to connect to pg.trzbyeet.gov.cz/1.2.3.4 (port 443) from /192.168.1.5 (port 43210) after 10000ms",
            ) to "SocketTimeoutException: failed to connect to pg.trzbyeet.gov.cz/1.2.3.4 (port 443)",
            NoRouteToHostException(
                "failed to connect to pg.trzbyeet.gov.cz/2001:db8::10 (port 443) " +
                    "from /fe80::1c2b:3cff:fe4d:5e6f%wlan0 (port 43210) after 10000ms: isConnected failed: EHOSTUNREACH",
            ) to "NoRouteToHostException: failed to connect to pg.trzbyeet.gov.cz/2001:db8::10 (port 443)",
        )
        for ((e, ocekavano) in pripady) {
            val popis = popisSite(e)
            assertEquals(ocekavano, popis)
            lokalni.forEach { assertFalse(popis.contains(it), "$it v: $popis") }
        }
        // i jako příčina zabalená klientem (Ktor/OkHttp)
        val zabalena =
            IOException("x", ConnectException("failed to connect to h/1.2.3.4 (port 443) from /10.0.0.7 (port 5)"))
        assertFalse(popisSite(zabalena).contains("10.0.0.7"), popisSite(zabalena))
        // jiný oddělovač bílých znaků / velikost písmen
        assertEquals(
            "SocketTimeoutException: connect to h/1.2.3.4",
            popisSite(SocketTimeoutException("connect to h/1.2.3.4\tFROM\n/10.0.0.7 (port 5)")),
        )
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
