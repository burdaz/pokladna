package cz.ok3nko.eet.transport

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.WriterJob
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Transport EET nad MockEngine (docs/19 kap. 7, T1–T9a); běží na JVM i na iOS simulátoru. */
@OptIn(DelicateCoroutinesApi::class)
class TransportTest {

    private val url = Url("https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4")
    private val zprava = "<soap:Envelope>…podepsaná zpráva…</soap:Envelope>".encodeToByteArray()

    private class Citac {
        @Volatile var volani = 0

        @Volatile var zapsano = 0L
    }

    /** MockEngine běží na vlastním dispatcheru; runTest by ve virtuálním čase nečekal na skutečná vlákna. */
    private fun test(blok: suspend CoroutineScope.() -> Unit) = runTest {
        withContext(Dispatchers.Default) { blok() }
    }

    private fun klient(
        citac: Citac = Citac(),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) = HttpClient(
        MockEngine { request ->
            citac.volani++
            handler(request)
        },
    ) { eetZaklad() }

    private fun MockRequestHandleScope.odpoved(
        telo: ByteArray,
        status: HttpStatusCode = HttpStatusCode.OK,
        sDelkou: Boolean = true,
        vararg hlavicky: Pair<String, String>,
    ): HttpResponseData {
        val h = buildList {
            if (sDelkou) add(HttpHeaders.ContentLength to telo.size.toString())
            addAll(hlavicky)
        }
        return respond(
            ByteReadChannel(telo),
            status,
            headersOf(*h.map { it.first to listOf(it.second) }.toTypedArray()),
        )
    }

    /** Nekonečné tělo; počítá zapsané bajty. */
    private fun nekonecneTelo(citac: Citac): WriterJob = GlobalScope.writer(Dispatchers.Default) {
        val blok = ByteArray(8192) { 'a'.code.toByte() }
        while (true) {
            channel.writeFully(blok)
            channel.flush()
            citac.zapsano += blok.size
        }
    }

    private fun xml(delka: Int): ByteArray {
        val zacatek = "<a>".encodeToByteArray()
        val konec = "</a>".encodeToByteArray()
        return zacatek + ByteArray(delka - zacatek.size - konec.size) { 'x'.code.toByte() } + konec
    }

    // T1
    @Test
    fun teloNaHraniciLimituSDelkouIBezNi() = test {
        for (sDelkou in listOf(true, false)) {
            val presne = klient { odpoved(xml(MAX_TELO_BAJTU), sDelkou = sDelkou) }
                .posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertIs<SurovaOdpoved.Telo>(presne, "sDelkou=$sDelkou")
            assertEquals(MAX_TELO_BAJTU, presne.text.length)
            assertEquals(200, presne.status)

            val navic = klient { odpoved(xml(MAX_TELO_BAJTU + 1), sDelkou = sDelkou) }
                .posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertIs<SurovaOdpoved.PrilisVelke>(navic, "sDelkou=$sDelkou")
            assertEquals(200, navic.status)
        }
    }

    // T2
    @Test
    fun nekonecneTeloSkonciPrilisVelke() = test {
        val citac = Citac()
        val writer = nekonecneTelo(citac)
        try {
            val mark = TimeSource.Monotonic.markNow()
            val vysledek = klient {
                respond(writer.channel, HttpStatusCode.OK)
            }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            val trvani = mark.elapsedNow()
            assertIs<SurovaOdpoved.PrilisVelke>(vysledek)
            assertTrue(trvani < 5.seconds, "trvání $trvani") // bez limitu by čtení nikdy neskončilo
            // Kanál Ktor bufferuje zápis do ~1 MiB, pak writer čeká; po zrušení skončí. Mezi koncem čtení
            // a zrušením writer ještě chvíli zapisuje (na iOS simulátoru naměřeno 2,09 MiB), proto 64× limit.
            assertTrue(citac.zapsano <= 64L * MAX_TELO_BAJTU, "zapsáno ${citac.zapsano} B")
        } finally {
            writer.job.cancel()
        }
    }

