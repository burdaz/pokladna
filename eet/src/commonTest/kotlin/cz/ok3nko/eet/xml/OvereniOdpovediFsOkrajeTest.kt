package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.certifikat.KontrolaCertifikatuFs
import cz.ok3nko.eet.certifikat.KotvyFs
import cz.ok3nko.eet.certifikat.naHex
import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Okraje ověření podpisu odpovědi FS (docs/37 kap. 4.1, 6.1, 6.5, 10.2): [OvereniOdpovediFs.over] ani
 * [EetResponseParser.parse] nikdy nehází (náhodné bajty, prázdné, obří, neplatné UTF-8 a UTF-16, hluboké vnoření,
 * limity), více kotev, zakázaný otisk, záměrné rozdíly proti lxml (XML deklarace, URI jmenného prostoru).
 */
class OvereniOdpovediFsOkrajeTest {

    private val prostredi = listOf(EetEnvironment.PLAYGROUND, EetEnvironment.PRODUKCE)

    /** Pravá odpověď PG a_prijato (podpis FS). */
    private val a: String by lazy { ZAKLAD_MUTACI.decodeToString() }

    private val leafPg = "b810009edeaf22f6004fb5951e4a10a17ee71e41ab207f912c086ef4cafbf93b"
    private val ica: Pair<String, ByteArray> by lazy {
        KotvyFs.PIN_ICA_PUBLIC_RSA_06_2022 to KotvyFs.VYCHOZI.kotvy.single().der
    }
    private val testKotva: Pair<String, ByteArray> by lazy {
        Base64.decode(OdpovediFsVektory.TEST_KOTVY.first()).let { Sha256.digest(it).naHex() to it }
    }

    private fun nahrad(co: String, cim: String, xml: String = a): String {
        val i = xml.indexOf(co)
        assertTrue(i >= 0 && xml.indexOf(co, i + 1) < 0, "„$co“ není v textu právě jednou")
        return xml.substring(0, i) + cim + xml.substring(i + co.length)
    }

    /**
     * [xml] v obou prostředích přímo i přes parser: výsledek bez výjimky, nikdy `INTERNI`; bez [muzeOverit]
     * nikdy Overen ani JineProstredi. Vrací výsledek v PLAYGROUND.
     */
    private fun vysledek(popis: String, xml: String, muzeOverit: Boolean = false): PodpisOdpovedi {
        for (env in prostredi) {
            val p = OvereniOdpovediFs.over(xml, env)
            if (p is PodpisOdpovedi.Neoveren) {
                assertTrue(p.duvod != DuvodNeovereni.INTERNI, "$popis ($env): $p")
                assertTrue((p.detail?.length ?: 0) <= KontrolaCertifikatuFs.MAX_DETAIL, "$popis: ${p.detail}")
            } else {
                assertTrue(muzeOverit, "$popis ($env): $p")
            }
            val r = EetResponseParser.parse(200, xml, "tx", env)
            if (r is EetResult.Prijato) {
                val pp = r.podpis
                assertTrue(pp !is PodpisOdpovedi.Neoveren || pp.duvod != DuvodNeovereni.INTERNI, "$popis: $pp")
            }
        }
        return OvereniOdpovediFs.over(xml, EetEnvironment.PLAYGROUND)
    }

    private fun neoveren(duvod: DuvodNeovereni, popis: String, xml: String) {
        val n = assertIs<PodpisOdpovedi.Neoveren>(vysledek(popis, xml), popis)
        assertEquals(duvod, n.duvod, "$popis: $n")
    }

    // ------------------------------------------------------------------ nikdy nehází

