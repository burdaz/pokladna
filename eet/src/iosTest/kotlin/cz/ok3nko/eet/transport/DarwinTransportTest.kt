package cz.ok3nko.eet.transport

import cz.ok3nko.eet.defaultHttpClient
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSessionConfiguration
import platform.Security.tls_protocol_version_TLSv12
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Konfigurace Darwin pro EET (docs/19 kap. 7, T14–T15). */
class DarwinTransportTest {

    // T14
    @Test
    fun konfiguraceSession() {
        val c = NSURLSessionConfiguration.defaultSessionConfiguration().apply { eetDarwin() }
        assertNull(c.URLCache)
        assertEquals(NSURLRequestReloadIgnoringLocalCacheData, c.requestCachePolicy)
        assertNull(c.HTTPCookieStorage)
        assertFalse(c.HTTPShouldSetCookies)
        assertNull(c.URLCredentialStorage)
        assertEquals(POJISTKA_S, c.timeoutIntervalForRequest)
        assertEquals(POJISTKA_S, c.timeoutIntervalForResource)
        assertFalse(c.waitsForConnectivity)
        assertTrue(c.allowsCellularAccess)
        assertTrue(c.allowsExpensiveNetworkAccess)
        assertTrue(c.allowsConstrainedNetworkAccess)
        assertEquals(tls_protocol_version_TLSv12, c.TLSMinimumSupportedProtocolVersion)
        assertFalse(c.HTTPShouldUsePipelining)
        // O9: výchozí počet spojení na host (1 by serializovalo první pokus prodeje za dosláním)
        assertEquals(
            NSURLSessionConfiguration.defaultSessionConfiguration().HTTPMaximumConnectionsPerHost,
            c.HTTPMaximumConnectionsPerHost,
        )
    }

    // T15
    @Test
    fun defaultHttpClientATelo() {
        val klient = defaultHttpClient()
        try {
            assertEquals(emptyList(), klient.zakazanePluginy())
        } finally {
            klient.close()
        }
        val telo = jednorazoveTelo(byteArrayOf(1, 2, 3), ContentType.Text.Xml)
        assertIs<ByteArrayContent>(telo)
        assertEquals(3L, telo.contentLength)
    }
}
