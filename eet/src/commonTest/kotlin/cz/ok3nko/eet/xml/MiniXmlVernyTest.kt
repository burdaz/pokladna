package cz.ok3nko.eet.xml

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Věrný režim [MiniXml] pro odpověď FS (docs/37 kap. 5.2, profil P1–P14 kroku 0). */
class MiniXmlVernyTest {

    private fun verne(xml: String): XmlElement = MiniXml.parse(xml, verny = true)

    private fun chyba(xml: String): String = assertFailsWith<XmlParseException>(xml.take(80)) {
        verne(xml)
    }.message.orEmpty()

    private fun odpoved(nazev: String): XmlElement =
        verne(Base64.decode(C14nVektory.ODPOVEDI.first { it.nazev == nazev }.b64).decodeToString())

    private fun XmlElement.dite(localName: String): XmlElement = children.single { it.localName == localName }

    private fun deklarace(e: XmlElement): List<Pair<String, String>> = e.nsDeklarace.map { it.prefix to it.uri }

    // ------------------------------------------------------------------ skutečná odpověď PG (P1, P4, P9, P10)

    @Test
    fun odpovedPgNamespaceAStruktura() {
        val env = odpoved("a_prijato")
        assertTrue(env.verny)
        assertEquals("soapenv:Envelope", env.qName)
        assertEquals("soapenv", env.prefix)
        assertEquals(EetXml.NS_SOAP, env.namespaceUri)
        assertNull(env.parent)
        assertEquals(
            listOf(
                "eet" to EetXml.NS_V4,
                "ds" to EetXml.NS_DS,
                "wsu" to EetXml.NS_WSU,
                "wsse" to EetXml.NS_WSSE,
                "soapenc" to "http://schemas.xmlsoap.org/soap/encoding/",
                "soapenv" to EetXml.NS_SOAP,
                "soap" to EetXml.NS_SOAP,
            ),
            deklarace(env),
        )
        assertEquals(EetXml.NS_SOAP, env.nsVRozsahu("soap"), "alias URI soap = soapenv")

        val header = env.dite("Header")
        val body = env.dite("Body")
        assertSame(env, header.parent)
        assertSame(env, body.parent)
        assertEquals(listOf<Uzel>(header, body), env.uzly)
        val bodyId = body.atributyQ.single()
        assertEquals("wsu" to EetXml.NS_WSU, bodyId.prefix to bodyId.namespaceUri)
        assertEquals("Id", bodyId.localName)

        val security = header.dite("Security")
        assertEquals(EetXml.NS_WSSE, security.namespaceUri)
        val mu = security.atributyQ.single()
        assertEquals(
            Triple("soapenv", "mustUnderstand", EetXml.NS_SOAP),
            Triple(mu.prefix, mu.localName, mu.namespaceUri),
        )

        val bst = security.dite("BinarySecurityToken")
        assertEquals(listOf("Id", "EncodingType", "ValueType"), bst.atributyQ.map { it.localName })
        assertEquals(listOf(EetXml.NS_WSU, null, null), bst.atributyQ.map { it.namespaceUri })

        // Signature ve výchozím NS bez prefixu, nepoužité xmlns:ds na Envelope
        val sig = security.dite("Signature")
        assertNull(sig.prefix)
        assertEquals("Signature", sig.qName)
        assertEquals(EetXml.NS_DS, sig.namespaceUri)
        assertEquals(listOf("" to EetXml.NS_DS), deklarace(sig))

        // STR s xmlns="" a prefixem wsse
        val str = sig.dite("KeyInfo").dite("SecurityTokenReference")
        assertEquals(EetXml.NS_DS, sig.dite("KeyInfo").namespaceUri)
        assertEquals(listOf("" to ""), deklarace(str))
        assertEquals(EetXml.NS_WSSE, str.namespaceUri)
        assertNull(str.nsVRozsahu(null), "výchozí NS zrušen")
        assertEquals(EetXml.NS_WSSE, str.dite("Reference").namespaceUri)
    }

    @Test
    fun odpovedPgBileUzlyVSignedInfo() {
        val si = odpoved("b_varovani").first("SignedInfo")!!
        val druhy = si.uzly.map { if (it is Uzel.Text) "T:" + it.text else "E:" + (it as XmlElement).localName }
        assertEquals(
            listOf(
                "T:\n  ",
                "E:CanonicalizationMethod",
                "T:\n  ",
                "E:SignatureMethod",
                "T:\n  ",
                "E:Reference",
                "T:\n",
            ),
            druhy,
        )
        assertEquals(si.uzly.filterIsInstance<Uzel.Text>().joinToString("") { it.text }, si.text)
        assertFalse(prvky(odpoved("b_varovani")).any { it.mimoProfil })
    }

