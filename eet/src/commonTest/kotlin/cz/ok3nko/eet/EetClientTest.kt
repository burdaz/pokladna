package cz.ok3nko.eet

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EetClientTest {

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

    @Test
    fun odesleSoapSHlavickamiAVyhodnotiPotvrzeni() = runTest {
        var seenBody = ""
        var seenAction: String? = null
        var seenContentType: String? = null
        val engine = MockEngine { request ->
            seenBody = request.body.toByteArray().decodeToString()
            seenAction = request.headers["SOAPAction"]
            seenContentType = request.body.contentType?.toString()
            val uuid = Regex("uuid_zpravy=\"([^\"]+)\"").find(seenBody)!!.groupValues[1]
            respond(
                content = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
                    "<Odpoved xmlns=\"http://fs.gov.cz/eet/schema/v4\">" +
                    "<Hlavicka uuid_zpravy=\"$uuid\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
                    "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>",
                status = HttpStatusCode.OK,
                headers = headersOf("X-Global-Transaction-Id", "abc123"),
            )
        }
        val client = EetClient(EetEnvironment.PLAYGROUND, signer, HttpClient(engine))
        // withTimeout v klientovi by v runTest běžel ve virtuálním čase, MockEngine ale na IO dispatcheru
        val pokus = withContext(Dispatchers.Default) { client.odeslat(TrzbaHlavicka.prvni(1_799_465_129), data) }

        val prijato = assertIs<EetResult.Prijato>(pokus.result)
        assertEquals(pokus.uuidZpravy, prijato.uuidZpravy)
        assertEquals(200, prijato.httpStatus)
        assertEquals(1_799_465_129L, prijato.datPrij)
        assertEquals("abc123", prijato.transactionId)
        assertEquals(EetXml.SOAP_ACTION, seenAction)
        assertEquals("text/xml; charset=utf-8", seenContentType)
        assertTrue(seenBody.contains("celk_trzba=\"450.00\""), seenBody)
        assertTrue(seenBody.contains("dat_trzby=\"2027-01-09T04:25:28+01:00\""))
        assertTrue(seenBody.contains("prvni_zaslani=\"true\""))
    }

    @Test
    fun chybaSiteJeNedoruceno() = runTest {
        val engine = MockEngine { throw RuntimeException("no network") }
        val pokus = withContext(Dispatchers.Default) {
            EetClient(EetEnvironment.PLAYGROUND, signer, HttpClient(engine))
                .odeslat(TrzbaHlavicka.opakovani(1_799_465_200), data)
        }
        val r = assertIs<EetResult.Nedoruceno>(pokus.result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertEquals(null, r.httpStatus)
        assertTrue(r.popis.startsWith("RuntimeException"), r.popis)
        assertEquals(false, pokus.prvniZaslani)
    }
}
