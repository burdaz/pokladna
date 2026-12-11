package cz.ok3nko.eet

import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.xml.EetResponseParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Odpovědi podle příkladů z Popisu rozhraní v1.2, kap. 3.4.3 a 3.5.3. */
class ResponseParserTest {

    private fun soap(inner: String) =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">" +
            "<soapenv:Header><!-- podpis --></soapenv:Header>" +
            "<soapenv:Body>$inner</soapenv:Body></soapenv:Envelope>"

    private fun odpoved(inner: String) =
        soap("<eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/schema/v4\">$inner</eet:Odpoved>")

    @Test
    fun potvrzeniZProdukce() {
        val r = EetResponseParser.parse(
            200,
            odpoved(
                "<eet:Hlavicka uuid_zpravy=\"123e4567-e89b-42d3-a456-426655440000\" dat_prij=\"2027-03-04T18:25:21+01:00\"/>" +
                    "<eet:Potvrzeni pok=\"987a6be5-6af5-44f3-b4fc-987654321000-02\"/>",
            ),
            "452ba7806a71df6100036b61",
        )
        assertIs<EetResult.Prijato>(r)
        assertEquals("987a6be5-6af5-44f3-b4fc-987654321000-02", r.pok)
        assertEquals("2027-03-04T18:25:21+01:00", r.datPrij)
        assertEquals(false, r.test)
        assertEquals("452ba7806a71df6100036b61", r.transactionId)
    }

    @Test
    fun playgroundSVarovanimi() {
        val r = EetResponseParser.parse(
            200,
            odpoved(
                "<eet:Hlavicka uuid_zpravy='123e4567-e89b-42d3-a456-426655440000' dat_prij='2027-03-04T18:25:21+01:00'/>" +
                    "<eet:Potvrzeni pok=\"987a6be5-6af5-44f3-b4fc-987654321000-ff\" test=\"true\"/>" +
                    "<eet:Varovani kod_varov=\"1\">EIC poplatnika v datove zprave se neshoduje s EIC v certifikatu</eet:Varovani>" +
                    "<eet:Varovani kod_varov=\"2\">Chybny format EIC poverujiciho poplatnika</eet:Varovani>",
            ),
            null,
        )
        assertIs<EetResult.Prijato>(r)
        assertTrue(r.test)
        assertEquals(listOf(1, 2), r.varovani.map { it.kod })
        assertEquals("Chybny format EIC poverujiciho poplatnika", r.varovani[1].text)
    }

    @Test
    fun chyby() {
        val docasna = EetResponseParser.parse(
            200,
            odpoved("<eet:Hlavicka dat_odmit=\"2027-03-04T18:25:21+01:00\"/><eet:Chyba kod=\"-1\">Docasna technicka chyba</eet:Chyba>"),
            null,
        )
        assertIs<EetResult.DocasnaChyba>(docasna)
        assertEquals(-1, docasna.kod)

        val r7 = EetResponseParser.parse(200, odpoved("<eet:Hlavicka/><eet:Chyba kod=\"7\">Datova zprava je prilis velka</eet:Chyba>"), null)
        assertIs<EetResult.Odmitnuto>(r7)
        assertEquals(7, r7.kod)

        val r0 = EetResponseParser.parse(
            200,
            odpoved("<eet:Hlavicka/><eet:Chyba kod=\"0\" test=\"true\">Datovou zpravu evidovane trzby v overovacim modu se podarilo zpracovat</eet:Chyba>"),
            null,
        )
        assertIs<EetResult.OverenoOk>(r0)
        assertTrue(r0.test)
    }

    @Test
    fun soapFaultAPrazdnaOdpoved() {
        val fault = soap("<soapenv:Fault><faultcode>soapenv:Client</faultcode><faultstring>Bad &amp; wrong</faultstring></soapenv:Fault>")
        val r = EetResponseParser.parse(500, fault, null)
        assertIs<EetResult.Odmitnuto>(r)
        assertEquals("Bad & wrong", r.text)

        assertIs<EetResult.Nedoruceno>(EetResponseParser.parse(503, "", null))
        assertIs<EetResult.Nedoruceno>(EetResponseParser.parse(502, "<html><body>proxy</body></html>", null))
        assertIs<EetResult.Nedoruceno>(EetResponseParser.parse(200, "<!DOCTYPE x [<!ENTITY a 'b'>]><x/>", null))
    }
}