    @Test
    fun odpovediPgVsechnyProjdou() {
        for (v in C14nVektory.ODPOVEDI) {
            val env = verne(Base64.decode(v.b64).decodeToString())
            assertEquals(EetXml.NS_SOAP, env.namespaceUri, v.nazev)
            assertFalse(prvky(env).any { it.mimoProfil }, v.nazev)
            // každý prvek má NS (profil kroku 0 nemá prvek bez NS)
            assertTrue(prvky(env).all { it.namespaceUri != null }, v.nazev)
        }
    }

    // ------------------------------------------------------------------ NS

    @Test
    fun vychoziNsAZruseni() {
        val a = verne("<a xmlns=\"urn:1\" b=\"1\"><c xmlns=\"\"><d/></c><e/></a>")
        assertEquals("urn:1", a.namespaceUri)
        assertNull(a.atributyQ.single().namespaceUri, "atribut bez prefixu nemá NS ani pod výchozím")
        val c = a.dite("c")
        assertNull(c.namespaceUri)
        assertNull(c.dite("d").namespaceUri)
        assertEquals("urn:1", a.dite("e").namespaceUri)
        assertEquals(listOf("" to ""), deklarace(c))
    }

    @Test
    fun predeklaraceANepouzite() {
        val r = verne("<p:r xmlns:p=\"urn:1\" xmlns:x=\"urn:x\"><p:a xmlns:p=\"urn:2\" p:at=\"v\"/><p:b/></p:r>")
        assertEquals("urn:2", r.dite("a").namespaceUri)
        assertEquals("urn:2", r.dite("a").atributyQ.single().namespaceUri)
        assertEquals("urn:1", r.dite("b").namespaceUri)
        assertEquals(listOf("p" to "urn:1", "x" to "urn:x"), deklarace(r))
        assertEquals(MiniXml.NS_XML, r.nsVRozsahu("xml"))
        assertNull(r.nsVRozsahu("neni"))
    }

    @Test
    fun atributPodleNsALokalnihoJmena() {
        val e = verne("<a xmlns:wsu=\"${EetXml.NS_WSU}\" Id=\"bez-ns\" wsu:Id=\"wsu\"/>")
        assertEquals("bez-ns", e.atribut(null, "Id"))
        assertEquals("wsu", e.atribut(EetXml.NS_WSU, "Id"))
        assertNull(e.atribut(EetXml.NS_DS, "Id"))
        assertNull(e.atribut(null, "id"))
        // attr() podle lokálního jména NS nerozliší (první z duplicit) – pro kontroly podpisu se nepoužívá
        assertEquals("bez-ns", e.attr("Id"))
        assertEquals(setOf("Id"), e.duplicitniAtributy)
        // skutečná odpověď: Body nese jen wsu:Id
        val body = odpoved("a_prijato").dite("Body")
        assertTrue(body.atribut(EetXml.NS_WSU, "Id")!!.startsWith("Body-"))
        assertNull(body.atribut(null, "Id"))
    }

    @Test
    fun konecCdataVTextuOdmitne() {
        assertTrue(chyba("<a>x]]>y</a>").startsWith("]]> v textu"))
        assertTrue(chyba("<a><b/>]]></a>").startsWith("]]> v textu"))
        // escapované a v atributu je v pořádku; výchozí režim beze změny
        assertEquals("]]>", verne("<a>]]&gt;</a>").text)
        assertEquals("]]>", verne("<a b=\"]]>\"/>").atribut(null, "b"))
        assertEquals("x]]>y", MiniXml.parse("<a>x]]>y</a>").text)
    }

    @Test
    fun xmlAtributJeVNsXml() {
        val a = verne("<a xml:lang=\"cs\"/>").atributyQ.single()
        assertEquals(Triple("xml", "lang", MiniXml.NS_XML), Triple(a.prefix, a.localName, a.namespaceUri))
    }

