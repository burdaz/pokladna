package cz.ok3nko.eet

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Předání HTTP odpovědi do parseru v [EetClient] (docs/18, kap. 3.0, 3.7, 7.4). */
class EetClientOdpovedTest {

    private val signer = object : EetSigner {
        override val certificateDer = ByteArray(10) { it.toByte() }
        override fun sign(data: ByteArray) = ByteArray(256)
    }

    private val data = TrzbaData(
        eicPopl = "CZ00000019",
        idJednotky = 181,
        idPokl = "MOBIL1",
        poradCis = "2710000123",
        datTrzby = 1_799_465_128,
        celkTrzbaHalere = 45_000,
    )

    private val potvrzeni = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
        "<Odpoved><Hlavicka uuid_zpravy=\"u\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
        "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>"

    private suspend fun odeslat(engine: MockEngine, timeoutMillis: Long = 3_000): Pokus =
        withContext(Dispatchers.Default) {
            EetClient(EetEnvironment.PLAYGROUND, signer, HttpClient(engine), timeoutMillis)
                .odeslat(TrzbaHlavicka.prvni(1_799_465_129), data)
        }

    @Test
    fun presmerovaniPostNenasleduje() = runTest {
        var volani = 0
        val engine = MockEngine {
            volani++
            respond(
                content = potvrzeni,
                status = HttpStatusCode.Found,
                headers = headersOf(HttpHeaders.Location to listOf("https://jinde.example/eet"), "X-Global-Transaction-Id" to listOf("r1")),
            )
        }
        val r = assertIs<EetResult.Nedoruceno>(odeslat(engine).result)
        assertEquals(DuvodNedoruceni.REDIRECT, r.duvod)
        assertEquals(302, r.httpStatus)
        assertEquals("r1", r.transactionId)
        assertEquals(1, volani, "POST se nesmí přesměrovat")
    }

    @Test
    fun fault500JeSoapFault() = runTest {
        val engine = MockEngine {
            respond(
                content = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body><soapenv:Fault>" +
                    "<faultcode>soapenv:Server.Busy</faultcode><faultstring>Busy &amp; down</faultstring></soapenv:Fault></soapenv:Body></soapenv:Envelope>",
                status = HttpStatusCode.InternalServerError,
                headers = headersOf("X-Global-Transaction-Id", "f1"),
            )
        }
        val r = assertIs<EetResult.SoapFault>(odeslat(engine).result)
        assertEquals(DruhFaultu.SERVER, r.druh)
        assertEquals("soapenv:Server.Busy", r.faultcode)
        assertEquals("Busy & down", r.faultstring)
        assertEquals(500, r.httpStatus)
        assertEquals("f1", r.transactionId)
    }

    @Test
    fun htmlZProxyJeNeniXml() = runTest {
        val engine = MockEngine {
            respond(content = "<html><body>502 Bad Gateway</body></html>", status = HttpStatusCode.BadGateway)
        }
        val r = assertIs<EetResult.Nedoruceno>(odeslat(engine).result)
        assertEquals(DuvodNedoruceni.NENI_XML, r.duvod)
        assertEquals(502, r.httpStatus)
        assertNull(r.transactionId)
    }

    @Test
    fun prazdneAVelkeTelo() = runTest {
        val prazdne = assertIs<EetResult.Nedoruceno>(
            odeslat(MockEngine { respond(content = "", status = HttpStatusCode.ServiceUnavailable) }).result,
        )
        assertEquals(DuvodNedoruceni.HTTP, prazdne.duvod)
        assertEquals(503, prazdne.httpStatus)

        val velke = assertIs<EetResult.Nedoruceno>(
            odeslat(MockEngine { respond(content = potvrzeni + " ".repeat(70_000), status = HttpStatusCode.OK) }).result,
        )
        assertEquals(DuvodNedoruceni.TELO_PRILIS_VELKE, velke.duvod)
        assertEquals(200, velke.httpStatus)
    }

    @Test
    fun utf8DiakritikaVOdpovedi() = runTest {
        val engine = MockEngine {
            respond(
                content = "<s:Envelope xmlns:s=\"x\"><s:Body><Odpoved><Hlavicka/><Chyba kod=\"3\">Neplatný podpis – zpráva</Chyba></Odpoved></s:Body></s:Envelope>"
                    .encodeToByteArray(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/xml; charset=utf-8"),
            )
        }
        val r = assertIs<EetResult.Odmitnuto>(odeslat(engine).result)
        assertEquals(3, r.kod)
        assertEquals("Neplatný podpis – zpráva", r.text)
    }

    /**
     * UTF-8 BOM na začátku těla: `bodyAsText` ho (ověřeno 12. 12. 2026, Ktor 3.5.1, MockEngine) nechá
     * jako znak U+FEFF a `MiniXml` odpověď odmítne (`NENI_XML`) – bezpečný směr (tržba čeká), ale
     * při BOM od FS by žádná odpověď nebyla přijata. Povolené jsou jen tyto dva výsledky.
     */
    @Test
    fun bomNaZacatkuTela() = runTest {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val engine = MockEngine {
            respond(
                content = bom + potvrzeni.encodeToByteArray(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/xml; charset=utf-8"),
            )
        }
        val r = odeslat(engine).result
        assertTrue(
            r is EetResult.Prijato || (r is EetResult.Nedoruceno && r.duvod == DuvodNedoruceni.NENI_XML),
            "BOM nesmí vést na jiný výsledek: $r",
        )
    }

    @Test
    fun timeoutJeNedoruceno() = runTest {
        val engine = MockEngine {
            delay(30_000)
            respond(content = potvrzeni, status = HttpStatusCode.OK)
        }
        val pokus = odeslat(engine, timeoutMillis = 2_000)
        val r = assertIs<EetResult.Nedoruceno>(pokus.result)
        assertEquals(DuvodNedoruceni.TIMEOUT, r.duvod)
        assertNull(r.httpStatus)
        assertNull(r.transactionId)
        assertTrue(r.popis.contains("2000"), r.popis)
        assertTrue(pokus.durationMillis in 1_900L..10_000L, "${pokus.durationMillis}")
    }
}
