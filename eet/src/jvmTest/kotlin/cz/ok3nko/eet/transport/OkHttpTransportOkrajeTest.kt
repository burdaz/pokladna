package cz.ok3nko.eet.transport

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.defaultHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.engine.okhttp.OkHttpConfig
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Authenticator
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.TlsVersion
import okhttp3.internal.OkHttpInternalApi
import okhttp3.internal.connection.RealCall
import okhttp3.internal.tls.OkHostnameVerifier
import java.io.IOException
import java.net.Proxy
import java.net.Socket
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Doplňkové testy transportu nad skutečným OkHttp (docs/19 kap. 3.3–3.5, 7): konfigurace skutečného
 * `defaultHttpClient()` po zpracování Ktor enginem, zrušení mezní dobou, zastaralé spojení, hranice limitu.
 */
class OkHttpTransportOkrajeTest {

    private val zprava = "<soap:Envelope>…podepsaná zpráva…</soap:Envelope>".encodeToByteArray()
    private val xml = "<a/>".encodeToByteArray()

    private class Zachyceno : IOException("zachyceno v testu")

    /** Interceptor, který zachytí výsledného OkHttp klienta a ukončí volání bez sítě. */
    private class Zachytac : Interceptor {
        @Volatile var klient: OkHttpClient? = null

        @Volatile var url: String? = null
        val volani = AtomicInteger()