    @Test
    fun chybyNs() {
        assertTrue(chyba("<p:a/>").startsWith("nesvázaný prefix"))
        assertTrue(chyba("<a p:b=\"1\"/>").startsWith("nesvázaný prefix"))
        assertTrue(chyba("<a><p:b/></a>").startsWith("nesvázaný prefix"))
        assertTrue(chyba("<a xmlns:p=\"\"/>").startsWith("neplatná deklarace NS"))
        assertTrue(chyba("<a xmlns:xml=\"${MiniXml.NS_XML}\"/>").startsWith("neplatná deklarace NS"))
        assertTrue(chyba("<a xmlns:xmlns=\"urn:x\"/>").startsWith("neplatná deklarace NS"))
        assertTrue(chyba("<a xmlns:p=\"${MiniXml.NS_XMLNS}\"/>").startsWith("neplatná deklarace NS"))
        assertTrue(chyba("<a xmlns=\"${MiniXml.NS_XML}\"/>").startsWith("neplatná deklarace NS"))
        assertTrue(chyba("<xml:a/>").startsWith("vyhrazený prefix prvku"))
        assertTrue(chyba("<xmlns:a/>").startsWith("vyhrazený prefix prvku"))
        // stejné (URI, lokální jméno) pod dvěma prefixy – výchozí režim jen označí duplicitu
        val dup = "<a xmlns:p=\"urn:u\" xmlns:q=\"urn:u\" p:x=\"1\" q:x=\"2\"/>"
        assertTrue(chyba(dup).startsWith("duplicitní atribut (NS)"))
        assertEquals(setOf("x"), MiniXml.parse(dup).duplicitniAtributy)
        // různé URI → v pořádku, jako duplicita lokálního jména jen označené
        val ok = verne("<a xmlns:p=\"urn:1\" xmlns:q=\"urn:2\" p:x=\"1\" q:x=\"2\" x=\"3\"/>")
        assertEquals(listOf("urn:1", "urn:2", null), ok.atributyQ.map { it.namespaceUri })
        assertEquals(setOf("x"), ok.duplicitniAtributy)
        // výchozí režim NS neřeší
        assertEquals("a", MiniXml.parse("<p:a q:b=\"1\"/>").localName)
    }

    @Test
    fun dtdALimityPlatiIVeVernemRezimu() {
        assertTrue(chyba("<!DOCTYPE a><a/>").startsWith("DTD/DOCTYPE"))
        assertTrue(chyba("<a>&ent;</a>").startsWith("neznámá entita"))
        val xmlns = (1..MiniXml.MAX_ATRIBUTU + 1).joinToString(" ") { "xmlns:p$it=\"urn:$it\"" }
        assertTrue(chyba("<a $xmlns/>").startsWith("překročen počet atributů"))
        assertTrue(chyba("<a>".repeat(MiniXml.MAX_HLOUBKA + 1)).startsWith("překročena hloubka"))
    }

    // ------------------------------------------------------------------ normalizace XML 1.0

    @Test
    fun normalizaceKoncuRadkuAAtributu() {
        val a = verne("<a b=\"x\ty\nz\r\nw\rv\" c=\"&#9;&#10;&#13;\" d='\r'>l1\r\nl2\rl3\r\r\n&#13;</a>")
        assertEquals(listOf("x y z w v", "\t\n\r", " "), a.atributyQ.map { it.value })
        assertEquals("x y z w v", a.attr("b"))
        assertEquals("l1\nl2\nl3\n\n\r", a.text)
        assertEquals(listOf("l1\nl2\nl3\n\n\r"), a.uzly.map { (it as Uzel.Text).text })
        // výchozí režim beze změny: CR i doslovné bílé znaky v atributu zůstanou
        val puv = MiniXml.parse("<a b=\"x\ty\r\nz\">l1\r\nl2</a>")
        assertEquals("x\ty\r\nz", puv.attr("b"))
        assertEquals("l1\r\nl2", puv.text)
    }

    // ------------------------------------------------------------------ komentáře, PI, CDATA

    @Test
    fun mimoProfilOznaciJenPrimyObsah() {
        val r = verne(
            "<?xml version=\"1.0\"?><!-- mimo --><r><a><!-- k --></a><b><?pi?></b><c><![CDATA[x]]></c><d/></r>",
        )
        assertFalse(r.mimoProfil)
        assertEquals(listOf(true, true, true, false), r.children.map { it.mimoProfil })
        assertEquals(listOf("x"), r.dite("c").uzly.map { (it as Uzel.Text).text })
        assertEquals("x", r.dite("c").text)
        // výchozí režim nic neoznačí
        assertFalse(MiniXml.parse("<r><!-- k --></r>").mimoProfil)
    }

    @Test
    fun textRozdelenyKomentaremJsouDvaUzly() {
        val a = verne("<a>x<!-- k -->y<b/>z</a>")
        assertEquals(listOf("T:x", "T:y", "E:b", "T:z"), a.uzly.map { if (it is Uzel.Text) "T:" + it.text else "E:b" })
        assertEquals("xyz", a.text)
        assertTrue(a.mimoProfil)
    }

    @Test
    fun vychoziRezimNemaVerneUdaje() {
        val a = MiniXml.parse("<p:a xmlns:p=\"urn:p\" p:x=\"1\">t<b/></p:a>")
        assertFalse(a.verny)
        assertEquals("", a.qName)
        assertNull(a.prefix)
        assertNull(a.namespaceUri)
        assertTrue(a.nsDeklarace.isEmpty())
        assertTrue(a.atributyQ.isEmpty())
        assertTrue(a.uzly.isEmpty())
        assertNull(a.children.single().parent)
    }

    private fun prvky(koren: XmlElement): List<XmlElement> = listOf(koren) + koren.children.flatMap { prvky(it) }
}