    // T3
    @Test
    fun contentLengthNadLimitemBezKompreseSeNecte() = test {
        val kratke = "<a/>".encodeToByteArray()
        val bez = klient {
            odpoved(kratke, sDelkou = false, hlavicky = arrayOf(HttpHeaders.ContentLength to "10000000"))
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.PrilisVelke>(bez) // kdyby se četlo, vyšlo by Telo("<a/>")

        val identity = klient {
            odpoved(
                kratke,
                sDelkou = false,
                hlavicky = arrayOf(HttpHeaders.ContentLength to "10000000", HttpHeaders.ContentEncoding to "identity"),
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.PrilisVelke>(identity)

        // S kompresí je Content-Length komprimovaná délka: čte se a limit platí pro dekomprimované bajty.
        val gzip = klient {
            odpoved(
                kratke,
                sDelkou = false,
                hlavicky = arrayOf(HttpHeaders.ContentLength to "10000000", HttpHeaders.ContentEncoding to "gzip"),
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(gzip)
        assertEquals("<a/>", gzip.text)
    }

    // T4
    @Test
    fun neplatneUtf8JeNeplatneKodovani() = test {
        val vadne = listOf(
            byteArrayOf(0xC3.toByte(), 0x28),
            byteArrayOf(0x80.toByte()),
            byteArrayOf(0xED.toByte(), 0xA0.toByte(), 0x80.toByte()), // osamocený surrogát U+D800
            byteArrayOf(0xC0.toByte(), 0xAF.toByte()), // overlong '/'
        )
        for (v in vadne) {
            val telo = "<a>".encodeToByteArray() + v + "</a>".encodeToByteArray()
            val vysledek = klient {
                odpoved(telo, HttpStatusCode.InternalServerError)
            }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertIs<SurovaOdpoved.NeplatneKodovani>(vysledek, v.joinToString { (it.toInt() and 0xFF).toString(16) })
            assertEquals(500, vysledek.status)
        }
    }

    @Test
    fun bomSeOdstraniAVicebajtovyZnakPresHraniciBloku() = test {
        val text = "<a>Příliš žluťoučký kůň 🐎</a>"
        val sBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.encodeToByteArray()
        val bom = klient { odpoved(sBom) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(bom)
        assertEquals(text, bom.text)

        // Kanál po 1 B: vícebajtové znaky se rozdělí mezi bloky.
        val poBajtu = klient {
            val w = GlobalScope.writer(Dispatchers.Default) {
                for (b in text.encodeToByteArray()) {
                    channel.writeFully(byteArrayOf(b))
                    channel.flush()
                }
            }
            respond(w.channel, HttpStatusCode.OK)
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(poBajtu)
        assertEquals(text, poBajtu.text)
    }

    // T5
    @Test
    fun presmerovaniSeNenasledujeATeloSeNecte() = test {
        for (kod in listOf(HttpStatusCode.Found, HttpStatusCode.TemporaryRedirect)) {
            val citac = Citac()
            val nekonecne = Citac()
            val writer = nekonecneTelo(nekonecne)
            try {
                val vysledek = klient(citac) {
                    respond(writer.channel, kod, headersOf(HttpHeaders.Location, "https://jinam.example/"))
                }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
                // Kdyby se nekonečné tělo četlo, vyšlo by PrilisVelke.
                assertEquals(SurovaOdpoved.Telo(kod.value, null, vysledek.verze, ""), vysledek)
                assertEquals(1, citac.volani)
            } finally {
                writer.job.cancel()
            }
        }
    }

    @Test
    fun postSeNenasledujeAniSHttpRedirect() = test {
        val citac = Citac()
        val klient = HttpClient(
            MockEngine {
                citac.volani++
                respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "https://jinam.example/"))
            },
        ) { expectSuccess = false } // followRedirects = true (výchozí) → HttpRedirect nainstalovaný
        assertEquals(listOf("HttpRedirect"), klient.zakazanePluginy())
        val vysledek = klient.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(vysledek)
        assertEquals(302, vysledek.status)
        assertEquals(1, citac.volani)
    }

    // T6
    @Test
    fun vyjimkaSiteSePropustiBezOpakovani() = test {
        val citac = Citac()
        val klient = klient(citac) { throw IOException("spojení přerušeno") }
        assertFailsWith<IOException> { klient.posliSoapNa(url, zprava, MAX_TELO_BAJTU) }
        assertEquals(1, citac.volani)
    }

    // T7
    @Test
    fun chybaServeruSTelemJeTelo() = test {
        for (kod in listOf(HttpStatusCode.InternalServerError, HttpStatusCode.ServiceUnavailable)) {
            val vysledek = klient {
                odpoved("<soap:Fault/>".encodeToByteArray(), kod)
            }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertEquals(SurovaOdpoved.Telo(kod.value, null, vysledek.verze, "<soap:Fault/>"), vysledek)
        }
    }

    // T8
    @Test
    fun hlavickyTeloATransactionId() = test {
        var soapAction: String? = null
        var typ: String? = null
        var delka: Long? = null
        var odeslano = ByteArray(0)
        val dlouheId = "T".repeat(200)
        val vysledek = klient { request ->
            soapAction = request.headers["SOAPAction"]
            typ = request.body.contentType?.toString()
            delka = request.body.contentLength
            odeslano = request.body.toByteArray()
            odpoved(
                "<tajne>CZ00000019</tajne>".encodeToByteArray(),
                hlavicky = arrayOf("X-Global-Transaction-Id" to dlouheId),
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)

        assertEquals(EetXml.SOAP_ACTION, soapAction)
        assertEquals("text/xml; charset=utf-8", typ)
        assertEquals(zprava.size.toLong(), delka)
        assertTrue(zprava.contentEquals(odeslano))
        assertIs<SurovaOdpoved.Telo>(vysledek)
        assertEquals("T".repeat(MAX_TRANSACTION_ID), vysledek.transactionId)
        assertFalse("CZ00000019" in vysledek.toString(), vysledek.toString())
        assertFalse("tajne" in vysledek.toString(), vysledek.toString())
    }

    // T9a
    @Test
    fun vztahKonstant() {
        assertTrue(POJISTKA_MS > MAX_MEZNI_DOBA_MS)
        assertEquals(POJISTKA_MS, (POJISTKA_S * 1000).toLong())
        assertEquals(65_536, MAX_TELO_BAJTU)
        assertEquals(128, MAX_TRANSACTION_ID)
    }

    // T9 – brána B-2 otevřená fází 5 (docs/37 kap. 13): PRODUKCE projde `check` a dojde do enginu na endpoint z výčtu
    @Test
    fun branaOstrehoProvozuOtevrenaProdukceJdeNaEndpointZEnumu() = test {
        assertTrue(OVERENI_PODPISU_ODPOVEDI, "fáze 5: brána B-2 otevřená")
        assertTrue(branaB2Otevrena(EetEnvironment.PRODUKCE))
        val citac = Citac()
        var cil: Url? = null
        val vysledek = klient(citac) { request ->
            cil = request.url
            odpoved("<a/>".encodeToByteArray())
        }.posliSoap(EetEnvironment.PRODUKCE, zprava)
        assertIs<SurovaOdpoved.Telo>(vysledek)
        assertEquals(1, citac.volani)
        assertEquals(Url(EetEnvironment.PRODUKCE.endpoint), cil)
    }

    /** Logika zavřené brány s výslovnou hodnotou konstanty: PRODUKCE jen s ověřením podpisu, PLAYGROUND vždy. */
    @Test
    fun predikatBranyB2() {
        assertFalse(branaB2OtevrenaPro(EetEnvironment.PRODUKCE, overeniPodpisu = false))
        assertTrue(branaB2OtevrenaPro(EetEnvironment.PRODUKCE, overeniPodpisu = true))
        assertTrue(branaB2OtevrenaPro(EetEnvironment.PLAYGROUND, overeniPodpisu = false))
        assertTrue(branaB2OtevrenaPro(EetEnvironment.PLAYGROUND, overeniPodpisu = true))
        for (p in EetEnvironment.entries) {
            assertEquals(branaB2OtevrenaPro(p, OVERENI_PODPISU_ODPOVEDI), branaB2Otevrena(p), p.name)
        }
    }

    @Test
    fun playgroundJdeNaEndpointZEnumu() = test {
        var cil: Url? = null
        val vysledek = klient { request ->
            cil = request.url
            odpoved("<a/>".encodeToByteArray())
        }.posliSoap(EetEnvironment.PLAYGROUND, zprava)
        assertIs<SurovaOdpoved.Telo>(vysledek)
        assertEquals(Url(EetEnvironment.PLAYGROUND.endpoint), cil)
    }

    /**
     * F10 (docs/20 kap. 0.0d): `require`, `Url` a hlavičky v [posliSoapNa] běží uvnitř výměny – jejich selhání by
     * odesílač ohlásil jako `SIT`. Vstupy jsou v produkci jen konstanty, proto se ověří celý řetězec bez sítě:
     * pro každé prostředí požadavek dojde do enginu na endpoint z výčtu s hlavičkou `SOAPAction`.
     */
    @Test
    fun vstupyPosliSoapNaJsouPlatneKonstanty() = test {
        assertTrue(MAX_TELO_BAJTU in 1 until Int.MAX_VALUE, "MAX_TELO_BAJTU projde require v posliSoapNa")
        val akce = EetXml.SOAP_ACTION
        assertTrue(akce.isNotBlank(), "SOAPAction neprázdná")
        assertTrue(akce.all { it.code in 0x21..0x7E }, "SOAPAction jen tisknutelné ASCII bez mezer a CR/LF: $akce")

        for (p in EetEnvironment.entries) {
            val u = Url(p.endpoint)
            assertEquals(URLProtocol.HTTPS, u.protocol, p.name)
            assertTrue(u.host.isNotEmpty(), p.name)
            assertEquals(p.endpoint, u.toString(), "${p.name}: Url beze změny (nic se neopravuje ani nekóduje)")

            val citac = Citac()
            var cil: Url? = null
            var hlavicka: String? = null
            val k = klient(citac) { request ->
                cil = request.url
                hlavicka = request.headers["SOAPAction"]
                odpoved("<a/>".encodeToByteArray())
            }
            // brána B-2 otevřená (fáze 5): i PRODUKCE jde přes posliSoap
            val vysledek = k.posliSoap(p, zprava)
            assertIs<SurovaOdpoved.Telo>(vysledek, p.name)
            assertEquals(1, citac.volani, p.name)
            assertEquals(u, cil, p.name)
            assertEquals(akce, hlavicka, p.name)
        }
    }

    @Test
    fun endpointyJsouHttpsSeSpravnymiHosty() {
        val hosty = mapOf(
            EetEnvironment.PLAYGROUND to "pg.trzbyeet.gov.cz",
            EetEnvironment.PRODUKCE to "trzbyeet.gov.cz",
        )
        assertEquals(EetEnvironment.entries.toSet(), hosty.keys)
        for ((prostredi, host) in hosty) {
            val u = Url(prostredi.endpoint)
            assertEquals(URLProtocol.HTTPS, u.protocol, prostredi.name)
            assertEquals(host, u.host, prostredi.name)
            assertEquals(443, u.port, prostredi.name)
        }
    }

    @Test
    fun zakazanePluginy() {
        val mock = MockEngine { respond("") }
        assertEquals(emptyList(), HttpClient(mock) { eetZaklad() }.zakazanePluginy())
        val vse = HttpClient(mock) {
            install(HttpRequestRetry)
            install(HttpTimeout)
            install(HttpCookies)
            install(HttpCache)
            install(DefaultRequest)
        }
        assertEquals(
            listOf("HttpRequestRetry", "HttpRedirect", "HttpTimeout", "HttpCookies", "HttpCache", "DefaultRequest"),
            vse.zakazanePluginy(),
        )
    }

    @Test
    fun dekodujUtf8() {
        assertEquals("", dekodujUtf8(ByteArray(0)))
        assertEquals("", dekodujUtf8(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())))
        assertEquals(null, dekodujUtf8(byteArrayOf(0xEF.toByte(), 0xBB.toByte())))
        assertEquals(
            "\uFEFFa",
            dekodujUtf8(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "\uFEFFa".encodeToByteArray()),
        )
    }
}
