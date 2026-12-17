package cz.ok3nko.eet

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.xml.EetResponseParser
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Odpovědi podle příkladů z Popisu rozhraní v1.2, kap. 3.4.3 a 3.5.3; pravidla docs/18, kap. 3 a 7.1. */
class ResponseParserTest {

    private companion object {
        const val UUID = "123e4567-e89b-42d3-a456-426655440000"
        const val POK = "987a6be5-6af5-44f3-b4fc-987654321000-02"
        const val POK_PG = "987a6be5-6af5-44f3-b4fc-987654321000-ff"
        const val DAT_PRIJ = "2027-03-04T18:25:21+01:00"
        const val DAT_PRIJ_EPOCH = 1_804_181_121L
        const val TX = "452ba7806a71df6100036b61"
    }

    private fun soap(inner: String) = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
        "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">" +
        "<soapenv:Header><!-- podpis --></soapenv:Header>" +
        "<soapenv:Body>$inner</soapenv:Body></soapenv:Envelope>"

    private fun odpoved(inner: String) =
        soap("<eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/schema/v4\">$inner</eet:Odpoved>")

    private fun hlavicka(uuid: String? = UUID, datPrij: String? = DAT_PRIJ, extra: String = ""): String =
        "<eet:Hlavicka" + (uuid?.let { " uuid_zpravy=\"$it\"" } ?: "") +
            (datPrij?.let { " dat_prij=\"$it\"" } ?: "") + "$extra/>"

    private fun potvrzeni(pok: String? = POK, extra: String = ""): String =
        "<eet:Potvrzeni" + (pok?.let { " pok=\"$it\"" } ?: "") + "$extra/>"

    private fun chyba(kod: String?, text: String = "Text chyby", extra: String = ""): String =
        "<eet:Chyba" + (kod?.let { " kod=\"$it\"" } ?: "") + "$extra>$text</eet:Chyba>"

    private fun parse(body: String?, status: Int = 200, tx: String? = TX) =
        EetResponseParser.parse(status, body, tx, null)

    private fun neplatna(r: EetResult, duvod: DuvodNeplatnosti): EetResult.NeplatnaOdpoved {
        val n = assertIs<EetResult.NeplatnaOdpoved>(r, r.toString())
        assertEquals(duvod, n.duvod, r.toString())
        return n
    }

    private fun nedoruceno(r: EetResult, duvod: DuvodNedoruceni): EetResult.Nedoruceno {
        val n = assertIs<EetResult.Nedoruceno>(r, r.toString())
        assertEquals(duvod, n.duvod, r.toString())
        return n
    }

    // ------------------------------------------------------------------ Potvrzení

    @Test
    fun potvrzeniZProdukce() {
        val r = parse(odpoved(hlavicka() + potvrzeni()))
        assertIs<EetResult.Prijato>(r)
        assertEquals(POK, r.pok)
        assertEquals(UUID, r.uuidZpravy)
        assertEquals(DAT_PRIJ_EPOCH, r.datPrij)
        assertEquals(false, r.test)
        assertEquals(emptyList(), r.varovani)
        assertFalse(r.varovaniZkracena)
        assertEquals(200, r.httpStatus)
        assertEquals(TX, r.transactionId)
    }

    @Test
    fun playgroundSVarovanimi() {
        val r = parse(
            odpoved(
                "<eet:Hlavicka uuid_zpravy='$UUID' dat_prij='$DAT_PRIJ'/>" +
                    "<eet:Potvrzeni pok=\"$POK_PG\" test=\"true\"/>" +
                    "<eet:Varovani kod_varov=\"1\">" +
                    "EIC poplatnika v datove zprave se neshoduje s EIC v certifikatu</eet:Varovani>" +
                    "<eet:Varovani kod_varov=\"2\">Chybny format\n  EIC poverujiciho\tpoplatnika</eet:Varovani>",
            ),
            tx = null,
        )
        assertIs<EetResult.Prijato>(r)
        assertTrue(r.test)
        assertEquals(listOf(1, 2), r.varovani.map { it.kod })
        assertEquals("Chybny format EIC poverujiciho poplatnika", r.varovani[1].text)
        assertNull(r.transactionId)
    }

