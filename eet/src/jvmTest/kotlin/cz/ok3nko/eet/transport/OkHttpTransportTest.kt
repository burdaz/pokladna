package cz.ok3nko.eet.transport

import cz.ok3nko.eet.defaultHttpClient
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Authenticator
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.internal.tls.OkHostnameVerifier
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownServiceException
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Transport EET nad skutečným OkHttp a lokálním serverem (docs/19 kap. 7, T10–T13). */
class OkHttpTransportTest {

    private val zprava = "<soap:Envelope>…podepsaná zpráva ěščř…</soap:Envelope>".encodeToByteArray()
    private val xml = "<a/>".encodeToByteArray()

    /** Klient jako `defaultHttpClient()`, jen s povoleným http na 127.0.0.1 (T13; ověří i F2). */
    private fun klient(navic: OkHttpClient.Builder.() -> Unit = {}) = HttpClient(OkHttp) {
        eetZaklad()
        engine {
            config {
                eetOkHttp()
                connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT))
                navic()
            }
        }
    }

    private fun LokalniServer.url(host: String = "127.0.0.1") = Url("http://$host:$port/eet/services/EETServiceSOAP/v4")

    /** Spustí volání a chvíli počká, zda nepřijde opakovaný požadavek. */
    private fun <T> zavolej(blok: suspend () -> T): T = runBlocking {
        withTimeout(10.seconds) { blok() }.also { Thread.sleep(300) }
    }

    // T10
    @Test
    fun konfiguraceOkHttp() {
        val c = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .eetOkHttp()
            .build()
        assertEquals(listOf(Protocol.HTTP_1_1), c.protocols)
        assertFalse(c.retryOnConnectionFailure)
        assertFalse(c.followRedirects)
        assertFalse(c.followSslRedirects)
        assertSame(Authenticator.NONE, c.authenticator)
        assertSame(Authenticator.NONE, c.proxyAuthenticator)
        assertTrue(c.fastFallback)
        assertEquals(POJISTKA_MS.toInt(), c.connectTimeoutMillis)
        assertEquals(POJISTKA_MS.toInt(), c.readTimeoutMillis)
        assertEquals(POJISTKA_MS.toInt(), c.writeTimeoutMillis)
        assertEquals(POJISTKA_MS.toInt(), c.callTimeoutMillis)
        assertEquals(listOf(ConnectionSpec.MODERN_TLS), c.connectionSpecs)
        assertTrue(c.certificatePinner.pins.isEmpty()) // build() obalí DEFAULT čističem řetězce, proto ne assertSame
        assertIs<OkHostnameVerifier>(c.hostnameVerifier)
        assertNull(c.cache)
        assertSame(CookieJar.NO_COOKIES, c.cookieJar)
        assertSame(Dns.SYSTEM, c.dns)
        assertTrue(c.interceptors.isEmpty())
        assertTrue(c.networkInterceptors.isEmpty())
    }

    // T11
    @Test
    fun defaultHttpClientBezZakazanychPluginu() {
        defaultHttpClient().use { assertEquals(emptyList(), it.zakazanePluginy()) }
    }

    // T12
    @Test
    fun defaultHttpClientOdmitneCleartext() {
        LokalniServer { _, s, _, _ -> s.close() }.use { server ->
            defaultHttpClient().use { klient ->
                assertFailsWith<UnknownServiceException> {
                    zavolej { klient.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) }
                }
            }
            assertEquals(0, server.spojeni.get())
        }
    }

    // T13a
    @Test
    fun zavreneSpojeniBezOdpovediSeNeopakuje() {
        LokalniServer { _, s, _, _ -> s.close() }.use { server ->
            klient().use { klient ->
                assertFailsWith<IOException> { zavolej { klient.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
            }
            assertEquals(1, server.pozadavky.size)
        }
    }

    // T13b–e: OkHttp by jinak udělal follow-up (503 + Retry-After: 0, 408, 401, 302).
    @Test
    fun followUpOdpovediSeNeopakuji() {
        val pripady = listOf(
            arrayOf("503 Service Unavailable", "Retry-After: 0"),
            arrayOf("408 Request Timeout"),
            arrayOf("401 Unauthorized", "WWW-Authenticate: Basic realm=\"eet\""),
            arrayOf("302 Found", "Location: /jinam"),
        )
        for (p in pripady) {
            val status = p.first()
            LokalniServer { _, _, _, out -> out.write(LokalniServer.odpoved(status, xml, *p.drop(1).toTypedArray())) }
                .use { server ->
                    val vysledek = klient().use { k -> zavolej { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                    val kod = status.substringBefore(' ').toInt()
                    val text = if (kod == 302) "" else "<a/>"
                    assertEquals(SurovaOdpoved.Telo(kod, null, "HTTP/1.1", text), vysledek, status)
                    assertEquals(1, server.pozadavky.size, status)
                }
        }
    }

    /**
     * Kontrola citlivosti T13b/c: s opakovatelným tělem (`ByteArrayContent`) OkHttp zopakuje 503 + `Retry-After: 0`
     * i s `retryOnConnectionFailure(false)` (F18), 408 ne (F2: naše `config { }` platí až po výchozím Ktor).
     */
    @Test
    fun opakovatelneTeloOkHttpZopakujePri503() {
        fun pocet(vararg odpoved: String): Int = LokalniServer { _, _, _, out ->
            out.write(LokalniServer.odpoved(odpoved.first(), xml, *odpoved.drop(1).toTypedArray()))
        }.use { server ->
            klient().use { k ->
                zavolej {
                    k.preparePost {
                        url(server.url())
                        setBody(ByteArrayContent(zprava, ContentType.Text.Xml))
                    }.execute { }
                }
            }
            server.pozadavky.size
        }
        assertEquals(2, pocet("503 Service Unavailable", "Retry-After: 0"))
        assertEquals(1, pocet("408 Request Timeout"))
    }

    // T13f
    @Test
    fun hlavickyNaDratu() {
        LokalniServer { _, _, _, out ->
            out.write(LokalniServer.odpoved("200 OK", xml, "X-Global-Transaction-Id: abc-123"))
        }
            .use { server ->
                val vysledek = klient().use { k -> zavolej { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                assertEquals(SurovaOdpoved.Telo(200, "abc-123", "HTTP/1.1", "<a/>"), vysledek)
                val p = server.pozadavky.single()
                assertEquals("POST /eet/services/EETServiceSOAP/v4 HTTP/1.1", p.radek)
                assertEquals(EetXml.SOAP_ACTION, p.hlavicka("SOAPAction"))
                assertEquals("text/xml; charset=utf-8", p.hlavicka("Content-Type"))
                assertEquals(zprava.size.toString(), p.hlavicka("Content-Length"))
                assertNull(p.hlavicka("Transfer-Encoding"))
                assertNull(p.hlavicka("Cookie"))
                assertNull(p.hlavicka("Authorization"))
                assertTrue(zprava.contentEquals(p.telo))
            }
    }

    // T13g
    @Test
    fun velkeTeloATichoSkonciRychle() {
        val kus = ByteArray(70 * 1024) { 'x'.code.toByte() }
        LokalniServer { _, _, vstup, out ->
            out.write("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n".toByteArray())
            out.write("${kus.size.toString(16)}\r\n".toByteArray())
            out.write(kus)
            out.write("\r\n".toByteArray())
            out.flush()
            while (vstup.read() >= 0) {
                // ticho, dokud klient spojení nezavře
            }
        }.use { server ->
            val mark = TimeSource.Monotonic.markNow()
            val vysledek = klient().use { k ->
                runBlocking { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
            }
            val trvani = mark.elapsedNow()
            assertEquals(SurovaOdpoved.PrilisVelke(200, null, "HTTP/1.1"), vysledek)
            assertTrue(trvani < 6.seconds, "trvání $trvani") // pojistka 30 s; rezerva pro vytížené CI
        }
    }

    // T13h
    @Test
    fun gzipBombaJePrilisVelke() {
        val bomba = ByteArrayOutputStream().also { b ->
            GZIPOutputStream(b).use { it.write(ByteArray(1_000_000)) }
        }.toByteArray()
        assertTrue(bomba.size < MAX_TELO_BAJTU)
        LokalniServer { _, _, _, out -> out.write(LokalniServer.odpoved("200 OK", bomba, "Content-Encoding: gzip")) }
            .use { server ->
                val vysledek = klient().use { k -> zavolej { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                assertIs<SurovaOdpoved.PrilisVelke>(vysledek)
                assertEquals(1, server.pozadavky.size)
            }
    }

    // T13i
    @Test
    fun spojeniSeZnovuNepouziva() {
        var pool: ConnectionPool? = null
        LokalniServer { _, _, _, out -> out.write(LokalniServer.odpoved("200 OK", xml)) }.use { server ->
            klient { pool = build().connectionPool }.use { k ->
                repeat(2) {
                    val v = zavolej { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) }
                    assertIs<SurovaOdpoved.Telo>(v)
                    val p = checkNotNull(pool)
                    assertEquals(0, p.idleConnectionCount())
                    assertEquals(0, p.connectionCount())
                }
            }
            assertEquals(2, server.pozadavky.size)
            assertEquals(2, server.spojeni.get())
        }
    }

    // T13j
    @Test
    fun dnsSVicAdresamiPouzijeDalsi() {
        LokalniServer { _, _, _, out -> out.write(LokalniServer.odpoved("200 OK", xml)) }.use { server ->
            val dns = Dns { host ->
                assertEquals("eet.test", host)
                // 192.0.2.1 = TEST-NET-1 (RFC 5737), nedostupná
                listOf(InetAddress.getByName("192.0.2.1"), InetAddress.getByName("127.0.0.1"))
            }
            val vysledek = klient { dns(dns) }.use { k ->
                zavolej { k.posliSoapNa(server.url("eet.test"), zprava, MAX_TELO_BAJTU) }
            }
            assertIs<SurovaOdpoved.Telo>(vysledek)
            assertEquals(1, server.pozadavky.size)
            assertEquals("eet.test:${server.port}", server.pozadavky.single().hlavicka("Host"))
        }
    }
}
