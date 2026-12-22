package cz.ok3nko.pokladna.core.log

import cz.ok3nko.eet.vzory.FsVzor
import cz.ok3nko.eet.vzory.FsVzory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RedakceTest {
    private val hex64 = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08"

    // ---------------------------------------------------------------- ponechat

    @Test
    fun beznaZpravaFrontyZustane() {
        val z = "pokus OK trzba=42 porad_cis=2610000123 http=200 gtid=7f3c9a1e0b2d4c5f 312 ms"
        assertEquals(z, Redakce.redaguj(z))
    }

    @Test
    fun identifikatoryEetZustanou() {
        val zpravy = listOf(
            "bkp=01234567-89ABCDEF-01234567-89ABCDEF-01234567",
            "fik=b3a09b52-7c87-4014-a496-4c7a53cf9125-ff",
            "uuid_zpravy=03965780-6457-4842-bd80-5f919a8e11cd",
            "X-Global-Transaction-Id: 1e4ab38f6a6b55c1a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718",
            "otisk SHA-256: $hex64",
            "otisk=${hex64.uppercase()}",
            "trzba.id=1234 porad_cis=2610000123 castka=18858000 dat_trzby=1797066930",
            "datum 12/2026, čas 09:15:30",
        )
        zpravy.forEach { assertEquals(it, Redakce.redaguj(it), it) }
    }

    @Test
    fun cestyAUrlZustanou() {
        val zpravy = listOf(
            "endpoint https://pg.eet.cz/eet/services/EETServiceSOAP/v4",
            "/data/user/0/cz.ok3nko.pokladna.debug/no_backup/logs/pokladna.log",
            "/Users/x/Library/Developer/CoreSimulator/Devices/ABCDEF12-3456-7890-ABCD-EF1234567890/data/" +
                "Containers/Data/Application/0F1E2D3C-4B5A-6978-8796-A5B4C3D2E1F0/Library/Application Support/logs",
        )
        zpravy.forEach { assertEquals(it, Redakce.redaguj(it), it) }
    }

    // ---------------------------------------------------------------- redigovat

    @Test
    fun email() {
        assertEquals("pro <email> odesláno", Redakce.redaguj("pro jan.novak+eet@example.cz odesláno"))
    }

    @Test
    fun bluetoothMac() {
        assertEquals("tiskárna <mac> ok", Redakce.redaguj("tiskárna 00:11:22:AA:BB:CC ok"))
        assertEquals("adresa:<mac>", Redakce.redaguj("adresa:aa:bb:cc:dd:ee:ff"))
        assertEquals("device:<mac>.", Redakce.redaguj("device:AA:bb:CC:00:11:22."))
        assertEquals("<mac>, <mac>", Redakce.redaguj("00:11:22:33:44:55, 66:77:88:99:AA:BB"))
        // druhá redakce při exportu nic nemění
        val jednou = Redakce.redaguj("MAC 00:11:22:33:44:55")
        assertEquals(jednou, Redakce.redaguj(jednou))
        assertEquals(jednou, Redakce.radekExportu(jednou))
        // čas ani UUID se nezmění
        val zustane = "2026-12-22T09:15:30.123Z uuid=03965780-6457-4842-bd80-5f919a8e11cd 09:15:30"
        assertEquals(zustane, Redakce.redaguj(zustane))
    }

    @Test
    fun iban() {
        assertEquals("účet <iban> ok", Redakce.redaguj("účet CZ65 0800 0000 1920 0014 5399 ok"))
        assertEquals("účet <iban>", Redakce.redaguj("účet CZ6508000000192000145399"))
    }

    @Test
    fun eicADicCele() {
        assertEquals("eic_popl <eic> ok", Redakce.redaguj("eic_popl CZ00000019 ok"))
        assertEquals("dic <eic>", Redakce.redaguj("dic CZ8551015704"))
        assertFalse(Redakce.redaguj("CZ683555118").contains("5118"))
    }

    @Test
    fun rodneCisloJenSLomitkem() {
        assertEquals("rč <rc>", Redakce.redaguj("rč 800101/1234"))
        // bez lomítka by kolidovalo s porad_cis (10 číslic)
        assertEquals("8001011234", Redakce.redaguj("8001011234"))
    }

    @Test
    fun hesla() {
        assertEquals("heslo=<skryto> dál", Redakce.redaguj("heslo=tajne123 dál"))
        assertEquals("password=<skryto>, x", Redakce.redaguj("password: \"a b c\", x"))
        assertEquals("{\"token=<skryto>}", Redakce.redaguj("{\"token\": \"abc\"}"))
        assertEquals("PIN=<skryto>", Redakce.redaguj("PIN = 1234"))
        assertEquals("klic=<skryto>", Redakce.redaguj("klic='x y'"))
        // klíčové slovo i jako součást identifikátoru (raději víc než míň)
        assertEquals("PassThrough=<skryto>", Redakce.redaguj("PassThrough=1"))
        assertEquals("p12Heslo=<skryto> dál", Redakce.redaguj("p12Heslo=tajne dál"))
        assertEquals("hesloP12=<skryto>", Redakce.redaguj("hesloP12: tajne"))
        assertEquals("heslo_p12=<skryto>", Redakce.redaguj("heslo_p12=tajne"))
        assertEquals("storePassword=<skryto>", Redakce.redaguj("storePassword=tajne"))
        assertEquals("klíč=<skryto>", Redakce.redaguj("klíč=tajne"))
        assertEquals("pwd=<skryto>", Redakce.redaguj("pwd=tajne"))
        assertEquals("apiKey=<skryto> x", Redakce.redaguj("apiKey = 'a b' x"))
        assertEquals("Cert(p12Heslo=<skryto>)", Redakce.redaguj("Cert(p12Heslo=tajne)"))
        assertEquals("Cert(alias=a, p12Heslo=<skryto>, b=1)", Redakce.redaguj("Cert(alias=a, p12Heslo=tajne, b=1)"))
        assertEquals("{heslo=<skryto>}", Redakce.redaguj("{heslo=tajne}"))
        // bez = / : jde o běžný text
        assertEquals("PinEntryScreen.kt:12", Redakce.redaguj("PinEntryScreen.kt:12"))
        assertEquals("zadejte heslo a PIN", Redakce.redaguj("zadejte heslo a PIN"))
    }

    @Test
    fun heslaJenNaHraniciCastiIdentifikatoru() {
        listOf(
            "p12Heslo", "storePassword", "heslo_p12", "hesloP12", "PIN", "apiKey", "API_KEY_TOKEN",
            "db.password", "x.KLÍČ",
        )
            .forEach { assertEquals("$it=<skryto>", Redakce.redaguj("$it=tajne"), it) }
        listOf("Sleeping", "Mapping", "Bypass", "passed", "isPinned", "spinner", "typing", "PinEntryScreen.kt")
            .forEach { assertEquals("$it=1", Redakce.redaguj("$it=1"), it) }
        assertEquals("at Foo.bar(PinEntryScreen.kt:12)", Redakce.redaguj("at Foo.bar(PinEntryScreen.kt:12)"))
    }

    @Test
    fun hodnotyHesel() {
        // , ) } ] uvnitř hodnoty, toString() data class
        assertEquals("password=<skryto>", Redakce.redaguj("password=ab,cd"))
        assertEquals("heslo=<skryto>", Redakce.redaguj("heslo=ab)cd"))
        assertEquals("pass=<skryto>", Redakce.redaguj("pass=Pa\$\$)w0rd"))
        assertEquals("Cert(alias=a, heslo=<skryto>)", Redakce.redaguj("Cert(alias=a, heslo=x,y)"))
        assertEquals("[Cert(heslo=<skryto>)]", Redakce.redaguj("[Cert(heslo=tajne)]"))
        // escapovaná uvozovka, víceřádková a neuzavřená hodnota
        assertEquals("{\"password=<skryto>}", Redakce.redaguj("{\"password\":\"a\\\"b c\"}"))
        assertEquals("heslo=<skryto> konec", Redakce.redaguj("heslo=\"řádek1\nřádek2\" konec"))
        assertEquals("x heslo=<skryto>", Redakce.redaguj("x heslo='bez konce\na dál"))
        // oddělovače := == plnošířkové, mezery vč. NBSP
        assertEquals("heslo=<skryto> x", Redakce.redaguj("heslo := tajne x"))
        assertEquals("pin=<skryto>", Redakce.redaguj("pin==1234"))
        assertEquals("heslo=<skryto>", Redakce.redaguj("heslo＝tajne"))
        assertEquals("heslo=<skryto>", Redakce.redaguj("heslo：tajne"))
        assertEquals("heslo=<skryto>", Redakce.redaguj("heslo\u00A0=\u00A0tajne"))
        // diakritika a velikost
        assertEquals("KLÍČ=<skryto>", Redakce.redaguj("KLÍČ=tajne"))
        // hodnota na dalším řádku se nebere
        assertEquals("heslo:\nobyčejný text", Redakce.redaguj("heslo:\nobyčejný text"))
        // známá mez: hodnota s mezerou bez uvozovek
        assertEquals("p12Heslo=<skryto> kůň", Redakce.redaguj("p12Heslo=žluťoučký kůň"))
    }

    @Test
    fun autorizaceACookie() {
        assertEquals("Authorization=<skryto>", Redakce.redaguj("Authorization: Bearer abc.def"))
        assertEquals("Authorization=<skryto> dál", Redakce.redaguj("Authorization: Basic dXNlcjpwYXNz dál"))
        assertEquals("Cookie=<skryto> x", Redakce.redaguj("Cookie: SESSION=abc x"))
        assertEquals("bearer=<skryto>", Redakce.redaguj("bearer=xyz"))
    }

    @Test
    fun ciloUctu() {
        assertEquals("účet <ucet>", Redakce.redaguj("účet 123456789/0800"))
        assertEquals("účet <ucet>.", Redakce.redaguj("účet 19-2000145399/0800."))
        assertEquals("ucet=<ucet>", Redakce.redaguj("ucet=2000145399/2010"))
        listOf("datum 12/2026", "1/2027", "/data/2026/1234", "porad_cis=2610000123", "poměr 3/4", "a/b/1234/5678/c")
            .forEach { assertEquals(it, Redakce.redaguj(it), it) }
    }

    @Test
    fun ibanAEicBezOhleduNaVelikostAPoPodtrzitku() {
        assertEquals("iban_<iban>", Redakce.redaguj("iban_CZ6508000000192000145399"))
        assertEquals("<iban>", Redakce.redaguj("cz6508000000192000145399"))
        assertEquals("dic_popl_<eic>", Redakce.redaguj("dic_popl_CZ00000019"))
        assertEquals("eic=<eic>", Redakce.redaguj("eic=cz12345678"))
        // malými písmeny psaný hex (gtid) není IBAN
        assertEquals("gtid=ab12cdef0123456789abcdef", Redakce.redaguj("gtid=ab12cdef0123456789abcdef"))
    }

    @Test
    fun dlouhyHexSeNahradi() {
        assertEquals("x ${"ab".repeat(64)}", Redakce.redaguj("x ${"ab".repeat(64)}"))
        assertEquals("x <hex 130>", Redakce.redaguj("x ${"ab".repeat(65)}"))
        assertEquals("<hex 130>", Redakce.redaguj(Redakce.redaguj("ab".repeat(65))))
    }

    @Test
    fun nahodneBase64NeprojdeJakoCesta() {
        val abeceda = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val nahoda = Random(20261212)
        repeat(3000) { i ->
            val delka = 64 + nahoda.nextInt(400)
            var s = CharArray(delka) { abeceda[nahoda.nextInt(64)] }.concatToString()
            when (i % 3) {
                // jako absolutní cesta
                1 -> s = "/" + s

                2 -> s = "/" + s.chunked(8).joinToString("/") // hodně úseků
            }
            val r = Redakce.redaguj("x $s")
            assertFalse(Regex("[A-Za-z0-9+/_-]{64,}").containsMatchIn(r), "prošlo: $s → $r")
        }
    }

    @Test
    fun ramceStacktraceNejsouXml() {
        val ramce = listOf(
            "\tat cz.ok3nko.pokladna.Foo.<init>(Foo.kt:12)",
            "\tat cz.ok3nko.pokladna.Foo.<clinit>(Foo.kt:3)",
            "\tat cz.ok3nko.pokladna.Foo\$bar\$1.<anonymous>(Foo.kt:20)",
            "    at 1   test.kexe   0x10293   kfun:kotlin.Throwable#<init>(kotlin.String?){} + 92",
            "    at 2   test.kexe   0x10294   kfun:cz.ok3nko.Foo.<lambda>#internal + 12",
            "    at <anonymous> (index.js:1)",
            "očekáván List<String>, ne Map<String, List<Int>>",
            "kotlin.collections.ArrayList<cz.ok3nko.Trzba>",
        )
        ramce.forEach { assertEquals(it, Redakce.redaguj(it), it) }
        // skutečný stacktrace výjimky z konstruktoru (JVM i K/N)
        val st = try {
            Hazi()
            error("nevyhodilo")
        } catch (e: IllegalStateException) {
            Redakce.stacktrace(e.stackTraceToString())
        }
        assertFalse(Redakce.XML in st, st)
        // XML zůstává XML i za identifikátorem, má-li prefix
        assertEquals("odpoved<xml odstraněno>", Redakce.redaguj("odpoved<soap:Envelope>"))
    }

    private class Hazi {
        init {
            throw IllegalStateException("v konstruktoru")
        }
    }

    @Test
    fun pemSKoncemIBezNej() {
        // označení složené za běhu: pre-commit hook (oprávněně) odmítá doslovný začátek PEM klíče
        val typ = "PRIVATE" + " KEY"
        val pem = "klíč:\n-----BEGIN $typ-----\nMIIEvQIBADANBgkqhkiG9w0BAQEFAASC\nabc\n-----END $typ-----\nkonec"
        assertEquals("klíč:\n<pem>\nkonec", Redakce.redaguj(pem))
        assertEquals("x <pem>", Redakce.redaguj("x -----BEGIN CERTIFICATE-----\nMIIECjCC\nAvKgAw"))
    }

    @Test
    fun base64IUrlSafe() {
        val podpis = FsVzory.CZ00000019.signatureValue
        assertEquals("podpis <base64 ${podpis.length}>", Redakce.redaguj("podpis $podpis"))
        val urlSafe = podpis.replace('+', '-').replace('/', '_').trimEnd('=')
        assertEquals("t <base64 ${urlSafe.length}>", Redakce.redaguj("t $urlSafe"))
        val cert = FsVzory.CZ00000019.certificateBase64
        assertEquals("<base64 ${cert.length}>", Redakce.redaguj(cert))
    }

    @Test
    fun xmlDoKonceRadku() {
        assertEquals(
            "odpověď: <xml odstraněno>\ndalší řádek CZ",
            Redakce.redaguj("odpověď: <soap:Envelope a=\"CZ00000019\"><x/>\ndalší řádek CZ"),
        )
        assertEquals("<xml odstraněno>", Redakce.redaguj("<?xml version=\"1.0\"?><env:Envelope/>"))
        assertEquals("a <xml odstraněno>", Redakce.redaguj("a <Data dic=\"x\">"))
        // porovnání s číslem není XML
        assertEquals("a <3 b", Redakce.redaguj("a <3 b"))
    }

    @Test
    fun opakovanaRedakceNicNerozbije() {
        val vstup = "e jan@example.cz eic CZ00000019 heslo=x rc 800101/1234 pem -----BEGIN A-----\nx\n-----END A-----" +
            " b64 ${FsVzory.CZ00000019.signatureValue} iban CZ6508000000192000145399"
        val jednou = Redakce.redaguj(vstup)
        assertEquals(jednou, Redakce.redaguj(jednou))
        listOf("<email>", "<eic>", "heslo=<skryto>", "<rc>", "<pem>", "<base64 ", "<iban>").forEach {
            assertTrue(it in jednou, "chybí $it v: $jednou")
        }
        // a nakonec XML (zbytek řádku) – náhrady před ním zůstanou
        val sXml = Redakce.redaguj("$jednou <v4:Data/>")
        assertTrue(sXml.endsWith("<xml odstraněno>"))
        assertEquals(sXml, Redakce.redaguj(sXml))
    }

    // ---------------------------------------------------------------- reálné obálky EET

    @Test
    fun pozadavekEetBezDicABase64() {
        for (v in FsVzory.ALL) {
            val obalka = obalka(v)
            listOf(obalka, "Text: \"$obalka\"", hezkyFormat(obalka)).forEach { zprava ->
                val r = Redakce.redaguj(zprava)
                overBezCitlivych(r, v)
            }
        }
    }

    @Test
    fun odpovedAFaultSRuznymiPrefixy() {
        val v = FsVzory.CZ00000019
        val odpovedi = listOf(
            "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body>" +
                "<v4:Odpoved><v4:Hlavicka bkp=\"x\" dic_popl=\"${v.eic}\"/></v4:Odpoved>" +
                "</soapenv:Body></soapenv:Envelope>",
            "<env:Envelope xmlns:env=\"http://www.w3.org/2003/05/soap-envelope\"><env:Body><env:Fault>" +
                "<env:Reason><env:Text>eic ${v.eic} cert ${v.certificateBase64}</env:Text></env:Reason>" +
                "</env:Fault></env:Body></env:Envelope>",
            "<SOAP-ENV:Envelope><SOAP-ENV:Body><SOAP-ENV:Fault><faultcode>SOAP-ENV:Client</faultcode>" +
                "<faultstring>${v.eic}</faultstring></SOAP-ENV:Fault></SOAP-ENV:Body></SOAP-ENV:Envelope>",
        )
        odpovedi.forEach { o ->
            listOf(o, "chyba: $o", hezkyFormat(o)).forEach { overBezCitlivych(Redakce.redaguj(it), v) }
        }
    }

    private fun overBezCitlivych(r: String, v: FsVzor) {
        assertFalse(v.eic in r, "zůstalo EIČ: $r")
        v.data["dic_poverujiciho"]?.let { assertFalse(it in r, "zůstalo DIČ pověřujícího") }
        assertFalse(v.signatureValue.take(20) in r, "zůstal podpis")
        assertFalse(v.certificateBase64.take(20) in r, "zůstal certifikát")
        val bezHexu = r.replace(Regex("[0-9a-fA-F-]{64,}"), "")
        assertFalse(Regex("[A-Za-z0-9+/_-]{64,}").containsMatchIn(bezHexu), "zůstalo base64: $r")
    }

    private fun obalka(v: FsVzor): String = v.obalka()

    /** XML rozdělené na řádky s odsazením (atributy na samostatných řádcích, jak ho vypíše formátovač). */
    private fun hezkyFormat(xml: String): String = xml.replace("><", ">\n  <").replace("\" ", "\"\n    ")
}
