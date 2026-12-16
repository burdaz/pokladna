package cz.ok3nko.eet.xml

import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Exc-c14n v profilu kroku 0 (docs/37 kap. 5, 10.1): bajtová shoda s lxml na skutečných odpovědích PG i na okrajích
 * profilu ([C14nVektory]); SHA-256 kanonického Body = DigestValue podepsaný FS; vše mimo profil → null.
 */
class ExcC14nTest {

    private fun verne(xml: String): XmlElement = MiniXml.parse(xml, verny = true)

    private fun c14n(e: XmlElement): String? = ExcC14n.kanonizuj(e)?.decodeToString()

    private fun hex(b: ByteArray): String = b.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    /** Prvky podstromu v pořadí dokumentu (pre-order), kořen první. */
    private fun prvky(koren: XmlElement): List<XmlElement> {
        val out = ArrayList<XmlElement>()
        val zasobnik = ArrayList<XmlElement>()
        zasobnik.add(koren)
        while (zasobnik.isNotEmpty()) {
            val e = zasobnik.removeAt(zasobnik.lastIndex)
            out += e
            for (k in e.children.indices.reversed()) zasobnik.add(e.children[k])
        }
        return out
    }

    private fun jediny(koren: XmlElement, localName: String, ns: String): XmlElement =
        prvky(koren).filter { it.localName == localName && it.namespaceUri == ns }.single()

    // ------------------------------------------------------------------ skutečné odpovědi PG

    @Test
    fun odpovediPgBajtoveJakoLxmlADigestJakoFs() {
        var podepsanych = 0
        for (v in C14nVektory.ODPOVEDI) {
            val surove = Base64.decode(v.b64)
            assertEquals(v.sha256, hex(Sha256.digest(surove)), "${v.nazev}: vektor není bajtově beze změny")
            val koren = verne(surove.decodeToString())
            val body = jediny(koren, "Body", EetXml.NS_SOAP)
            val cBody = assertNotNull(ExcC14n.kanonizuj(body), "${v.nazev}: Body mimo profil")
            if (v.body == null) continue
            podepsanych++
            assertEquals(v.body, cBody.decodeToString(), "${v.nazev}: Body ≠ lxml")
            val si = jediny(koren, "SignedInfo", EetXml.NS_DS)
            assertEquals(v.signedInfo, c14n(si), "${v.nazev}: SignedInfo ≠ lxml")
            val digest = jediny(si, "DigestValue", EetXml.NS_DS).text
            assertEquals(digest, Base64.encode(Sha256.digest(cBody)), "${v.nazev}: SHA-256(c14n Body) ≠ DigestValue")
        }
        assertEquals(3, podepsanych, "podepsané vektory a, b, c")
    }

    @Test
    fun odpovedPgSKomentaremMimoBodyBodyBezeZmeny() {
        val v = C14nVektory.ODPOVEDI.first { it.nazev == "a_prijato" }
        val text = Base64.decode(v.b64).decodeToString()
        val upraveny = text.replace("<soapenv:Header>", "<soapenv:Header><!-- k -->")
            .replace("<soapenv:Body ", "<?pi x?><soapenv:Body ")
        val koren = verne(upraveny)
        assertEquals(v.body, c14n(jediny(koren, "Body", EetXml.NS_SOAP)))
        assertNull(c14n(jediny(koren, "Header", EetXml.NS_SOAP)), "komentář v Header")
        assertNull(c14n(koren), "PI v Envelope")
    }

    @Test
    fun odpovedPgSKomentaremVBodyMimoProfil() {
        val v = C14nVektory.ODPOVEDI.first { it.nazev == "a_prijato" }
        val text = Base64.decode(v.b64).decodeToString()
        for (vlozka in listOf("<!---->", "<?x?>", "<![CDATA[]]>")) {
            val koren = verne(text.replace("<eet:Odpoved>", "<eet:Odpoved>$vlozka"))
            assertNull(c14n(jediny(koren, "Body", EetXml.NS_SOAP)), vlozka)
        }
    }

    // ------------------------------------------------------------------ okraje profilu (lxml)

    @Test
    fun okrajeProfiluJakoLxml() {
        assertTrue(C14nVektory.OKRAJE.size >= 45)
        for (o in C14nVektory.OKRAJE) {
            val apex = prvky(verne(o.xml))[o.apex]
            assertContentEquals(o.c14n.encodeToByteArray(), ExcC14n.kanonizuj(apex), o.nazev)
        }
    }

    @Test
    fun nahodneDokumentyJakoLxml() {
        // diferenciální srovnání s lxml na náhodných dokumentech v profilu (generátor, pevné semínko); apex i
        // ostatní prvky téhož dokumentu musí dát bajty (lxml je kanonizoval bez chyby)
        assertTrue(C14nVektory.NAHODNE.size >= 20)
        for (o in C14nVektory.NAHODNE) {
            val strom = prvky(verne(o.xml))
            assertContentEquals(o.c14n.encodeToByteArray(), ExcC14n.kanonizuj(strom[o.apex]), "${o.nazev}: ${o.xml}")
            for (e in strom) assertNotNull(ExcC14n.kanonizuj(e), o.nazev)
        }
    }

