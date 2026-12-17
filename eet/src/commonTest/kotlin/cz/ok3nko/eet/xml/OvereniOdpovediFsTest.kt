package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.certifikat.KotvyFs
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Ověření podpisu odpovědi FS nad skutečnými odpověďmi PG (docs/37 kap. 10.2): pozitivní případy, prostředí
 * a odvozené negativní případy (změna podepsaných bajtů, struktura mimo profil kroku 0). Kryptograficky platné
 * XSW a profilové vektory: [OdpovediFsVektoryTest].
 */
class OvereniOdpovediFsTest {

    private fun text(nazev: String): String =
        Base64.decode(C14nVektory.ODPOVEDI.single { it.nazev == nazev }.b64).decodeToString()

    private val podepsane = listOf("a_prijato", "b_varovani", "c_opakovani")

    private val a by lazy { text("a_prijato") }
    private val bodyId by lazy { Regex("<soapenv:Body wsu:Id=\"([^\"]+)\"").find(a)!!.groupValues[1] }
    private val tokenId by lazy { Regex("BinarySecurityToken wsu:Id=\"([^\"]+)\"").find(a)!!.groupValues[1] }
    private val signature by lazy {
        Regex("<Signature xmlns=\"[^\"]+\">.*?</Signature>", RegexOption.DOT_MATCHES_ALL).find(a)!!.value
    }
    private val token by lazy { Regex("<wsse:BinarySecurityToken .*?</wsse:BinarySecurityToken>").find(a)!!.value }
    private val tokenB64 by lazy { Regex("<wsse:BinarySecurityToken [^>]*>([^<]+)<").find(a)!!.groupValues[1] }

    /** Ověření v PLAYGROUND s výchozími kotvami vrátí `Neoveren(duvod)`. */
    private fun neoveren(duvod: DuvodNeovereni, popis: String, xml: String) {
        val p = OvereniOdpovediFs.over(xml, EetEnvironment.PLAYGROUND)
        val n = assertIs<PodpisOdpovedi.Neoveren>(p, "$popis: $p")
        assertEquals(duvod, n.duvod, "$popis: $n")
    }

    /** Odpověď a s jedinou náhradou [co] → [cim] (náhrada musí v textu být právě jednou). */
    private fun nahrad(co: String, cim: String, xml: String = a): String {
        val i = xml.indexOf(co)
        assertTrue(i >= 0 && xml.indexOf(co, i + 1) < 0, "„$co“ není v textu právě jednou")
        return xml.substring(0, i) + cim + xml.substring(i + co.length)
    }

    // ------------------------------------------------------------------ pozitivní

