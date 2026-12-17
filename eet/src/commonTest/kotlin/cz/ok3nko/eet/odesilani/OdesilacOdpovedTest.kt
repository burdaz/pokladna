package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.xml.C14nVektory
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Regrese 3a (test 6.2/17): HTTP odpověď přes `posliSoap` (MockEngine) a parser do typů `EetResult` 1 : 1.
 * Převzato z dřívějšího `EetClientOdpovedTest` (docs/18 kap. 3.0, 3.7, 7.4).
 */
class OdesilacOdpovedTest {

    private val potvrzeni = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
        "<Odpoved><Hlavicka uuid_zpravy=\"u\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
        "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>"

    @Volatile private var volani = 0

    /** MockEngine běží na vlastním dispatcheru → reálný čas (virtuální timeout by předběhl odpověď). */
    private fun odesli(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): EetResult =
        runTestVysledek {
            val o = KtorEetOdesilac(
                EetEnvironment.PLAYGROUND,
                mockKlient {
                    volani++
                    handler(it)
                },
            )
            o.odesli(zprava(), 10_000).result
        }

    private fun runTestVysledek(blok: suspend () -> EetResult): EetResult {
        var r: EetResult? = null
        runTest { r = withContext(Dispatchers.Default) { blok() } }
        return r!!
    }

    @Test
    fun potvrzeniSeShodnymUuid() {
        val r = assertIs<EetResult.Prijato>(
            odesli { req ->
                val uuid = Regex(
                    "uuid_zpravy=\"([^\"]+)\"",
                ).find(req.body.toByteArray().decodeToString())!!.groupValues[1]
                respond(
                    potvrzeni.replace("uuid_zpravy=\"u\"", "uuid_zpravy=\"$uuid\""),
                    HttpStatusCode.OK,
                    headersOf("X-Global-Transaction-Id", "abc123"),
                )
            },
        )
        assertEquals(200, r.httpStatus)
        assertEquals("abc123", r.transactionId)
        assertEquals(1_799_465_129L, r.datPrij)
    }

    @Test
    fun presmerovaniPostNenasleduje() {
        val r = assertIs<EetResult.Nedoruceno>(
            odesli {
                respond(
                    content = potvrzeni,
                    status = HttpStatusCode.Found,
                    headers = headersOf(
                        HttpHeaders.Location to listOf("https://jinde.example/eet"),
                        "X-Global-Transaction-Id" to listOf("r1"),
                    ),
                )
            },
        )
        assertEquals(DuvodNedoruceni.REDIRECT, r.duvod)
        assertEquals(302, r.httpStatus)
        assertEquals("r1", r.transactionId)
        assertEquals(1, volani, "POST se nesmí přesměrovat")
    }

    @Test
    fun fault500JeSoapFault() {
        val r = assertIs<EetResult.SoapFault>(
            odesli {
                respond(
                    content = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">" +
                        "<soapenv:Body><soapenv:Fault>" +
                        "<faultcode>soapenv:Server.Busy</faultcode><faultstring>Busy &amp; down</faultstring>" +
                        "</soapenv:Fault></soapenv:Body></soapenv:Envelope>",
                    status = HttpStatusCode.InternalServerError,
                    headers = headersOf("X-Global-Transaction-Id", "f1"),
                )
            },
        )
        assertEquals(DruhFaultu.SERVER, r.druh)
        assertEquals("soapenv:Server.Busy", r.faultcode)
        assertEquals("Busy & down", r.faultstring)
        assertEquals(500, r.httpStatus)
        assertEquals("f1", r.transactionId)
    }

    @Test
    fun htmlZProxyJeNeniXml() {
        val r = assertIs<EetResult.Nedoruceno>(
            odesli {
                respond(content = "<html><body>502 Bad Gateway</body></html>", status = HttpStatusCode.BadGateway)
            },
        )
        assertEquals(DuvodNedoruceni.NENI_XML, r.duvod)
        assertEquals(502, r.httpStatus)
        assertNull(r.transactionId)
    }