    @Test
    fun priznakTest() {
        fun test(v: String) = parse(odpoved(hlavicka() + potvrzeni(extra = " test=\"$v\"")))
        assertEquals(true, assertIs<EetResult.Prijato>(test("1")).test)
        assertEquals(true, assertIs<EetResult.Prijato>(test(" true\n")).test)
        assertEquals(false, assertIs<EetResult.Prijato>(test("0")).test)
        assertEquals(false, assertIs<EetResult.Prijato>(test("false")).test)
        neplatna(test("TRUE"), DuvodNeplatnosti.STRUKTURA)
        neplatna(test("yes"), DuvodNeplatnosti.STRUKTURA)
        neplatna(test(""), DuvodNeplatnosti.STRUKTURA)
        neplatna(test("truetrue"), DuvodNeplatnosti.STRUKTURA)
        neplatna(
            parse(odpoved(hlavicka() + potvrzeni(extra = " test=\"false\" x:test=\"true\" xmlns:x=\"urn:x\""))),
            DuvodNeplatnosti.STRUKTURA,
        )
        nedoruceno(
            parse(odpoved(hlavicka() + potvrzeni(extra = " test=\"true\" test=\"true\""))),
            DuvodNedoruceni.NENI_XML,
        )
        nedoruceno(parse(odpoved(hlavicka() + potvrzeni(extra = " test=true"))), DuvodNedoruceni.NENI_XML)
    }