        // RealCall.client je od OkHttp 5.5 za opt-in (jen test: ověřuje klienta, kterého sestaví Ktor)
        @OptIn(OkHttpInternalApi::class)
        override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
            volani.incrementAndGet()
            klient = (chain.call() as RealCall).client
            url = chain.request().url.toString()
            throw Zachyceno()
        }
    }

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

    private fun LokalniServer.url() = Url("http://127.0.0.1:$port/eet/services/EETServiceSOAP/v4")

    /**
     * Skutečný `defaultHttpClient()` (Platform.jvm.kt) po složení Ktor výchozí konfigurace (F1:
     * `retryOnConnectionFailure(true)`) s `eetOkHttp()` a bez `HttpTimeout` (F3): T10 ověřuje jen builder.
     */
    @Test
    fun defaultHttpClientKonfiguraceVyslednehoOkHttp() {
        val zachytac = Zachytac()
        defaultHttpClient().use { k ->
            // Klient OkHttp vzniká líně při prvním požadavku, interceptor se tedy ještě projeví.
            (k.engine.config as OkHttpConfig).addInterceptor(zachytac)
            assertFailsWith<IOException> {
                runBlocking { withTimeout(10.seconds) { k.posliSoap(EetEnvironment.PLAYGROUND, zprava) } }
            }
        }
        val c = assertNotNull(zachytac.klient)
        val vychozi = OkHttpClient()
        assertEquals(listOf(Protocol.HTTP_1_1), c.protocols)
        assertFalse(c.retryOnConnectionFailure, "Ktor výchozí retryOnConnectionFailure(true) musí být přepsané")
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
        // Obsah MODERN_TLS (docs/19 F5) se může změnit s verzí OkHttp – hlídat aspoň verze TLS
        assertEquals(listOf(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2), ConnectionSpec.MODERN_TLS.tlsVersions)
        assertTrue(c.certificatePinner.pins.isEmpty())
        assertIs<OkHostnameVerifier>(c.hostnameVerifier)
        assertEquals(vychozi.x509TrustManager?.javaClass, c.x509TrustManager?.javaClass)
        assertEquals(vychozi.sslSocketFactory.javaClass, c.sslSocketFactory.javaClass)
        assertNull(c.cache)
        assertSame(CookieJar.NO_COOKIES, c.cookieJar)
        assertSame(Dns.SYSTEM, c.dns)
        assertNull(c.proxy)
        assertEquals(listOf<Interceptor>(zachytac), c.interceptors) // jen testovací, žádný z produkce
        assertTrue(c.networkInterceptors.isEmpty())
        assertTrue(c.connectionPool !== vychozi.connectionPool)
        assertEquals(1, zachytac.volani.get())
    }

    /**
     * Brána B-2 otevřená fází 5 (docs/37 kap. 13) na skutečném klientovi: produkce dojde do OkHttp s endpointem
     * z výčtu; aplikační interceptor volání ukončí před spojením (bez sítě).
     *
     * Pojistka (bezpecak D4): kdyby se interceptor neuplatnil, nesmí odejít nic na produkční endpoint. Druhá, nezávislá
     * vrstva jsou veřejné vlastnosti enginu `dns` (vždy selže) a `proxy` (`NO_PROXY`, proxy by DNS obešla adresou IP),
     * které Ktor uplatní až po konfiguraci klienta; jejich nastavení se ověří PŘED voláním.
     */
    @Test
    fun branaNaSkutecnemKlientuProdukceDojdeDoOkHttp() {
        val zachytac = Zachytac()
        val bezSite = Dns { throw UnknownHostException("test: bez sítě") }
        defaultHttpClient().use { k ->
            val cfg = k.engine.config as OkHttpConfig
            cfg.addInterceptor(zachytac)
            cfg.dns = bezSite
            cfg.proxy = Proxy.NO_PROXY
            assertSame(bezSite, cfg.dns, "pojistka DNS musí být nastavená před voláním")
            assertSame(Proxy.NO_PROXY, cfg.proxy, "pojistka proxy musí být nastavená před voláním")
            assertFailsWith<IOException> {
                runBlocking { withTimeout(10.seconds) { k.posliSoap(EetEnvironment.PRODUKCE, zprava) } }
            }
        }
        assertEquals(1, zachytac.volani.get())
        val c = assertNotNull(zachytac.klient)
        assertSame(bezSite, c.dns, "výsledný klient má pojistku DNS")
        assertSame(Proxy.NO_PROXY, c.proxy, "výsledný klient má pojistku proxy")
        assertEquals(EetEnvironment.PRODUKCE.endpoint, zachytac.url)
    }

    /**
     * Zastaralé (znovu použité) spojení, které server zavře bez odpovědi: klasický tichý druhý POST.
     * Bez poolu (O4) nenastane; tady se pool záměrně zapne, aby se ověřily obě další vrstvy zvlášť:
     * `retryOnConnectionFailure(false)` i jednorázové tělo. Kontrola citlivosti: obě vypnuté → server vidí 3.
     */
    @Test
    fun zastaraleSpojeniSeNeopakujeIKdybyPoolZnovuPouzil() {
        fun pocet(retry: Boolean, jednorazove: Boolean): Int {
            val naSpojeni = ConcurrentHashMap<Socket, AtomicInteger>()
            return LokalniServer { _, s, _, out ->
                if (naSpojeni.getOrPut(s) { AtomicInteger() }.incrementAndGet() == 1) {
                    out.write(LokalniServer.odpoved("200 OK", xml))
                } else {
                    s.close() // druhý požadavek na stejném spojení: zavřít bez odpovědi
                }
            }.use { server ->
                klient {
                    connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
                    retryOnConnectionFailure(retry)
                }.use { k ->
                    suspend fun posli() {
                        val telo: OutgoingContent =
                            if (jednorazove) {
                                jednorazoveTelo(zprava, ContentType.Text.Xml)
                            } else {
                                ByteArrayContent(zprava, ContentType.Text.Xml)
                            }
                        k.preparePost {
                            url(server.url())
                            setBody(telo)
                        }.execute { it.status }
                    }
                    runBlocking {
                        withTimeout(10.seconds) {
                            posli()
                            runCatching { posli() }
                        }
                    }
                }
                Thread.sleep(300)
                server.pozadavky.size
            }
        }
        assertEquals(2, pocet(retry = false, jednorazove = true), "konfigurace EET")
        assertEquals(2, pocet(retry = true, jednorazove = true), "jen jednorázové tělo")
        assertEquals(2, pocet(retry = false, jednorazove = false), "jen retryOnConnectionFailure(false)")
        assertEquals(3, pocet(retry = true, jednorazove = false), "citlivost: OkHttp POST zopakuje")
    }

    /** Server přijme požadavek a mlčí; volající hlídá zavření spojení klientem. */
    private fun mlcici(hlavicka: ByteArray?, zavreno: CountDownLatch) = LokalniServer { _, _, vstup, out ->
        if (hlavicka != null) {
            out.write(hlavicka)
            out.flush()
        }
        while (vstup.read() >= 0) {
            // ticho, dokud klient spojení nezavře
        }
        zavreno.countDown()
    }

    /**
     * Mezní doba (3b: `withTimeoutOrNull` kolem `posliSoap`) musí OkHttp volání skutečně zrušit a zavřít
     * spojení – ne čekat na pojistku 30 s. (a) server mlčí před hlavičkami, (b) po části těla.
     */
    @Test
    fun mezniDobaZrusiVolaniAZavreSpojeni() {
        val pripady = mapOf(
            "před hlavičkami" to null,
            "uprostřed těla" to "HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\n<a>čás".toByteArray(),
        )
        for ((nazev, hlavicka) in pripady) {
            val zavreno = CountDownLatch(1)
            mlcici(hlavicka, zavreno).use { server ->
                klient().use { k ->
                    val mark = TimeSource.Monotonic.markNow()
                    val vysledek = runBlocking {
                        withTimeoutOrNull(1.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) }
                    }
                    val trvani = mark.elapsedNow()
                    assertNull(vysledek, nazev)
                    assertTrue(trvani < 6.seconds, "$nazev: trvání $trvani") // pojistka 30 s; rezerva pro vytížené CI
                    assertTrue(zavreno.await(6, TimeUnit.SECONDS), "$nazev: klient spojení nezavřel")
                }
                Thread.sleep(300)
                assertEquals(1, server.pozadavky.size, nazev)
            }
        }
    }

    /** Mezní doba kratší než skutečná odpověď: když server odpoví včas, výsledek je Telo (kontrola citlivosti testu výše). */
    @Test
    fun odpovedPredMezniDobouProjde() {
        LokalniServer { _, _, _, out ->
            Thread.sleep(200)
            out.write(LokalniServer.odpoved("200 OK", xml))
        }.use { server ->
            klient().use { k ->
                val v =
                    runBlocking {
                        withTimeoutOrNull(2000.milliseconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) }
                    }
                assertEquals(SurovaOdpoved.Telo(200, null, "HTTP/1.1", "<a/>"), v)
            }
        }
    }

    /** Hranice limitu na skutečném enginu: chunked (bez délky) i s `Content-Length`. */
    @Test
    fun hraniceLimituNaOkHttp() {
        fun telo(delka: Int) = "<a>".toByteArray() + ByteArray(delka - 7) { 'x'.code.toByte() } + "</a>".toByteArray()
        fun chunked(t: ByteArray) =
            "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n${t.size.toString(16)}\r\n".toByteArray() + t +
                "\r\n0\r\n\r\n".toByteArray()

        val pripady = listOf(
            Triple("chunked 65 536", chunked(telo(MAX_TELO_BAJTU)), true),
            Triple("chunked 65 537", chunked(telo(MAX_TELO_BAJTU + 1)), false),
            Triple("délka 65 536", LokalniServer.odpoved("200 OK", telo(MAX_TELO_BAJTU)), true),
            Triple("délka 65 537", LokalniServer.odpoved("200 OK", telo(MAX_TELO_BAJTU + 1)), false),
        )
        for ((nazev, odpoved, vejdeSe) in pripady) {
            LokalniServer { _, _, _, out -> out.write(odpoved) }.use { server ->
                val v = klient().use { k ->
                    runBlocking { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                }
                if (vejdeSe) {
                    assertIs<SurovaOdpoved.Telo>(v, nazev)
                    assertEquals(MAX_TELO_BAJTU, v.text.length, nazev)
                } else {
                    assertEquals(SurovaOdpoved.PrilisVelke(200, null, "HTTP/1.1"), v, nazev)
                }
            }
        }
    }

    /** Více hodnot `X-Global-Transaction-Id`: bere se první; 4xx se Content-Length nad limitem → PrilisVelke se statusem. */
    @Test
    fun prvniTransactionIdAStatusUPrilisVelkeho() {
        LokalniServer { _, _, _, out ->
            out.write(
                LokalniServer.odpoved(
                    "400 Bad Request",
                    ByteArray(MAX_TELO_BAJTU + 1) { 'x'.code.toByte() },
                    "X-Global-Transaction-Id: prvni",
                    "X-Global-Transaction-Id: druhe",
                ),
            )
        }.use { server ->
            val v = klient().use { k ->
                runBlocking { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
            }
            assertEquals(SurovaOdpoved.PrilisVelke(400, "prvni", "HTTP/1.1"), v)
        }
    }
}