    // ------------------------------------------------------------------ mimo profil → null

    @Test
    fun mimoProfilOdmitne() {
        val odmitnout = listOf(
            "<a><!-- k --></a>",
            "<a><b><!-- k --></b></a>",
            "<a><?pi data?></a>",
            "<a><b><?pi?></b>t</a>",
            "<a><![CDATA[x]]></a>",
            "<a><b>x<![CDATA[]]></b></a>",
            "<a xml:lang=\"cs\"/>",
            "<a><b xml:space=\"preserve\"/></a>",
        )
        for (x in odmitnout) assertNull(c14n(verne(x)), x)
    }

    @Test
    fun mimoProfilJenVPodstromu() {
        // komentář, PI, CDATA a xml:* u předka apexu nevadí (exc-c14n je nedědí)
        val koren = verne("<r xml:lang=\"cs\"><!-- k --><?pi?><a><b/></a><![CDATA[x]]></r>")
        assertNull(c14n(koren))
        assertEquals("<a><b></b></a>", c14n(koren.children.single()))
    }

    @Test
    fun uriNsMimoProfilIUNepouzitychDeklaraci() {
        val odmitnout = listOf(
            "<a xmlns:x=\"rel\"/>" to 0, // nepoužitá relativní na apexu
            "<a><b xmlns:x=\"../x\"/></a>" to 0, // nepoužitá relativní u potomka
            "<r xmlns:x=\"x\"><a/></r>" to 1, // nepoužitá relativní na předkovi
            "<a xmlns=\"urn:ž\"/>" to 0, // znak mimo ASCII
            "<a xmlns:x=\"urn:a b\"/>" to 0, // mezera
            "<a xmlns:x=\"1urn:a\"/>" to 0, // schéma nezačíná písmenem
            "<a xmlns:x=\"ur_n:a\"/>" to 0, // nepovolený znak ve schématu
            "<a xmlns:x=\":a\"/>" to 0, // prázdné schéma
        )
        for ((xml, apex) in odmitnout) assertNull(c14n(prvky(verne(xml))[apex]), xml)
        val prijmout = listOf(
            "<a xmlns=\"\"/>" to "<a></a>",
            "<a xmlns:x=\"urn:a\"/>" to "<a></a>",
            "<a xmlns:x=\"a+b.c-d:x\"/>" to "<a></a>",
            "<p:a xmlns:p=\"http://x.cz/n#\"/>" to "<p:a xmlns:p=\"http://x.cz/n#\"></p:a>",
        )
        for ((xml, ocekavano) in prijmout) assertEquals(ocekavano, c14n(verne(xml)), xml)
    }

    @Test
    fun vychoziRezimNeniVeProfilu() {
        assertNull(ExcC14n.kanonizuj(MiniXml.parse("<a/>")))
        assertNull(ExcC14n.kanonizuj(MiniXml.parse("<a><b/></a>").children.single()))
    }

    // ------------------------------------------------------------------ vlastnosti

    @Test
    fun opakovaneVolaniStejneANemeniStrom() {
        val koren = verne("<r xmlns=\"urn:a\" xmlns:p=\"urn:p\"><p:a p:x=\"1\">t<b xmlns=\"\"/></p:a></r>")
        val a = koren.children.single()
        val prvni = c14n(a)
        assertEquals(prvni, c14n(a))
        assertEquals("<p:a xmlns:p=\"urn:p\" p:x=\"1\">t<b></b></p:a>", prvni)
        assertEquals(2, koren.nsDeklarace.size)
    }

    @Test
    fun hloubkaNaLimitu() {
        val n = MiniXml.MAX_HLOUBKA
        val xml = "<a xmlns=\"urn:x\">" + "<a>".repeat(n - 1) + "t" + "</a>".repeat(n)
        val ocekavano = "<a xmlns=\"urn:x\">" + "<a>".repeat(n - 1) + "t" + "</a>".repeat(n)
        assertEquals(ocekavano, c14n(verne(xml)))
    }

    @Test
    fun fuzzNehazi() {
        // mutace skutečné odpovědi i okrajů: c14n vrátí bajty nebo null, nikdy výjimku
        val korpus = C14nVektory.ODPOVEDI.map { Base64.decode(it.b64).decodeToString() } +
            C14nVektory.OKRAJE.map { it.xml }
        val rnd = Random(5)
        val znaky = "<>&\"'=:/ x\r\n"
        repeat(5_000) { k ->
            val sb = StringBuilder(korpus[k % korpus.size])
            repeat(rnd.nextInt(1, 4)) {
                val p = rnd.nextInt(sb.length)
                if (rnd.nextBoolean()) sb.deleteAt(p) else sb.insert(p, znaky[rnd.nextInt(znaky.length)])
            }
            val koren = try {
                verne(sb.toString())
            } catch (_: XmlParseException) {
                null
            }
            if (koren != null) prvky(koren).forEach { ExcC14n.kanonizuj(it) }
        }
    }

    @Test
    fun prazdnyPrvekJakoParAVychoziBezDeklarace() {
        assertEquals("<a></a>", c14n(verne("<a/>")))
        assertEquals("<a></a>", c14n(verne("<a xmlns=\"\"/>")))
    }
}