    @Test
    fun neplatnyPok() {
        assertEquals("", neplatna(parse(odpoved(hlavicka() + potvrzeni(""))), DuvodNeplatnosti.POK_NEPLATNY).surovyPok)
        assertNull(neplatna(parse(odpoved(hlavicka() + potvrzeni(null))), DuvodNeplatnosti.POK_NEPLATNY).surovyPok)

        val spatne = listOf(
            " $POK",
            "\u00A0$POK",
            "987a6be5-6af5-14f3-b4fc-987654321000-02", // verze 1
            "987a6be5-6af5-44f3-b4fc-987654321000-2",
            "a".repeat(1000),
            "$POK\n",
            "987a6be5-6af5-44f3-b4fc-98765432100\u0663-02", // arabsko-indická číslice
        )
        spatne.forEach { pok ->
            val n = neplatna(parse(odpoved(hlavicka() + potvrzeni(pok))), DuvodNeplatnosti.POK_NEPLATNY)
            val s = n.surovyPok!!
            assertTrue(s.length <= 64, s)
            assertTrue(s.all { it.code in 0x20..0x7E }, s)
            assertEquals(UUID, n.uuidZpravy)
        }
        assertEquals(
            "a".repeat(64),
            neplatna(parse(odpoved(hlavicka() + potvrzeni("a".repeat(1000)))), DuvodNeplatnosti.POK_NEPLATNY).surovyPok,
        )
        assertEquals(
            POK,
            neplatna(parse(odpoved(hlavicka() + potvrzeni(" $POK"))), DuvodNeplatnosti.POK_NEPLATNY).surovyPok,
        )

        // velikost písmen -ff řeší core
        val ff = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni(POK.dropLast(2) + "FF"))))
        assertTrue(ff.pok.endsWith("-FF"))
    }

    @Test
    fun bezUuid() {
        val r = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka(uuid = null) + potvrzeni())))
        assertNull(r.uuidZpravy)
    }

    @Test
    fun neplatneDatPrij() {
        val spatne = listOf(
            null,
            "2027-02-30T18:25:21+01:00",
            "2027-03-04 18:25:21",
            "2027-03-04T18:25:21",
            "2019-12-31T23:59:59Z",
            "2100-01-01T00:00:00Z",
            "\uFF12\uFF10\uFF12\uFF17-03-04T18:25:21+01:00",
            "\u0662\u0660\u0662\u0667-03-04T18:25:21+01:00",
        )
        spatne.forEach { d ->
            val n = neplatna(parse(odpoved(hlavicka(datPrij = d) + potvrzeni())), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
            assertEquals(POK, n.surovyPok, d)
        }
        // hranice věrohodnosti
        assertEquals(
            1_577_836_800L,
            assertIs<EetResult.Prijato>(
                parse(odpoved(hlavicka(datPrij = "2020-01-01T00:00:00Z") + potvrzeni())),
            ).datPrij,
        )
        assertEquals(
            4_102_444_799L,
            assertIs<EetResult.Prijato>(
                parse(odpoved(hlavicka(datPrij = "2099-12-31T23:59:59Z") + potvrzeni())),
            ).datPrij,
        )
    }

    @Test
    fun strukturaOdpovedi() {
        val n = neplatna(parse(odpoved(hlavicka() + potvrzeni() + chyba("3"))), DuvodNeplatnosti.STRUKTURA)
        assertEquals(POK, n.surovyPok)
        neplatna(parse(odpoved(hlavicka() + potvrzeni() + potvrzeni())), DuvodNeplatnosti.STRUKTURA)
        neplatna(parse(odpoved(hlavicka() + hlavicka() + potvrzeni())), DuvodNeplatnosti.STRUKTURA)
        neplatna(parse(odpoved(hlavicka())), DuvodNeplatnosti.STRUKTURA)
        neplatna(parse(odpoved(potvrzeni())), DuvodNeplatnosti.STRUKTURA)
        neplatna(
            parse(odpoved(hlavicka() + potvrzeni(extra = " x:pok=\"$POK\" xmlns:x=\"urn:x\""))),
            DuvodNeplatnosti.STRUKTURA,
        )
        neplatna(
            parse(odpoved(hlavicka(extra = " x:uuid_zpravy=\"$UUID\" xmlns:x=\"urn:x\"") + potvrzeni())),
            DuvodNeplatnosti.STRUKTURA,
        )
    }

    @Test
    fun ostatniStruktura() {
        // Odpoved v jiném namespace se zpracuje (D6)
        val jiny =
            soap(
                "<x:Odpoved xmlns:x=\"urn:jiny\"><x:Hlavicka uuid_zpravy=\"$UUID\" dat_prij=\"$DAT_PRIJ\"/><x:Potvrzeni pok=\"$POK\"/></x:Odpoved>",
            )
        assertIs<EetResult.Prijato>(parse(jiny))

        val vHeader = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Header>" +
            "<Odpoved><Hlavicka uuid_zpravy=\"$UUID\" dat_prij=\"$DAT_PRIJ\"/><Potvrzeni pok=\"$POK\"/></Odpoved>" +
            "</soapenv:Header><soapenv:Body/></soapenv:Envelope>"
        nedoruceno(parse(vHeader), DuvodNedoruceni.NENI_XML)
        nedoruceno(
            parse(
                "<Odpoved><Hlavicka uuid_zpravy=\"$UUID\" dat_prij=\"$DAT_PRIJ\"/><Potvrzeni pok=\"$POK\"/></Odpoved>",
            ),
            DuvodNedoruceni.NENI_XML,
        )
        nedoruceno(
            parse(soap("<obal>" + "<Odpoved>" + hlavicka() + potvrzeni() + "</Odpoved></obal>")),
            DuvodNedoruceni.NENI_XML,
        )
    }

    @Test
    fun varovani() {
        val r1 = assertIs<EetResult.Prijato>(
            parse(
                odpoved(
                    hlavicka() + potvrzeni() +
                        "<eet:Varovani kod_varov=\"abc\">x</eet:Varovani><eet:Varovani kod_varov=\" 7 \">y</eet:Varovani>",
                ),
            ),
        )
        assertEquals(listOf(0, 7), r1.varovani.map { it.kod })
        for (spatny in listOf("0", "1000", "-1", "+1", "01", "\uFF13")) {
            val r =
                assertIs<EetResult.Prijato>(
                    parse(odpoved(hlavicka() + potvrzeni() + "<eet:Varovani kod_varov=\"$spatny\">x</eet:Varovani>")),
                )
            assertEquals(0, r.varovani.single().kod, spatny)
        }

        val uvnitr = assertIs<EetResult.Prijato>(
            parse(
                odpoved(
                    hlavicka() +
                        "<eet:Potvrzeni pok=\"$POK\"><eet:Varovani kod_varov=\"1\">x</eet:Varovani></eet:Potvrzeni>",
                ),
            ),
        )
        assertEquals(emptyList(), uvnitr.varovani)

        fun nVarovani(n: Int) = (1..n).joinToString("") { "<eet:Varovani kod_varov=\"$it\">v$it</eet:Varovani>" }
        val r11 = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni() + nVarovani(11))))
        assertEquals((1..10).toList(), r11.varovani.map { it.kod })
        assertTrue(r11.varovaniZkracena)
        val r10 = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni() + nVarovani(10))))
        assertEquals(10, r10.varovani.size)
        assertFalse(r10.varovaniZkracena)

        val dlouhe =
            assertIs<EetResult.Prijato>(
                parse(
                    odpoved(
                        hlavicka() + potvrzeni() + "<eet:Varovani kod_varov=\"1\">${"x".repeat(1000)}</eet:Varovani>",
                    ),
                ),
            )
        assertEquals(300, dlouhe.varovani.single().text.length)
    }

    // ------------------------------------------------------------------ Chyba

    @Test
    fun chybyPodleVzoru() {
        val r7 = parse(
            odpoved(
                "<eet:Hlavicka uuid_zpravy=\"$UUID\" dat_odmit=\"$DAT_PRIJ\"/>" +
                    chyba("7", "Datova zprava evidovane trzby je v nespravnem formatu"),
            ),
        )
        assertIs<EetResult.Odmitnuto>(r7)
        assertEquals(7, r7.kod)
        assertEquals(UUID, r7.uuidZpravy)
        assertEquals(false, r7.test)
        assertEquals(200, r7.httpStatus)
        assertEquals(TX, r7.transactionId)

        val r3 = parse(odpoved("<eet:Hlavicka dat_odmit=\"$DAT_PRIJ\"/>" + chyba("3", "Neplatny podpis")))
        assertIs<EetResult.Odmitnuto>(r3)
        assertEquals(3, r3.kod)
        assertNull(r3.uuidZpravy)

        val docasna = parse(
            odpoved(
                "<eet:Hlavicka dat_odmit=\"$DAT_PRIJ\"/>" +
                    chyba("-1", "Docasna technicka chyba zpracovani –\n  odeslete prosim datovou zpravu pozdeji"),
            ),
        )
        assertIs<EetResult.DocasnaChyba>(docasna)
        assertEquals(-1, docasna.kod)
        assertEquals("Docasna technicka chyba zpracovani – odeslete prosim datovou zpravu pozdeji", docasna.text)

        val pg = parse(
            odpoved(
                "<eet:Hlavicka uuid_zpravy=\"$UUID\" dat_odmit=\"$DAT_PRIJ\"/>" +
                    chyba("4", "Neplatny certifikat", " test=\"true\""),
            ),
        )
        assertIs<EetResult.Odmitnuto>(pg)
        assertTrue(pg.test)
    }

    @Test
    fun kodyChyb() {
        fun kod(k: String) = parse(odpoved(hlavicka() + chyba(k)))
        for (k in listOf(8, -2, -999)) assertEquals(k, assertIs<EetResult.DocasnaChyba>(kod("$k")).kod)
        assertEquals(4, assertIs<EetResult.Odmitnuto>(kod("4")).kod)
        for (k in listOf(1, 5, 999)) assertEquals(k, assertIs<EetResult.Odmitnuto>(kod("$k")).kod)

        val ok = parse(
            odpoved(
                hlavicka() +
                    chyba(
                        "0",
                        "Datovou zpravu evidovane trzby v overovacim modu se podarilo zpracovat",
                        " test=\"true\"",
                    ) +
                    "<eet:Varovani kod_varov=\"5\">Datum a cas prijeti trzby je novejsi nez datum a cas prijeti zpravy</eet:Varovani>",
            ),
        )
        assertIs<EetResult.OverenoOk>(ok)
        assertTrue(ok.test)
        assertEquals(UUID, ok.uuidZpravy)
        assertEquals(listOf(5), ok.varovani.map { it.kod })
    }

    @Test
    fun neplatnyKodChyby() {
        for (k in listOf(null, "abc", "1000", "+3", "-0", "008", "", "\uFF13", "\u00A03", "3 3", "-")) {
            neplatna(parse(odpoved(hlavicka() + chyba(k))), DuvodNeplatnosti.STRUKTURA)
        }
        neplatna(
            parse(odpoved(hlavicka() + chyba("3", extra = " x:kod=\"-1\" xmlns:x=\"urn:x\""))),
            DuvodNeplatnosti.STRUKTURA,
        )
        assertEquals(3, assertIs<EetResult.Odmitnuto>(parse(odpoved(hlavicka() + chyba(" 3 ")))).kod)
        assertEquals(3, assertIs<EetResult.Odmitnuto>(parse(odpoved(hlavicka() + chyba("3\n")))).kod)
        assertEquals(3, assertIs<EetResult.Odmitnuto>(parse(odpoved(hlavicka() + chyba("3&#xA;")))).kod)
    }

    @Test
    fun chybaBezHlavicky() {
        assertEquals(-1, assertIs<EetResult.DocasnaChyba>(parse(odpoved(chyba("-1")))).kod)
        assertEquals(2, assertIs<EetResult.Odmitnuto>(parse(odpoved(chyba("2")))).kod)
    }

    // ------------------------------------------------------------------ Fault (R28)

    private fun fault11(code: String?, string: String? = "chyba", extra: String = "") = soap(
        "<soapenv:Fault>" + (code?.let { "<faultcode>$it</faultcode>" } ?: "") +
            (string?.let { "<faultstring>$it</faultstring>" } ?: "") + extra + "</soapenv:Fault>",
    )

    private fun druh(code: String?) = assertIs<EetResult.SoapFault>(parse(fault11(code), 500)).druh

    @Test
    fun faultServer() {
        for (c in listOf(
            "soapenv:Server",
            "Server",
            "soap:Server.Busy",
            "env:Receiver",
            "x:Server",
            " soapenv:Server ",
            "\nServer\t",
        )) {
            assertEquals(DruhFaultu.SERVER, druh(c), c)
        }
    }

    @Test
    fun faultClient() {
        for (c in listOf("soapenv:Client", "Client.Authentication", "Sender", "s:Client.A.B")) {
            assertEquals(DruhFaultu.CLIENT, druh(c), c)
        }
    }

    @Test
    fun faultNerozpoznany() {
        for (c in listOf(
            "server",
            "SERVER",
            "soapenv:client",
            "VersionMismatch",
            "soapenv:MustUnderstand",
            "a:b:Server",
            ".Server",
            "Ser ver",
        )) {
            assertEquals(DruhFaultu.NEROZPOZNANY, druh(c), c)
        }
    }

    /** Rozhodnutí autora (12. 12. 2026): Fault bez kódu nebo s prázdným kódem → NeplatnaOdpoved(STRUKTURA). */
    @Test
    fun faultBezKoduJeNeplatnaOdpoved() {
        val pripady = listOf(
            soap("<soapenv:Fault/>"),
            fault11(null),
            fault11(null, null),
            fault11(""),
            fault11(" \t\r\n "),
            fault11(null, extra = "<detail><faultcode>soapenv:Server</faultcode></detail>"),
            soap("<env:Fault><env:Code/><env:Reason><env:Text>x</env:Text></env:Reason></env:Fault>"),
            soap("<env:Fault><env:Code><env:Value/></env:Code></env:Fault>"),
            soap("<env:Fault><env:Code><env:Value>\n </env:Value></env:Code></env:Fault>"),
            soap(
                "<env:Fault><env:Code><env:Subcode><env:Value>env:Receiver</env:Value></env:Subcode></env:Code></env:Fault>",
            ),
        )
        for (f in pripady) {
            val n = neplatna(parse(f, 500), DuvodNeplatnosti.STRUKTURA)
            assertEquals(500, n.httpStatus)
            assertEquals(TX, n.transactionId)
        }
        // přítomný neprázdný, ale neznámý kód zůstává NEROZPOZNANY
        assertEquals(DruhFaultu.NEROZPOZNANY, druh("soapenv:"))
        assertEquals(DruhFaultu.NEROZPOZNANY, druh("&#x2E;"))
    }

    @Test
    fun faultStatusAText() {
        val r200 = assertIs<EetResult.SoapFault>(parse(fault11("soapenv:Server"), 200))
        assertEquals(200, r200.httpStatus)
        assertEquals(TX, r200.transactionId)

        val r = assertIs<EetResult.SoapFault>(parse(fault11("soapenv:Client", "Bad &amp; wrong"), 500))
        assertEquals(DruhFaultu.CLIENT, r.druh)
        assertEquals("soapenv:Client", r.faultcode)
        assertEquals("Bad & wrong", r.faultstring)
        assertEquals(500, r.httpStatus)
    }

    @Test
    fun fault12() {
        val f = soap(
            "<env:Fault xmlns:env=\"http://www.w3.org/2003/05/soap-envelope\">" +
                "<env:Code><env:Value>env:Receiver</env:Value></env:Code>" +
                "<env:Reason><env:Text xml:lang=\"en\">Docasne nedostupne</env:Text>" +
                "<env:Text xml:lang=\"cs\">jiny</env:Text></env:Reason>" +
                "</env:Fault>",
        )
        val r = assertIs<EetResult.SoapFault>(parse(f, 500))
        assertEquals(DruhFaultu.SERVER, r.druh)
        assertEquals("env:Receiver", r.faultcode)
        assertEquals("Docasne nedostupne", r.faultstring)
    }

    @Test
    fun faultStruktura() {
        neplatna(
            parse(fault11("soapenv:Server", extra = "<faultcode>soapenv:Client</faultcode>")),
            DuvodNeplatnosti.STRUKTURA,
        )
        neplatna(
            parse(fault11("soapenv:Server", extra = "<faultstring>dalsi</faultstring>")),
            DuvodNeplatnosti.STRUKTURA,
        )
        neplatna(
            parse(fault11("soapenv:Client", extra = "<Code><Value>env:Receiver</Value></Code>")),
            DuvodNeplatnosti.STRUKTURA,
        )
        neplatna(
            parse(
                soap(
                    "<soapenv:Fault><faultcode>soapenv:Server</faultcode></soapenv:Fault><Odpoved>${hlavicka()}${potvrzeni()}</Odpoved>",
                ),
            ),
            DuvodNeplatnosti.STRUKTURA,
        )
    }

    // ------------------------------------------------------------------ Status, Nedoručeno

    @Test
    fun statusNerozhoduje() {
        assertEquals(500, assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni()), 500)).httpStatus)
        assertEquals(3, assertIs<EetResult.Odmitnuto>(parse(odpoved(hlavicka() + chyba("3")), 500)).kod)
    }

    @Test
    fun presmerovani() {
        for (s in listOf(301, 302, 307, 399)) {
            val n = nedoruceno(parse(odpoved(hlavicka() + potvrzeni()), s), DuvodNedoruceni.REDIRECT)
            assertEquals(s, n.httpStatus)
            assertEquals(TX, n.transactionId)
        }
    }

    @Test
    fun neniXml() {
        val pripady = listOf(
            "<html><body>proxy</body></html>",
            "<!DOCTYPE x [<!ENTITY a 'b'>]><x/>",
            "<?xml version=\"1.0\"?><Odpoved/>",
            "<soapenv:Envelope xmlns:soapenv=\"s\"><soapenv:Header/></soapenv:Envelope>",
            "<soapenv:Envelope xmlns:soapenv=\"s\"><soapenv:Body/><soapenv:Body/></soapenv:Envelope>",
            soap("<Fault><faultstring>&foo;</faultstring></Fault>"),
            soap("<Fault><faultstring>&#0;</faultstring></Fault>"),
            soap("<Fault><faultstring>&#xD800;</faultstring></Fault>"),
            soap("<Fault><faultstring>&#x110000;</faultstring></Fault>"),
            soap("<a:Fault></b:Fault>"),
            odpoved(hlavicka() + "<eet:Potvrzeni pok=x pok=\"$POK\"/>"),
            odpoved(hlavicka() + "<eet:Potvrzeni pok=\"$POK/>"),
            "neni to xml",
            soap(""),
        )
        pripady.forEach { nedoruceno(parse(it, 502), DuvodNedoruceni.NENI_XML) }

        val prazdne = nedoruceno(parse("", 503), DuvodNedoruceni.HTTP)
        assertEquals(503, prazdne.httpStatus)
        nedoruceno(parse(null, 503), DuvodNedoruceni.HTTP)
        nedoruceno(parse(" \r\n\t", 200), DuvodNedoruceni.HTTP)

        nedoruceno(parse(odpoved(hlavicka() + potvrzeni()) + " ".repeat(65_536)), DuvodNedoruceni.TELO_PRILIS_VELKE)
        // přesně na limitu se ještě parsuje
        val telo = odpoved(hlavicka() + potvrzeni())
        assertIs<EetResult.Prijato>(parse(telo + " ".repeat(65_536 - telo.length)))
    }

    @Test
    fun ocisteniTextu() {
        val tx = "a".repeat(50) + "\r\n" + "\u202E" + "b".repeat(50)
        val r = parse(fault11("soapenv:Server", "Chyba\u202E\u0085zprávy\u2060 konec"), tx = tx)
        assertIs<EetResult.SoapFault>(r)
        val t = r.transactionId!!
        assertEquals(64, t.length)
        assertTrue(t.all { it.code in 0x20..0x7E }, t)
        assertEquals("Chyba zprávy konec", r.faultstring)

        // zkrácení nerozdělí pár surrogátů
        val emoji = "😀"
        val dlouhy = "x".repeat(299) + emoji + "yyy"
        val f = assertIs<EetResult.SoapFault>(parse(fault11("Server", dlouhy)))
        assertEquals("x".repeat(299) + emoji, f.faultstring)
        val f2 = assertIs<EetResult.SoapFault>(parse(fault11("Server", "x".repeat(300) + emoji)))
        assertEquals("x".repeat(300), f2.faultstring)

        // faultcode max. 100
        assertEquals(100, assertIs<EetResult.SoapFault>(parse(fault11("Server." + "a".repeat(200)))).faultcode.length)

        // popis neobsahuje obsah vstupu
        val tajne = "TAJNY-OBSAH-12345"
        val popisy = listOf(
            parse("<html>$tajne</html>", 502),
            parse(soap("<Fault><faultstring>&$tajne;</faultstring></Fault>")),
            parse(odpoved(hlavicka() + potvrzeni(tajne))),
            parse(odpoved(hlavicka() + chyba(tajne))),
            parse(odpoved(hlavicka(datPrij = tajne) + potvrzeni())),
            parse("<$tajne></x>"),
        ).map {
            when (it) {
                is EetResult.Nedoruceno -> it.popis
                is EetResult.NeplatnaOdpoved -> it.popis
                else -> error("neočekávaný výsledek $it")
            }
        }
        popisy.forEach { assertFalse(tajne in it, it) }
        popisy.forEach { assertTrue(it.length <= 200, it) }
    }

    // ------------------------------------------------------------------ nikdy nevyhodí

    private val vzory = listOf(
        odpoved(hlavicka() + potvrzeni()),
        odpoved(
            "<eet:Hlavicka uuid_zpravy=\"$UUID\" dat_prij=\"$DAT_PRIJ\"/><eet:Potvrzeni pok=\"$POK_PG\" test=\"true\"/><eet:Varovani kod_varov=\"1\">EIC</eet:Varovani>",
        ),
        odpoved("<eet:Hlavicka uuid_zpravy=\"$UUID\" dat_odmit=\"$DAT_PRIJ\"/>" + chyba("7", "Datova zprava")),
        odpoved("<eet:Hlavicka dat_odmit=\"$DAT_PRIJ\"/>" + chyba("-1", "Docasna &amp; chyba")),
        fault11("soapenv:Server", "Bad &amp; wrong &#x10FFFF;"),
    )

    private fun overVysledek(r: EetResult, status: Int, tx: String?) {
        assertEquals(status, r.httpStatus, r.toString())
        assertEquals(tx, r.transactionId, r.toString())
    }

    @Test
    fun zkraceneVzoryNevyhodi() {
        vzory.forEach { v ->
            for (n in 0..v.length) {
                val r = EetResponseParser.parse(200, v.substring(0, n), "tx", EetEnvironment.PLAYGROUND)
                overVysledek(r, 200, "tx")
            }
        }
    }

    @Test
    fun hlubokeZanoreniNevyhodi() {
        val hluboke = "<a>".repeat(8_000) + "</a>".repeat(8_000) // pod limitem délky těla
        nedoruceno(EetResponseParser.parse(200, hluboke, null, null), DuvodNedoruceni.NENI_XML)
        val vBody = soap("<x>".repeat(5_000) + "</x>".repeat(5_000))
        nedoruceno(EetResponseParser.parse(200, vBody, null, null), DuvodNedoruceni.NENI_XML)
    }

    @Test
    fun nahodnyVstupNevyhodi() {
        val rnd = Random(20261212)
        val abeceda = "<>/=\"'&;:#x? \n\tabcAZ09-.!\u00A0\u202E\uD800"
        repeat(3_000) {
            val len = rnd.nextInt(0, 300)
            val s = buildString { repeat(len) { append(abeceda[rnd.nextInt(abeceda.length)]) } }
            val status = rnd.nextInt(100, 600)
            val r = EetResponseParser.parse(status, s, "t", EetEnvironment.PLAYGROUND)
            overVysledek(r, status, "t")
        }
    }

    @Test
    fun mutaceVzoruNevyhodi() {
        val rnd = Random(42)
        val znaky = "<>&\"'=:;/"
        repeat(10_000) { k ->
            val v = vzory[k % vzory.size]
            val sb = StringBuilder(v)
            repeat(rnd.nextInt(1, 4)) {
                if (sb.isEmpty()) return@repeat
                val p = rnd.nextInt(sb.length)
                when (rnd.nextInt(3)) {
                    0 -> sb.deleteAt(p)
                    1 -> sb.insert(p, sb[p])
                    else -> sb[p] = znaky[rnd.nextInt(znaky.length)]
                }
            }
            val r = EetResponseParser.parse(200, sb.toString(), "tx", EetEnvironment.PLAYGROUND)
            overVysledek(r, 200, "tx")
            if (r is EetResult.Prijato) {
                // přijetí po mutaci jen s platným POK a dat_prij
                assertEquals(39, r.pok.length)
                assertTrue(r.datPrij in 1_577_836_800L until 4_102_444_800L)
            }
        }
    }
}