    @Test
    fun prazdneTeloJeHttp() {
        val r =
            assertIs<EetResult.Nedoruceno>(odesli { respond(content = "", status = HttpStatusCode.ServiceUnavailable) })
        assertEquals(DuvodNedoruceni.HTTP, r.duvod)
        assertEquals(503, r.httpStatus)
    }

    @Test
    fun velkeTeloJeTeloPrilisVelke() {
        val r = assertIs<EetResult.Nedoruceno>(
            odesli {
                respond(
                    content = ByteReadChannel(potvrzeni + " ".repeat(70_000)),
                    status = HttpStatusCode.OK,
                    headers = headersOf("X-Global-Transaction-Id", "v1"),
                )
            },
        )
        assertEquals(DuvodNedoruceni.TELO_PRILIS_VELKE, r.duvod)
        assertEquals(200, r.httpStatus)
        assertEquals("v1", r.transactionId)
    }

    @Test
    fun neplatneUtf8JeNeniXml() {
        val r = assertIs<EetResult.Nedoruceno>(
            odesli { respond(content = byteArrayOf(0x3C, 0xC3.toByte(), 0x28), status = HttpStatusCode.OK) },
        )
        assertEquals(DuvodNedoruceni.NENI_XML, r.duvod)
        assertEquals(200, r.httpStatus)
    }

    @Test
    fun utf8DiakritikaVOdpovedi() {
        val telo = "<s:Envelope xmlns:s=\"x\"><s:Body><Odpoved><Hlavicka/>" +
            "<Chyba kod=\"3\">Neplatný podpis – zpráva</Chyba></Odpoved></s:Body></s:Envelope>"
        val r = assertIs<EetResult.Odmitnuto>(
            odesli {
                respond(
                    content = telo.encodeToByteArray(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "text/xml; charset=utf-8"),
                )
            },
        )
        assertEquals(3, r.kod)
        assertEquals("Neplatný podpis – zpráva", r.text)
    }

    /** UTF-8 BOM na začátku těla: transport 3c ho odstraní, odpověď se přijme. */
    @Test
    fun bomNaZacatkuTela() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val r = assertIs<EetResult.Prijato>(
            odesli {
                respond(
                    content = bom + potvrzeni.encodeToByteArray(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "text/xml; charset=utf-8"),
                )
            },
        )
        assertEquals(200, r.httpStatus)
    }

    /** `mapuj` předá parseru prostředí odesílače (docs/37 kap. 8.1): pravá odpověď PG → podpis ověřen. */
    @Test
    fun podpisPotvrzeniOverenVProstrediOdesilace() {
        val a = Base64.decode(C14nVektory.ODPOVEDI.single { it.nazev == "a_prijato" }.b64)
        val r = assertIs<EetResult.Prijato>(odesli { respond(a, HttpStatusCode.OK) })
        assertIs<PodpisOdpovedi.Overen>(r.podpis, r.podpis.toString())
        // syntetické potvrzení bez Header a podpisu → ověřeno a odmítnuto (krok 1 docs/37 kap. 4.2), ne NEPROVEDENO
        val bez = assertIs<EetResult.Prijato>(odesli { respond(potvrzeni, HttpStatusCode.OK) })
        assertEquals(DuvodNeovereni.STRUKTURA, assertIs<PodpisOdpovedi.Neoveren>(bez.podpis).duvod)
    }

    @Test
    fun docasnaChybaAOdmitnuti() {
        fun chyba(kod: Int) =
            "<s:Envelope xmlns:s=\"x\"><s:Body><Odpoved><Hlavicka/><Chyba kod=\"$kod\" test=\"true\">t</Chyba></Odpoved></s:Body></s:Envelope>"
        assertEquals(-1, assertIs<EetResult.DocasnaChyba>(odesli { respond(chyba(-1), HttpStatusCode.OK) }).kod)
        assertEquals(8, assertIs<EetResult.DocasnaChyba>(odesli { respond(chyba(8), HttpStatusCode.OK) }).kod)
        assertEquals(4, assertIs<EetResult.Odmitnuto>(odesli { respond(chyba(4), HttpStatusCode.OK) }).kod)
        assertIs<EetResult.OverenoOk>(odesli { respond(chyba(0), HttpStatusCode.OK) })
    }
}
