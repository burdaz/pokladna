package cz.ok3nko.eet

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.xml.EetResponseParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Okrajové případy parseru odpovědi (docs/18, kap. 3 a 7.1) nad rámec [ResponseParserTest]:
 * hlavně cesty, kde by sporná odpověď mohla skončit jako `Prijato` nebo nevratně `Odmitnuto`/`SoapFault(CLIENT)`.
 */
class ResponseParserOkrajeTest {

    private companion object {
        const val UUID = "123e4567-e89b-42d3-a456-426655440000"
        const val POK = "987a6be5-6af5-44f3-b4fc-987654321000-02"
        const val DAT_PRIJ = "2027-03-04T18:25:21+01:00"
        const val DAT_PRIJ_EPOCH = 1_804_181_121L
        const val OD = 1_577_836_800L // 2020-01-01T00:00:00Z
        const val DO = 4_102_444_800L // 2100-01-01T00:00:00Z
        const val TX = "tx-1"
    }

    private fun soap(inner: String) = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">" +
        "<soapenv:Body>$inner</soapenv:Body></soapenv:Envelope>"

    private fun odpoved(inner: String) =
        soap("<eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/schema/v4\">$inner</eet:Odpoved>")

    private fun hlavicka(uuid: String = UUID, datPrij: String = DAT_PRIJ, extra: String = "") =
        "<eet:Hlavicka uuid_zpravy=\"$uuid\" dat_prij=\"$datPrij\"$extra/>"

    private fun potvrzeni(pok: String = POK, extra: String = "") = "<eet:Potvrzeni pok=\"$pok\"$extra/>"

    private fun chyba(kod: String, text: String = "Text", extra: String = "") =
        "<eet:Chyba kod=\"$kod\"$extra>$text</eet:Chyba>"

    private fun parse(body: String?, status: Int = 200, tx: String? = TX) = EetResponseParser.parse(status, body, tx)

    private fun neplatna(r: EetResult, duvod: DuvodNeplatnosti): EetResult.NeplatnaOdpoved {
        val n = assertIs<EetResult.NeplatnaOdpoved>(r, r.toString())
        assertEquals(duvod, n.duvod, r.toString())
        assertEquals(TX, n.transactionId, r.toString())
        return n
    }

    private fun nedoruceno(r: EetResult, duvod: DuvodNedoruceni): EetResult.Nedoruceno {
        val n = assertIs<EetResult.Nedoruceno>(r, r.toString())
        assertEquals(duvod, n.duvod, r.toString())
        return n
    }

    private fun fault(inner: String, status: Int = 500) = parse(soap("<soapenv:Fault>$inner</soapenv:Fault>"), status)

    // ------------------------------------------------------------------ dat_prij: hranice věrohodnosti v UTC

