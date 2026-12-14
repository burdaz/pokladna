package cz.ok3nko.eet.transport

import cz.ok3nko.eet.defaultHttpClient
import io.ktor.client.engine.darwin.DarwinClientEngineConfig
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import platform.Foundation.NSURL
import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLAuthenticationChallengeSenderProtocol
import platform.Foundation.NSURLAuthenticationMethodClientCertificate
import platform.Foundation.NSURLAuthenticationMethodDefault
import platform.Foundation.NSURLAuthenticationMethodHTMLForm
import platform.Foundation.NSURLAuthenticationMethodHTTPBasic
import platform.Foundation.NSURLAuthenticationMethodHTTPDigest
import platform.Foundation.NSURLAuthenticationMethodNTLM
import platform.Foundation.NSURLAuthenticationMethodNegotiate
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLProtectionSpace
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeCancelAuthenticationChallenge
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionConfiguration
import platform.Security.tls_protocol_version_TLSv12
import platform.darwin.NSObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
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
            // výzvy autentizace řeší eetVyzva (jinak CFNetwork na 401 s výzvou zopakuje POST)
            val config = klient.engine.config as DarwinClientEngineConfig
            assertSame(eetVyzva, config.challengeHandler)
            assertNull(config.preconfiguredSession)
        } finally {
            klient.close()
        }
        val telo = jednorazoveTelo(byteArrayOf(1, 2, 3), ContentType.Text.Xml)
        assertIs<ByteArrayContent>(telo)
        assertEquals(3L, telo.contentLength)
    }

    /**
     * Výzvy TLS (ServerTrust, ClientCertificate) zůstávají na výchozím zpracování; výzvy HTTP, neznámé
     * metody a `null` se zruší (docs/19 kap. 3.3).
     */
    @Test
    fun rozhodnutiVyzvy() {
        for (m in listOf(NSURLAuthenticationMethodServerTrust, NSURLAuthenticationMethodClientCertificate)) {
            assertEquals(NSURLSessionAuthChallengePerformDefaultHandling, rozhodniVyzvu(m), m)
        }
        val zrusit = listOf(
            NSURLAuthenticationMethodHTTPBasic,
            NSURLAuthenticationMethodHTTPDigest,
            NSURLAuthenticationMethodNTLM,
            NSURLAuthenticationMethodNegotiate,
            NSURLAuthenticationMethodDefault,
            NSURLAuthenticationMethodHTMLForm,
            "NeznamaMetoda",
            "",
            null,
        )
        for (m in zrusit) assertEquals(NSURLSessionAuthChallengeCancelAuthenticationChallenge, rozhodniVyzvu(m), "$m")
    }

    /** Handler předaný Ktoru: dispozice podle metody z `protectionSpace`, credential vždy `null`, právě 1 volání. */
    @Test
    fun handlerVyzvy() {
        val odesilatel = object : NSObject(), NSURLAuthenticationChallengeSenderProtocol {
            override fun useCredential(
                credential: NSURLCredential,
                forAuthenticationChallenge: NSURLAuthenticationChallenge,
            ) = Unit
            override fun continueWithoutCredentialForAuthenticationChallenge(challenge: NSURLAuthenticationChallenge) =
                Unit
            override fun cancelAuthenticationChallenge(challenge: NSURLAuthenticationChallenge) = Unit
        }
        val session = NSURLSession.sharedSession
        val task = session.dataTaskWithURL(assertNotNull(NSURL.URLWithString("https://127.0.0.1/")))
        try {
            for ((metoda, ocekavano) in listOf(
                NSURLAuthenticationMethodServerTrust to NSURLSessionAuthChallengePerformDefaultHandling,
                NSURLAuthenticationMethodHTTPBasic to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
                NSURLAuthenticationMethodNegotiate to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
                NSURLAuthenticationMethodClientCertificate to NSURLSessionAuthChallengePerformDefaultHandling,
                NSURLAuthenticationMethodHTTPDigest to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
                NSURLAuthenticationMethodNTLM to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
                NSURLAuthenticationMethodDefault to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
                NSURLAuthenticationMethodHTMLForm to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
                "NeznamaMetoda" to NSURLSessionAuthChallengeCancelAuthenticationChallenge,
            )) {
                val prostor = NSURLProtectionSpace(
                    host = "127.0.0.1",
                    port = 443,
                    protocol = "https",
                    realm = null,
                    authenticationMethod = metoda,
                )
                val vyzva = NSURLAuthenticationChallenge(
                    protectionSpace = prostor,
                    proposedCredential = null,
                    previousFailureCount = 0,
                    failureResponse = null,
                    error = null,
                    sender = odesilatel,
                )
                val volani = mutableListOf<Pair<NSURLSessionAuthChallengeDisposition, NSURLCredential?>>()
                eetVyzva(session, task, vyzva) { d, c -> volani += d to c }
                assertEquals(
                    listOf<Pair<NSURLSessionAuthChallengeDisposition, NSURLCredential?>>(ocekavano to null),
                    volani,
                    "$metoda",
                )
            }
        } finally {
            task.cancel()
        }
    }
}