    @Test
    fun nahodneBajtyAZnaky() {
        val rnd = Random(20261216)
        for (delka in listOf(0, 1, 2, 16, 100, 1_000, 5_000, 20_000)) {
            repeat(if (delka > 1_000) 5 else 40) {
                // decodeToString nahradí neplatné UTF-8 znakem U+FFFD (jako transport, který neplatné UTF-8 odmítne)
                vysledek("bajty $delka", rnd.nextBytes(delka).decodeToString())
            }
        }
        val abeceda = "<>/=\"' \n\tabxs:mlnwuIdBodyEnvelope&#;![]-?Signature"
        repeat(1_000) {
            val s = CharArray(rnd.nextInt(0, 400)) { abeceda[rnd.nextInt(abeceda.length)] }.concatToString()
            vysledek("znaky XML", s)
        }
        // náhodné znaky včetně osamocených surogátů a znaků mimo XML Char vložené do pravé odpovědi: ověřené
        // hodnoty (projde-li podpis, např. bílý znak v Header) jsou vždy hodnoty pravé odpovědi
        val puvodni = assertIs<PodpisOdpovedi.Overen>(OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND))
        repeat(500) {
            val p = rnd.nextInt(a.length)
            val c = Char(rnd.nextInt(0, 0x10000))
            val x = a.substring(0, p) + c + a.substring(p)
            val v = vysledek("znak U+${c.code.toString(16)} na $p", x, muzeOverit = true)
            if (v is PodpisOdpovedi.Overen) {
                val ocekavane = listOf(puvodni.pok, puvodni.uuidZpravy, puvodni.datPrij, puvodni.test)
                assertEquals(ocekavane, listOf(v.pok, v.uuidZpravy, v.datPrij, v.test), "U+${c.code} na $p")
            }
        }
    }

    @Test
    fun prazdneABile() {
        for (s in listOf("", " ", "\n\t\r", "\uFEFF", "\uFEFF\uFEFF<a/>")) {
            neoveren(DuvodNeovereni.STRUKTURA, "„${s.map { it.code }}“", s)
        }
    }

    @Test
    fun neplatneUtf8AUtf16() {
        // neplatné UTF-8 dekódované s náhradou (U+FFFD) na různých místech pravé odpovědi
        val bajty = ZAKLAD_MUTACI
        // useknutá sekvence, bajt FF, overlong „/“, UTF-8 kódovaný surogát
        val vadne = listOf(intArrayOf(0xC3), intArrayOf(0xFF), intArrayOf(0xC0, 0xAF), intArrayOf(0xED, 0xA0, 0x80))
            .map { b -> ByteArray(b.size) { b[it].toByte() } }
        val mista = listOf("<eet:Odpoved>", "<wsse:BinarySecurityToken", "<SignatureValue>", "</soapenv:Header>")
        for (v in vadne) {
            for (m in mista) {
                val i = a.indexOf(m) + m.length - 1
                val x = (bajty.copyOfRange(0, i) + v + bajty.copyOfRange(i, bajty.size)).decodeToString()
                assertTrue(x.contains('\uFFFD'))
                assertIs<PodpisOdpovedi.Neoveren>(vysledek("UTF-8 ${v.naHex()} za $m", x))
            }
        }
        // osamocené surogáty (String z platformy může nést neplatné UTF-16)
        for (s in listOf("\uD800", "\uDC00", "\uDBFF\uDBFF", "\uDFFF\uD800")) {
            neoveren(DuvodNeovereni.STRUKTURA, "surogát v Body", nahrad("<eet:Odpoved>", "<eet:Odpoved>$s"))
            neoveren(DuvodNeovereni.STRUKTURA, "surogát v atributu", nahrad("pok=\"c", "pok=\"$s"))
            val bst = "<wsse:BinarySecurityToken "
            neoveren(DuvodNeovereni.STRUKTURA, "surogát v atributu tokenu", nahrad(bst, "$bst a=\"$s\" "))
            neoveren(DuvodNeovereni.STRUKTURA, "surogát za kořenem", a + s)
        }
    }

    @Test
    fun obriVstupyALimity() {
        // limit těla parseru 64 KiB (EetResponseParser.MAX_DELKA_TELA): přesně na limitu se ověří, nad ním Nedoruceno
        val limit = EetResponseParser.MAX_DELKA_TELA
        val naLimitu = a + " ".repeat(limit - a.length)
        assertEquals(limit, naLimitu.length)
        assertIs<PodpisOdpovedi.Overen>(vysledek("tělo = 64 KiB", naLimitu, muzeOverit = true))
        val prijato = EetResponseParser.parse(200, naLimitu, "tx", EetEnvironment.PLAYGROUND)
        assertIs<PodpisOdpovedi.Overen>(assertIs<EetResult.Prijato>(prijato).podpis)
        val nad = naLimitu + " "
        val r = assertIs<EetResult.Nedoruceno>(EetResponseParser.parse(200, nad, "tx", EetEnvironment.PLAYGROUND))
        assertEquals(DuvodNedoruceni.TELO_PRILIS_VELKE, r.duvod)
        // obří vstupy mimo parser: bez výjimky
        neoveren(DuvodNeovereni.STRUKTURA, "1 MiB <a>", "<a>".repeat(350_000))
        neoveren(DuvodNeovereni.STRUKTURA, "1 MiB textu", "x".repeat(1 shl 20))
        val token = Regex("<wsse:BinarySecurityToken [^>]*>([^<]+)<").find(a)!!.groupValues[1]
        val sv = Regex("<SignatureValue>([^<]+)<").find(a)!!.groupValues[1]
        neoveren(DuvodNeovereni.KLIC_INFO, "token 60 KiB", nahrad(token, "A".repeat(60_000)))
        neoveren(DuvodNeovereni.PODPIS, "SignatureValue 60 KiB", nahrad(sv, "A".repeat(60_000)))
        neoveren(DuvodNeovereni.PODPIS, "SignatureValue prázdná", nahrad(sv, ""))
        // limity MiniXml: počet prvků, atributů, délka jména
        val odpoved = "<eet:Odpoved>"
        val header = "<soapenv:Header>"
        neoveren(DuvodNeovereni.STRUKTURA, "2000 prvků", nahrad(odpoved, odpoved + "<x/>".repeat(2_000)))
        val atributy = (1..20).joinToString(" ") { "a$it=\"1\"" }
        neoveren(DuvodNeovereni.STRUKTURA, "20 atributů", nahrad(header, "<soapenv:Header $atributy>"))
        neoveren(DuvodNeovereni.STRUKTURA, "dlouhé jméno", nahrad(header, header + "<${"x".repeat(100)}/>"))
    }

    @Test
    fun hlubokeVnoreni() {
        neoveren(DuvodNeovereni.STRUKTURA, "100 000 × <a>", "<a>".repeat(100_000) + "</a>".repeat(100_000))
        // v podepsaném Body: Envelope, Body, Odpoved, k prvků, Hlavicka; MiniXml.MAX_HLOUBKA = 32
        val odpoved = "<eet:Odpoved>"
        val konec = "</eet:Odpoved>"
        fun vnor(k: Int) = nahrad(konec, "</x>".repeat(k) + konec, nahrad(odpoved, odpoved + "<x>".repeat(k)))
        neoveren(DuvodNeovereni.DIGEST, "hloubka 32 (c14n iterativně)", vnor(MiniXml.MAX_HLOUBKA - 4))
        neoveren(DuvodNeovereni.STRUKTURA, "hloubka 33", vnor(MiniXml.MAX_HLOUBKA - 3))
        // v Header (nepodepsané): struktura
        val header = "<soapenv:Header>"
        val vnorene = "<x>".repeat(20) + "</x>".repeat(20)
        neoveren(DuvodNeovereni.STRUKTURA, "vnoření v Header", nahrad(header, header + vnorene))
    }

    // ------------------------------------------------------------------ záměrné rozdíly proti lxml (gen_xsw_vectors)

    @Test
    fun xmlDeklaraceSeNevyhodnocuje() {
        // text dekóduje transport jako UTF-8, deklarace je pro MiniXml PI (kódování se z ní nečte); obsah je ASCII
        for (d in listOf("encoding=\"ISO-8859-2\"", "encoding=\"UTF-\"", "version=\"9.9\"")) {
            val x = nahrad("encoding=\"UTF-8\"", d)
            assertIs<PodpisOdpovedi.Overen>(vysledek(d, x, muzeOverit = true), d)
        }
    }

    @Test
    fun uriJmennehoProstoruJakoRetezec() {
        // Záměrný rozdíl proti lxml (fuzz ho vynechává): MiniXml ani ExcC14n syntaxi URI NS nekontrolují, jen
        // „absolutní ASCII URI se schématem, bez mezery“ v rozsahu (ExcC14n.platna). lxml odmítne už parsování
        // (WAR_NS_URI) i u nepoužité deklarace mimo podpis, náš kód ji přijme – podepsané bajty se nemění.
        val soapenc = "xmlns:soapenc=\"http://schemas.xmlsoap.org/soap/encoding/\""
        for (uri in listOf("http://schemas.:xmlsoap.=org/soap/encoding/", "http://schemas.xmlsoa>.org/soap/")) {
            val v = vysledek(uri, nahrad(soapenc, "xmlns:soapenc=\"$uri\""), muzeOverit = true)
            assertIs<PodpisOdpovedi.Overen>(v, "$uri: $v")
        }
        // URI s mezerou nebo relativní v rozsahu Body (i nepoužité, na předkovi) → C14N (fail-closed)
        for (uri in listOf("http://schemas.xmlsoap.org/so ap/", "soap/encoding", "http://čeština.cz/")) {
            neoveren(DuvodNeovereni.C14N, "URI „$uri“", nahrad(soapenc, "xmlns:soapenc=\"$uri\""))
        }
        // změna URI použitého prefixu eet mění kanonické Body
        val eet = "xmlns:eet=\"http://fs.gov.cz/eet/schema/v4\""
        val jineEet = nahrad(eet, "xmlns:eet=\"http://fs.gov.cz/eet/schema/v5\"")
        neoveren(DuvodNeovereni.DIGEST, "jiné URI prefixu eet", jineEet)
    }

    // ------------------------------------------------------------------ kotvy (docs/37 kap. 6.1, 6.5, 6.6)

    @Test
    fun viceKotevVLibovolnemPoradi() {
        for (kotvy in listOf(listOf(testKotva, ica), listOf(ica, testKotva), listOf(ica, ica))) {
            val k = KotvyFs(kotvy, emptySet())
            assertEquals(2, k.kotvy.size)
            for (env in prostredi) {
                val p = OvereniOdpovediFs.over(a, env, k)
                if (env == EetEnvironment.PLAYGROUND) {
                    assertEquals(leafPg, assertIs<PodpisOdpovedi.Overen>(p, "$k").otiskCertifikatu)
                } else {
                    assertIs<PodpisOdpovedi.JineProstredi>(p, "$k")
                }
            }
        }
        // bez I.CA (jen testovací kotva) → VYDAVATEL; kotva s chybným pinem se vynechá
        val jenTest = OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND, KotvyFs(listOf(testKotva), emptySet()))
        assertEquals(DuvodNeovereni.VYDAVATEL, assertIs<PodpisOdpovedi.Neoveren>(jenTest).duvod)
        val spatnyPin = KotvyFs(listOf(testKotva.first to ica.second, ica), emptySet())
        assertEquals(1, spatnyPin.kotvy.size)
        assertIs<PodpisOdpovedi.Overen>(OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND, spatnyPin))
    }

    @Test
    fun zakazanyOtiskVzdyNeoveren() {
        // nouzová cesta bez revokace (R7): zakázaný certifikát FS → VYDAVATEL v obou prostředích, nikdy
        // JineProstredi; detail nese zkrácený otisk
        val k = KotvyFs(listOf(ica), setOf(leafPg))
        for (env in prostredi) {
            val n = assertIs<PodpisOdpovedi.Neoveren>(OvereniOdpovediFs.over(a, env, k), "$env")
            assertEquals(DuvodNeovereni.VYDAVATEL, n.duvod)
            assertEquals("zakázaný otisk ${leafPg.take(16)}", n.detail)
        }
        for (nazev in listOf("b_varovani", "c_opakovani")) {
            val x = Base64.decode(C14nVektory.ODPOVEDI.single { it.nazev == nazev }.b64).decodeToString()
            assertIs<PodpisOdpovedi.Neoveren>(OvereniOdpovediFs.over(x, EetEnvironment.PLAYGROUND, k), nazev)
        }
        // zákaz jiného otisku ověření nemění
        val jiny = KotvyFs(listOf(ica), setOf("00".repeat(32), leafPg.replaceFirst('b', 'c')))
        assertIs<PodpisOdpovedi.Overen>(OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND, jiny))
    }
}