    @Test
    fun datPrijHraniceRokuPodleUtcVcetneOffsetu() {
        fun dat(d: String) = parse(odpoved(hlavicka(datPrij = d) + potvrzeni()))
        // místně 2020, ale v UTC ještě 2019
        neplatna(dat("2020-01-01T00:59:59+01:00"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        assertEquals(OD, assertIs<EetResult.Prijato>(dat("2020-01-01T01:00:00+01:00")).datPrij)
        // místně 2099, ale v UTC už 2100
        neplatna(dat("2099-12-31T23:59:59-00:01"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        neplatna(dat("2099-12-31T23:00:00-01:00"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        // místně 2100, v UTC ještě 2099 → věrohodné (kap. 3.2: rok v UTC)
        assertEquals(DO - 1_800, assertIs<EetResult.Prijato>(dat("2100-01-01T00:30:00+01:00")).datPrij)
        // zlomky se zahodí, nesmí přehoupnout přes hranici
        assertEquals(DO - 1, assertIs<EetResult.Prijato>(dat("2099-12-31T23:59:59.999999999Z")).datPrij)
        neplatna(dat("2019-12-31T23:59:59.999999999Z"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        // extrémy, které nesmí přetéct
        neplatna(dat("0000-01-01T00:00:00Z"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        neplatna(dat("9999-12-31T23:59:59-14:00"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        neplatna(dat("1970-01-01T00:00:00Z"), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
    }

    @Test
    fun datPrijLetniCasAEntity() {
        // SELČ: 2027-07-01T12:00:00+02:00 = 10:00:00Z
        assertEquals(
            1_814_436_000L,
            assertIs<EetResult.Prijato>(
                parse(odpoved(hlavicka(datPrij = "2027-07-01T12:00:00+02:00") + potvrzeni())),
            ).datPrij,
        )
        // znakové odkazy v hodnotě atributu jsou platné XML – po dekódování stejné datum
        assertEquals(
            DAT_PRIJ_EPOCH,
            assertIs<EetResult.Prijato>(
                parse(odpoved(hlavicka(datPrij = "2027-03-04T18:25:21&#x2B;01:00") + potvrzeni())),
            ).datPrij,
        )
        // NBSP / ideografická mezera nejsou XML whitespace → neplatné
        for (d in listOf("\u00A0$DAT_PRIJ", "$DAT_PRIJ\u00A0", "\u3000$DAT_PRIJ", "$DAT_PRIJ\u200B")) {
            neplatna(parse(odpoved(hlavicka(datPrij = d) + potvrzeni())), DuvodNeplatnosti.DAT_PRIJ_NEPLATNY)
        }
    }

    @Test
    fun zdvojeneDatPrijATestNaChybe() {
        neplatna(
            parse(odpoved(hlavicka(extra = " x:dat_prij=\"2030-01-01T00:00:00Z\" xmlns:x=\"urn:x\"") + potvrzeni())),
            DuvodNeplatnosti.STRUKTURA,
        )
        neplatna(
            parse(odpoved(hlavicka() + chyba("3", extra = " test=\"true\" x:test=\"false\" xmlns:x=\"urn:x\""))),
            DuvodNeplatnosti.STRUKTURA,
        )
        // zdvojený necitlivý atribut (dat_odmit) nevadí
        assertEquals(
            3,
            assertIs<EetResult.Odmitnuto>(
                parse(
                    odpoved(
                        "<eet:Hlavicka dat_odmit=\"$DAT_PRIJ\" x:dat_odmit=\"$DAT_PRIJ\" xmlns:x=\"urn:x\"/>" + chyba(
                            "3",
                        ),
                    ),
                ),
            ).kod,
        )
    }

    // ------------------------------------------------------------------ struktura Body

    @Test
    fun dvojiOdpovedNeboFaultVBody() {
        val o = "<Odpoved>${hlavicka()}${potvrzeni()}</Odpoved>"
        val n = neplatna(parse(soap(o + o)), DuvodNeplatnosti.STRUKTURA)
        assertNull(n.surovyPok)
        val f = "<soapenv:Fault><faultcode>soapenv:Client</faultcode><faultstring>x</faultstring></soapenv:Fault>"
        neplatna(parse(soap(f + f)), DuvodNeplatnosti.STRUKTURA)
        // Odpoved s Chybou 3 a k ní Fault Client → nikdy Odmitnuto ani CLIENT
        neplatna(parse(soap("<Odpoved>${chyba("3")}</Odpoved>$f")), DuvodNeplatnosti.STRUKTURA)
        // cizí sourozenec v Body se ignoruje
        assertIs<EetResult.Prijato>(parse(soap("<jiny/>$o<dalsi>x</dalsi>")))
    }

    @Test
    fun potvrzeniAChybaJenJakoPrimeDeti() {
        // Chyba zanořená v Hlavicce se nepočítá – rozhodují jen přímé děti Odpoved
        val vHlavicce = "<eet:Hlavicka uuid_zpravy=\"$UUID\" dat_prij=\"$DAT_PRIJ\">${chyba("3")}</eet:Hlavicka>"
        neplatna(parse(odpoved(vHlavicce)), DuvodNeplatnosti.STRUKTURA)
        // Potvrzeni zanořené v jiném prvku → bez Potvrzeni i Chyby
        neplatna(parse(odpoved(hlavicka() + "<obal>${potvrzeni()}</obal>")), DuvodNeplatnosti.STRUKTURA)
        // pořadí xs:sequence se toleruje
        assertIs<EetResult.Prijato>(
            parse(odpoved(potvrzeni() + "<eet:Varovani kod_varov=\"1\">v</eet:Varovani>" + hlavicka())),
        )
    }

    @Test
    fun pokPresnaMaskaBezOrezu() {
        fun pok(p: String) = parse(odpoved(hlavicka() + potvrzeni(p)))
        // hodnoty délky 39, které maska nesmí pustit
        val spatne = listOf(
            "987a6be5-6af5-44f3-b4fc-987654321000-0g", // ne-hex
            "987a6be5-6af5-44f3-c4fc-987654321000-02", // varianta c
            "987a6be5-6af5-44f3-b4fc-987654321000 02", // mezera místo pomlčky
            "987a6be5_6af5-44f3-b4fc-987654321000-02",
            "987a6be5-6af5-44f3-b4fc-98765432100\n-02",
            "987a6be5-6af5-44f3-b4fc-9876543210000-2", // posunutá pomlčka
            "987a6be5-6af5-44f3-b4fc-98765432100\uFF10-02", // plnošířková 0
        )
        spatne.forEach { p ->
            assertEquals(39, p.length, p)
            neplatna(pok(p), DuvodNeplatnosti.POK_NEPLATNY)
        }
        // velká písmena hex maska povoluje
        assertEquals(POK.uppercase(), assertIs<EetResult.Prijato>(pok(POK.uppercase())).pok)
        // znakový odkaz na mezeru se dekóduje a POK zneplatní
        neplatna(pok("$POK&#x20;"), DuvodNeplatnosti.POK_NEPLATNY)
        // Prijato nese POK v surovém (neočištěném) tvaru
        assertEquals(POK, assertIs<EetResult.Prijato>(pok(POK)).pok)
    }

    @Test
    fun kodChybyOkraje() {
        fun kod(k: String) = parse(odpoved(hlavicka() + chyba(k)))
        neplatna(kod("-1000"), DuvodNeplatnosti.STRUKTURA)
        neplatna(kod("-01"), DuvodNeplatnosti.STRUKTURA)
        neplatna(kod("00"), DuvodNeplatnosti.STRUKTURA)
        neplatna(kod("8\u00A0"), DuvodNeplatnosti.STRUKTURA)
        neplatna(kod("−" + "1"), DuvodNeplatnosti.STRUKTURA) // typografické minus
        neplatna(kod("\u0663"), DuvodNeplatnosti.STRUKTURA)
        neplatna(kod("3.0"), DuvodNeplatnosti.STRUKTURA)
        neplatna(kod("0x3"), DuvodNeplatnosti.STRUKTURA)
        // -0 nesmí vést na OverenoOk; 0 s ořezem ano
        neplatna(kod(" -0 "), DuvodNeplatnosti.STRUKTURA)
        assertIs<EetResult.OverenoOk>(kod("\t0\r\n"))
        // krajní hodnoty a 8
        assertEquals(-999, assertIs<EetResult.DocasnaChyba>(kod("-999")).kod)
        assertEquals(999, assertIs<EetResult.Odmitnuto>(kod("999")).kod)
        assertEquals(8, assertIs<EetResult.DocasnaChyba>(kod(" 8 ")).kod)
        for (k in listOf(2, 3, 6, 7, 9, 10, 100)) assertEquals(k, assertIs<EetResult.Odmitnuto>(kod("$k")).kod)
    }

    @Test
    fun chybaPoleVysledku() {
        val r = parse(odpoved(hlavicka() + chyba("6", "Text\u202Echyby\u0085", " test=\"1\"")), 500, "a\nb")
        val o = assertIs<EetResult.Odmitnuto>(r)
        assertEquals(6, o.kod)
        assertEquals("Text chyby", o.text)
        assertEquals(UUID, o.uuidZpravy)
        assertTrue(o.test)
        assertEquals(500, o.httpStatus)
        assertEquals("a?b", o.transactionId)

        val d = assertIs<EetResult.DocasnaChyba>(parse(odpoved(chyba("-1", "x".repeat(500)))))
        assertEquals(300, d.text.length)
        assertNull(d.uuidZpravy)
        assertFalse(d.test)

        val ok = assertIs<EetResult.OverenoOk>(parse(odpoved(hlavicka() + chyba("0"))))
        assertFalse(ok.test)
        assertEquals(emptyList(), ok.varovani)
        assertFalse(ok.varovaniZkracena)
        assertEquals(TX, ok.transactionId)

        // neplatný test na Chybě → STRUKTURA, ne Odmitnuto
        neplatna(parse(odpoved(hlavicka() + chyba("3", extra = " test=\"ano\""))), DuvodNeplatnosti.STRUKTURA)
    }

    @Test
    fun varovaniUOverenoOkZkracena() {
        val v = (1..12).joinToString("") { "<eet:Varovani kod_varov=\"$it\">v$it</eet:Varovani>" }
        val ok = assertIs<EetResult.OverenoOk>(parse(odpoved(hlavicka() + chyba("0") + v)))
        assertEquals((1..10).toList(), ok.varovani.map { it.kod })
        assertTrue(ok.varovaniZkracena)
        // varování nebrání přijetí ani při neplatném textu
        val p =
            assertIs<EetResult.Prijato>(
                parse(odpoved(hlavicka() + potvrzeni() + "<eet:Varovani>\u202E</eet:Varovani>")),
            )
        assertEquals(listOf(0), p.varovani.map { it.kod })
        assertEquals("", p.varovani.single().text)
    }

    // ------------------------------------------------------------------ uuid_zpravy

    @Test
    fun uuidOcisteniAZkraceni() {
        fun uuid(u: String) = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka(uuid = u) + potvrzeni()))).uuidZpravy
        assertEquals(64, uuid("a".repeat(200))!!.length)
        assertNull(uuid(""))
        assertEquals("??", uuid("\u202E\u0085")) // nepovolené znaky se nahradí, nezahodí
        // znak mimo XML Char (\u0001) odmítne už MiniXml
        nedoruceno(parse(odpoved(hlavicka(uuid = "$UUID\u0001") + potvrzeni())), DuvodNedoruceni.NENI_XML)
        assertEquals(UUID, uuid(" \r\n$UUID\t")) // ořez jen XML whitespace
        // vložený řídicí znak oddělí – po očištění se UUID s odeslaným neshoduje
        assertNotEquals(UUID, uuid(UUID.substring(0, 10) + "\u0085" + UUID.substring(10)))
        assertNotEquals(UUID, uuid(UUID.substring(0, 10) + "\u202E" + UUID.substring(10)))
        assertEquals(UUID.uppercase(), uuid(UUID.uppercase())) // velikost písmen řeší core
    }

    /**
     * Nález N1 (opraveno): UUID odpovědi, které se od odeslaného liší jen vloženým ne-ASCII, řídicím
     * nebo bidi znakem (i na okraji), se po očištění s odeslaným nesmí shodovat – `core` porovnává
     * `equals` (docs/18, kap. 3.2). [Ocisteni.identifikator] znaky nahrazuje `?`, ořezává jen XML whitespace.
     */
    @Test
    fun uuidSNeAsciiZnakemSeNesmiShodovatSOdeslanym() {
        for (vlozeny in listOf("\u00A0", "é", "\u0301", "\uFF10")) {
            val u = UUID.substring(0, 10) + vlozeny + UUID.substring(10)
            val r = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka(uuid = u) + potvrzeni())))
            assertNotEquals(UUID, r.uuidZpravy, "vložený U+${vlozeny[0].code.toString(16)}")
        }
        // totéž pro řídicí/bidi znak na okraji, který očištění ořízne
        for (u in listOf("\u202E$UUID", "$UUID\u0085", "\u00A0$UUID", "$UUID\u200B")) {
            val r = assertIs<EetResult.Prijato>(parse(odpoved(hlavicka(uuid = u) + potvrzeni())))
            assertNotEquals(
                UUID,
                r.uuidZpravy,
                "okraj U+${u.first {
                    it.code < 0x20 || it.code > 0x7E
                }.code.toString(16)}",
            )
        }
    }

    // ------------------------------------------------------------------ Fault (R28)

    @Test
    fun faultPrimyKodMaPrednostPredDetail() {
        val r = assertIs<EetResult.SoapFault>(
            fault(
                "<faultcode>soapenv:Server</faultcode><faultstring>x</faultstring><detail><faultcode>soapenv:Client</faultcode></detail>",
            ),
        )
        assertEquals(DruhFaultu.SERVER, r.druh)
        assertEquals("soapenv:Server", r.faultcode)
        // Code jen v detail se do sporu 1.1 × 1.2 nepočítá
        assertEquals(
            DruhFaultu.CLIENT,
            assertIs<EetResult.SoapFault>(
                fault("<faultcode>Client</faultcode><detail><Code><Value>Receiver</Value></Code></detail>"),
            ).druh,
        )
    }

    @Test
    fun faultKodZXmlKonstrukci() {
        // CDATA, komentář a znakový odkaz jsou platné XML – výsledek podle dekódovaného textu
        assertEquals(
            DruhFaultu.SERVER,
            assertIs<EetResult.SoapFault>(fault("<faultcode><![CDATA[soapenv:Server.Busy]]></faultcode>")).druh,
        )
        assertEquals(
            DruhFaultu.SERVER,
            assertIs<EetResult.SoapFault>(fault("<faultcode>soap<!-- c -->env:Server</faultcode>")).druh,
        )
        assertEquals(
            DruhFaultu.SERVER,
            assertIs<EetResult.SoapFault>(fault("<faultcode>soapenv:Server&#x2E;Busy</faultcode>")).druh,
        )
        assertEquals(
            DruhFaultu.CLIENT,
            assertIs<EetResult.SoapFault>(fault("<soapenv:faultcode>soapenv:Client</soapenv:faultcode>")).druh,
        )
    }

    @Test
    fun faultDruhOkraje() {
        fun druh(c: String) = assertIs<EetResult.SoapFault>(fault("<faultcode>$c</faultcode>")).druh
        // jen XML whitespace se ořízne; NBSP a jiné mezery → nerozpoznaný
        for (c in listOf(
            "soapenv:Server\u00A0",
            "\u00A0Server",
            "Server\u200B",
            "soapenv: Server",
            "\uFF33erver",
            "Serve",
            "Servers",
            "ServerX.Busy",
        )) {
            assertEquals(DruhFaultu.NEROZPOZNANY, druh(c), c)
        }
        for (c in listOf("Receiver.Busy", "a:Server.", "x:Receiver")) assertEquals(DruhFaultu.SERVER, druh(c), c)
        for (c in listOf("Sender.Auth", "x:Client.")) assertEquals(DruhFaultu.CLIENT, druh(c), c)
        assertEquals(DruhFaultu.NEROZPOZNANY, druh("soapenv:"))
        assertEquals(DruhFaultu.NEROZPOZNANY, druh("soapenv:Server:Client"))
        // druh nezávisí na HTTP statusu
        for (s in listOf(200, 400, 500, 503)) {
            assertEquals(
                DruhFaultu.CLIENT,
                assertIs<EetResult.SoapFault>(fault("<faultcode>Client</faultcode>", s)).druh,
            )
            assertEquals(s, assertIs<EetResult.SoapFault>(fault("<faultcode>Server</faultcode>", s)).httpStatus)
        }
    }

    @Test
    fun fault12Okraje() {
        // Subcode s Client nemění hlavní kód Receiver
        val r = assertIs<EetResult.SoapFault>(
            fault(
                "<Code><Value>env:Receiver</Value><Subcode><Value>x:Client</Value></Subcode></Code><Reason><Text>t</Text></Reason>",
            ),
        )
        assertEquals(DruhFaultu.SERVER, r.druh)
        assertEquals("env:Receiver", r.faultcode)
        assertEquals("t", r.faultstring)
        // Code bez Value → neplatná odpověď (rozhodnutí autora: Fault bez kódu = STRUKTURA)
        neplatna(fault("<Code/>"), DuvodNeplatnosti.STRUKTURA)
        neplatna(fault("<Code><Value> </Value></Code>"), DuvodNeplatnosti.STRUKTURA)
        // prázdný faultcode spolu s Code je pořád spor 1.1 × 1.2
        neplatna(fault("<faultcode/><Code><Value>env:Receiver</Value></Code>"), DuvodNeplatnosti.STRUKTURA)
    }

    /**
     * Nález N2 (opraveno): dva `Code` (nebo dvě `Value`) jsou stejný spor jako `faultcode` + `Code`
     * (docs/18, kap. 3.4) a mohly by vést na nevratné `CLIENT` → `STRUKTURA`, ne „první vyhrává“.
     */
    @Test
    fun fault12ZdvojenyCodeJeStruktura() {
        neplatna(
            fault("<Code><Value>env:Sender</Value></Code><Code><Value>env:Receiver</Value></Code>"),
            DuvodNeplatnosti.STRUKTURA,
        )
        neplatna(fault("<Code><Value>env:Sender</Value><Value>env:Receiver</Value></Code>"), DuvodNeplatnosti.STRUKTURA)
    }

    @Test
    fun faultTextyOcistene() {
        val r = assertIs<EetResult.SoapFault>(
            fault("<faultcode>soapenv:Server\u0085x</faultcode><faultstring>a\u2066b\u2028c\uFEFFd</faultstring>"),
        )
        assertEquals("soapenv:Server x", r.faultcode)
        assertEquals("a b c d", r.faultstring)
        // faultcode se sanitizuje až po určení druhu: řídicí znak uvnitř → nerozpoznaný
        assertEquals(DruhFaultu.NEROZPOZNANY, r.druh)
    }

    // ------------------------------------------------------------------ obálka a tělo

    @Test
    fun obalkaOkraje() {
        // kořen Envelope s libovolným prefixem i bez něj
        assertIs<EetResult.Prijato>(
            parse("<Envelope><Body><Odpoved>${hlavicka()}${potvrzeni()}</Odpoved></Body></Envelope>"),
        )
        // Body zanořené v Header se nepočítá
        assertIs<EetResult.Prijato>(
            parse(
                "<e:Envelope xmlns:e=\"urn:e\"><e:Header><e:Body/></e:Header><e:Body><Odpoved>${hlavicka()}${potvrzeni()}</Odpoved></e:Body></e:Envelope>",
            ),
        )
        // kořen jiný než Envelope
        nedoruceno(parse("<Body><Odpoved>${hlavicka()}${potvrzeni()}</Odpoved></Body>"), DuvodNedoruceni.NENI_XML)
        // Body bez Odpoved/Fault, jen s jiným prvkem
        nedoruceno(parse(soap("<Neco/>")), DuvodNedoruceni.NENI_XML)
        // komentář a PI za kořenem nevadí, text ano
        assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni()) + "<!-- konec --><?pi x?>\n"))
        nedoruceno(parse(odpoved(hlavicka() + potvrzeni()) + "x"), DuvodNedoruceni.NENI_XML)
    }

    @Test
    fun teloAStatus() {
        val r = nedoruceno(parse(" \r\n\t".repeat(1_000), 200), DuvodNedoruceni.HTTP)
        assertEquals(200, r.httpStatus)
        // délka se kontroluje dřív než prázdnost (i samé mezery nad 64 kB)
        nedoruceno(parse(" ".repeat(70_000), 200), DuvodNedoruceni.TELO_PRILIS_VELKE)
        val velke = nedoruceno(parse("<x>" + "a".repeat(70_000) + "</x>", 200), DuvodNedoruceni.TELO_PRILIS_VELKE)
        assertEquals(TX, velke.transactionId)
        // 3xx se vyhodnotí dřív než tělo – i prázdné nebo příliš velké
        nedoruceno(parse(null, 304), DuvodNedoruceni.REDIRECT)
        nedoruceno(parse("x".repeat(70_000), 308), DuvodNedoruceni.REDIRECT)
        // hranice 3xx
        assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni()), 299))
        assertIs<EetResult.Prijato>(parse(odpoved(hlavicka() + potvrzeni()), 400))
        // neobvyklé hodnoty statusu se jen předají
        for (s in listOf(0, -1, 999)) assertEquals(s, parse(odpoved(hlavicka() + potvrzeni()), s).httpStatus)
    }

    @Test
    fun transactionIdOkraje() {
        assertNull(parse(odpoved(hlavicka() + potvrzeni()), tx = "").transactionId)
        assertNull(parse(odpoved(hlavicka() + potvrzeni()), tx = " \r\n\t").transactionId)
        assertEquals("?", parse(odpoved(hlavicka() + potvrzeni()), tx = " \r\n\u202E").transactionId)
        assertEquals("a?b", parse(odpoved(hlavicka() + potvrzeni()), tx = "aéb").transactionId)
        val dlouhy = "x".repeat(1_000_000)
        assertEquals(64, parse("neni xml", tx = dlouhy).transactionId!!.length)
    }
}