    @Test
    fun skutecneOdpovediPgOverenyAShodneSPrijato() {
        for (nazev in podepsane) {
            val xml = text(nazev)
            val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, xml, "tx", EetEnvironment.PLAYGROUND))
            val p = assertIs<PodpisOdpovedi.Overen>(r.podpis, "$nazev: ${r.podpis}")
            assertEquals(r.pok, p.pok, nazev)
            assertEquals(r.uuidZpravy, p.uuidZpravy, nazev)
            assertEquals(r.datPrij, p.datPrij, nazev)
            assertEquals(r.test, p.test, nazev)
            assertTrue(p.cnZnamy, nazev)
            assertEquals("b810009edeaf22f6004fb5951e4a10a17ee71e41ab207f912c086ef4cafbf93b", p.otiskCertifikatu)
        }
    }

    @Test
    fun odpovedPgVProdukciJeJineProstredi() {
        for (nazev in podepsane) {
            val r = EetResponseParser.parse(200, text(nazev), null, EetEnvironment.PRODUKCE)
            val p = assertIs<PodpisOdpovedi.JineProstredi>(assertIs<EetResult.Prijato>(r).podpis, nazev)
            assertEquals(EetEnvironment.PLAYGROUND, p.prostrediCertifikatu)
            assertEquals(r.pok, p.pok)
            assertEquals(r.uuidZpravy, p.uuidZpravy)
            assertEquals(r.datPrij, p.datPrij)
            assertTrue(p.test)
        }
    }

    @Test
    fun rovnostPodleHodnot() {
        // op 1: Prijato (data class) ze stejné odpovědi jsou si rovná i s Overen / JineProstredi
        for (prostredi in EetEnvironment.entries) {
            val r1 = EetResponseParser.parse(200, a, "tx", prostredi)
            val r2 = EetResponseParser.parse(200, a, "tx", prostredi)
            assertEquals(r1, r2, prostredi.name)
            assertEquals(r1.hashCode(), r2.hashCode(), prostredi.name)
        }
        val pg = OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND)
        val pr = OvereniOdpovediFs.over(a, EetEnvironment.PRODUKCE)
        assertIs<PodpisOdpovedi.Overen>(pg)
        assertIs<PodpisOdpovedi.JineProstredi>(pr)
        assertTrue(pg != pr && pg != OvereniOdpovediFs.over(text("b_varovani"), EetEnvironment.PLAYGROUND))
        assertTrue(pr != OvereniOdpovediFs.over(text("b_varovani"), EetEnvironment.PRODUKCE))
    }

    @Test
    fun parserBezProstrediNeoveruje() {
        val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, a, null, null))
        assertEquals(PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO, null), r.podpis)
    }

    @Test
    fun nepodepsaneChybySeNeoveruji() {
        // d, e1–e3: Chyba (0, 3, 4, 6) – FS nepodepisuje (P13); parser je nevrací jako Prijato, ověření nevzniká
        for (v in C14nVektory.ODPOVEDI.filter { it.body == null }) {
            val xml = Base64.decode(v.b64).decodeToString()
            val r = EetResponseParser.parse(200, xml, null, EetEnvironment.PLAYGROUND)
            assertTrue(r !is EetResult.Prijato, v.nazev)
            neoveren(DuvodNeovereni.CHYBI, v.nazev, xml)
        }
    }

    @Test
    fun bileZnakyVBase64HodnotachNevadi() {
        // XML whitespace v SignatureValue (MIME zalomení) se před dekódováním odstraní
        val sv = a.indexOf("<SignatureValue>") + "<SignatureValue>".length
        val b = a.substring(0, sv + 60) + "\n" + a.substring(sv + 60)
        val p = assertIs<PodpisOdpovedi.Overen>(OvereniOdpovediFs.over(b, EetEnvironment.PLAYGROUND))
        assertTrue(p.cnZnamy)
    }

    // ------------------------------------------------------------------ změna podepsaných bajtů

    @Test
    fun zmenaBodyNeboSignedInfo() {
        val b = text("b_varovani")
        val datPrij = "dat_prij=\"2026-12-16T15:18:09+01:00\""
        neoveren(DuvodNeovereni.DIGEST, "dat_prij", nahrad(datPrij, datPrij.replace(":09+", ":10+")))
        neoveren(DuvodNeovereni.DIGEST, "pok", nahrad("pok=\"c05178b7", "pok=\"d05178b7"))
        val zacatekTextu = b.indexOf('>', b.indexOf("<eet:Varovani")) + 1
        val zmeneneVarovani = b.substring(0, zacatekTextu) + "X" + b.substring(zacatekTextu + 1)
        neoveren(DuvodNeovereni.DIGEST, "text Varovani", zmeneneVarovani)
        // bílý uzel v SignedInfo je podepsaný (P10)
        neoveren(DuvodNeovereni.PODPIS, "bílý uzel SignedInfo", nahrad("<SignedInfo>", "<SignedInfo> "))
        val sv = a.indexOf("<SignatureValue>") + "<SignatureValue>".length
        val jiny = if (a[sv] == 'A') 'B' else 'A'
        neoveren(DuvodNeovereni.PODPIS, "SignatureValue", a.substring(0, sv) + jiny + a.substring(sv + 1))
    }

    // ------------------------------------------------------------------ struktura mimo profil (docs/37 kap. 10.2)

    @Test
    fun podpisChybiNeboJeMimoProfil() {
        val s = DuvodNeovereni.STRUKTURA
        neoveren(DuvodNeovereni.CHYBI, "bez Signature", nahrad(signature, ""))
        neoveren(s, "jiný kořen", "<a/>")
        neoveren(s, "není XML", "není XML")
        neoveren(s, "jiný NS obálky", nahrad(EetXml.NS_SOAP + "\" xmlns:soap=", "urn:jiny\" xmlns:soap="))
        val sig = "<Signature xmlns=\"${EetXml.NS_DS}\">"
        neoveren(s, "Signature v jiném NS", nahrad(sig, "<Signature xmlns=\"urn:jiny\">"))
        neoveren(s, "další prvek v Header", nahrad("<wsse:Security ", "<wsse:Timestamp/><wsse:Security "))
        neoveren(s, "dva tokeny", nahrad(token, token + token))
        neoveren(s, "atribut Security", nahrad("<wsse:Security ", "<wsse:Security Id=\"x\" "))
        neoveren(s, "Id na Signature", nahrad("<Signature xmlns=", "<Signature Id=\"s\" xmlns="))
        neoveren(s, "atribut Envelope", nahrad("<soapenv:Envelope ", "<soapenv:Envelope a=\"1\" "))
    }

    @Test
    fun referenceMimoBody() {
        val r = DuvodNeovereni.REFERENCE
        val uri = "URI=\"#$bodyId\""
        neoveren(r, "reference na token", nahrad(uri, "URI=\"#$tokenId\""))
        neoveren(r, "URI prázdné", nahrad(uri, "URI=\"\""))
        neoveren(r, "neexistující Id", nahrad(uri, "URI=\"#neni\""))
        neoveren(r, "atribut Reference", nahrad(uri, "$uri Id=\"r\""))
        // jiné Id než wsu:Id (i v podepsaném Body) → STRUKTURA dřív než digest
        val idNaBody = nahrad("<soapenv:Body wsu:Id=", "<soapenv:Body Id=\"x\" wsu:Id=")
        neoveren(DuvodNeovereni.STRUKTURA, "Id na Body", idNaBody)
        val digest = Regex("<DigestValue>([^<]+)</DigestValue>").find(a)!!.groupValues[1]
        neoveren(r, "DigestValue 3 B", nahrad(digest, "AAAA"))
        neoveren(r, "DigestValue ne-Base64", nahrad(digest, "%%%%"))
    }

    @Test
    fun keyInfoATokenMimoProfil() {
        val k = DuvodNeovereni.KLIC_INFO
        val uri = "URI=\"#$tokenId\""
        neoveren(k, "STR na Body", nahrad(uri, "URI=\"#$bodyId\""))
        neoveren(k, "STR na neexistující Id", nahrad(uri, "URI=\"#neni\""))
        neoveren(k, "zkrácený Base64", nahrad(tokenB64, tokenB64.dropLast(1)))
        neoveren(k, "znak mimo Base64", nahrad(tokenB64, tokenB64.replaceFirst('M', '*')))
        neoveren(k, "nekanonický Base64 (nenulové výplňové bity)", nahrad(tokenB64, "AAF="))
        neoveren(k, "certifikát > 8 KiB", nahrad(tokenB64, "A".repeat(11_000)))
        neoveren(k, "EncodingType", nahrad("EncodingType=\"", "EncodingType=\"x"))
        // DER tokenu se čte hned v kroku 6 (op 3): vadný DER = CERTIFIKAT dřív, než se ověřuje podpis
        neoveren(DuvodNeovereni.CERTIFIKAT, "token není certifikát", nahrad(tokenB64, "MIIB"))
        val jinyDer = Base64.encode(byteArrayOf(0x30, 0x03, 0x02, 0x01, 0x01))
        neoveren(DuvodNeovereni.CERTIFIKAT, "token je DER, ale ne X.509", nahrad(tokenB64, jinyDer))
    }

    @Test
    fun komentarPiACdataVPodepsanemPodstromu() {
        val c = DuvodNeovereni.C14N
        neoveren(c, "komentář v Body", nahrad("<eet:Odpoved>", "<eet:Odpoved><!--k-->"))
        neoveren(c, "PI v Body", nahrad("<eet:Odpoved>", "<eet:Odpoved><?pi x?>"))
        neoveren(c, "CDATA v Body", nahrad("<eet:Odpoved>", "<eet:Odpoved><![CDATA[]]>"))
        neoveren(DuvodNeovereni.STRUKTURA, "komentář v SignedInfo", nahrad("<Reference ", "<!--k--><Reference "))
        val komentarSv = nahrad("<SignatureValue>", "<SignatureValue><!--k-->")
        neoveren(DuvodNeovereni.PODPIS, "komentář v SignatureValue", komentarSv)
    }

    @Test
    fun zakazanyOtiskAChybejiciKotva() {
        val leaf = "b810009edeaf22f6004fb5951e4a10a17ee71e41ab207f912c086ef4cafbf93b"
        val ica = KotvyFs.PIN_ICA_PUBLIC_RSA_06_2022 to KotvyFs.VYCHOZI.kotvy.single().der
        val zakazano = OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND, KotvyFs(listOf(ica), setOf(leaf)))
        assertEquals(DuvodNeovereni.VYDAVATEL, assertIs<PodpisOdpovedi.Neoveren>(zakazano).duvod)
        val bez = assertIs<PodpisOdpovedi.Neoveren>(
            OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND, KotvyFs(emptyList(), emptySet())),
        )
        assertEquals(DuvodNeovereni.VYDAVATEL, bez.duvod)
        assertEquals("vydavatel I.CA Public CA/RSA 06/2022, AKI 5f4aed55046fa904", bez.detail)
        // kotva s chybným pinem se vynechá
        assertEquals(0, KotvyFs(listOf("00" to ica.second), emptySet()).kotvy.size)
    }

    @Test
    fun mutaceNikdyNehaziANikdyNeoverujiJineHodnoty() {
        // fuzz: žádná výjimka, žádné INTERNI; Overen jen s hodnotami podepsaného Body (see what is signed)
        val puvodni = assertIs<PodpisOdpovedi.Overen>(OvereniOdpovediFs.over(a, EetEnvironment.PLAYGROUND))
        val rnd = Random(20261216)
        val znaky = "<>&\"'=:;/ \n#x-"
        repeat(1_500) {
            val sb = StringBuilder(a)
            repeat(rnd.nextInt(1, 4)) {
                val p = rnd.nextInt(sb.length)
                when (rnd.nextInt(3)) {
                    0 -> sb.deleteAt(p)
                    1 -> sb.insert(p, znaky[rnd.nextInt(znaky.length)])
                    else -> sb[p] = znaky[rnd.nextInt(znaky.length)]
                }
            }
            when (val p = OvereniOdpovediFs.over(sb.toString(), EetEnvironment.PLAYGROUND)) {
                is PodpisOdpovedi.Overen -> {
                    assertEquals(puvodni.pok, p.pok)
                    assertEquals(puvodni.uuidZpravy, p.uuidZpravy)
                    assertEquals(puvodni.datPrij, p.datPrij)
                    assertEquals(puvodni.test, p.test)
                }

                is PodpisOdpovedi.Neoveren -> assertTrue(p.duvod != DuvodNeovereni.INTERNI, "INTERNI: $p")

                is PodpisOdpovedi.JineProstredi -> error("JineProstredi po mutaci: $p")
            }
        }
    }
}
