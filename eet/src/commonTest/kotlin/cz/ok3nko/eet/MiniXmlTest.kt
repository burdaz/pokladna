package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MiniXml
import cz.ok3nko.eet.xml.XmlElement
import cz.ok3nko.eet.xml.XmlParseException
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Zpevnění MiniXml – docs/18, kap. 3.1 a 7.3. */
class MiniXmlTest {

    private fun ok(xml: String): XmlElement = MiniXml.parse(xml)

    private fun chyba(xml: String): XmlParseException = assertFailsWith<XmlParseException>(xml.take(80)) {
        MiniXml.parse(xml)
    }

    // ------------------------------------------------------------------ gramatika

    @Test
    fun gramatikaTagu() {
        val e = ok("<a:X xmlns:a=\"urn:a\"  b = '1'\n\tc=\"&quot;2&gt;\" ><Y/><a:Z></a:Z></a:X>")
        assertEquals("X", e.localName)
        assertEquals(mapOf("b" to "1", "c" to "\"2>"), e.attributes)
        assertEquals(listOf("Y", "Z"), e.children.map { it.localName })

        chyba("<X test=true/>")
        chyba("<X a=\"1\" smeti a=\"2\"/>")
        chyba("<X a=\"1\"b=\"2\"/>")
        chyba("<X a=\"1<2\"/>")
        chyba("<X a=\"1\" a='2'/>")
        chyba("<X a=\"1/>")
        chyba("<X a/>")
        chyba("<X =\"1\"/>")
        chyba("<X / >")
        chyba("<1X/>")
        chyba("<a:b:c/>")
        chyba("<a:/>")
        chyba("<X>")
        chyba("<X></Y>")
        chyba("<a:X></b:X>")
        chyba("<a:X></X>")
        chyba("</X>")
        chyba("<X/><Y/>")
        chyba("text<X/>")
        chyba("<X/>text")
        chyba("<![CDATA[x]]><X/>")
        chyba("")
        chyba("<!DOCTYPE x><x/>")
        chyba("<X><!-- neukončený </X>")
    }

    @Test
    fun duplicitniAtributy() {
        val e = ok("<X xmlns:x=\"urn:x\" pok=\"1\" x:pok=\"2\" test=\"t\"/>")
        assertEquals(setOf("pok"), e.duplicitniAtributy)
        assertEquals("1", e.attr("pok"))

        val ns = ok("<X xmlns=\"urn:a\" xmlns:pok=\"urn:b\" pok=\"1\"/>")
        assertEquals(emptySet(), ns.duplicitniAtributy)
        assertEquals(mapOf("pok" to "1"), ns.attributes)

        chyba("<X xmlns:a=\"1\" xmlns:a=\"2\"/>")
    }

    @Test
    fun bomNaZacatku() {
        val e = ok("\uFEFF<?xml version=\"1.0\" encoding=\"UTF-8\"?><X a=\"1\">t</X>")
        assertEquals("X", e.localName)
        assertEquals("t", e.text)
        chyba("\uFEFF") // jen BOM = prázdný dokument
        chyba("\uFEFF\uFEFF<X/>")
        chyba("\n\uFEFF<X/>")
        assertEquals("\uFEFF", ok("<X>\uFEFF</X>").text) // uvnitř dokumentu je to obyčejný znak
    }

    @Test
    fun primoZapsaneZnakyMimoXmlChar() {
        val spatne = (0x00..0x08) + 0x0B + 0x0C + (0x0E..0x1F) + 0xFFFE + 0xFFFF + 0xD800 + 0xDBFF + 0xDC00 + 0xDFFF
        for (k in spatne) {
            val c = k.toChar()
            chyba("<X>a${c}b</X>")
            chyba("<X a=\"a${c}b\"/>")
            chyba("<X><![CDATA[a${c}b]]></X>")
        }
        chyba("<X>\uDC00\uD800</X>") // obrácený pár
        chyba("<X>a\uD800</X>") // vysoký surrogát na konci textu
        // platné: TAB, LF, CR, hranice rozsahů a pár surrogátů
        val e =
            ok(
                "<X a=\"\t\n\r\uD7FF\uE000\uFFFD\uD83D\uDE00\">\t\n\r \u007F\u0085\uD7FF\uE000\uFFFD\uDBFF\uDFFF<![CDATA[\uD83D\uDE00\r]]></X>",
            )
        assertEquals("\t\n\r\uD7FF\uE000\uFFFD\uD83D\uDE00", e.attr("a"))
        assertEquals("\t\n\r \u007F\u0085\uD7FF\uE000\uFFFD\uDBFF\uDFFF\uD83D\uDE00\r", e.text)
        // podepsaný požadavek s CR/LF/TAB v textu i atributech projde
        ok(podepsanyPozadavek().replace("><", ">\r\n\t<"))
    }

    @Test
    fun textKomentareACdata() {
        val e = ok("<?xml version=\"1.0\"?>\n<!-- c --><X>a<!-- x -->b<![CDATA[<&>]]><?pi x?><Y/>c</X>\n ")
        assertEquals("ab<&>c", e.text)
    }

    // ------------------------------------------------------------------ entity

    @Test
    fun entity() {
        assertEquals("<>&\"'", ok("<X>&lt;&gt;&amp;&quot;&apos;</X>").text)
        assertEquals(
            "A\t\n\r é\uD83D\uDE00\uFFFD\uD7FF\uE000",
            ok("<X>&#65;&#9;&#xA;&#13;&#x20;&#xe9;&#x1F600;&#xFFFD;&#55295;&#xE000;</X>").text,
        )
        assertEquals("\uDBFF\uDFFF", ok("<X>&#x10FFFF;</X>").text)
        assertEquals("a&b", ok("<X a=\"a&amp;b\"/>").attr("a"))

        for (spatne in listOf(
            "&foo;", "&;", "&#;", "&#x;", "&#0;", "&#x8;", "&#xD800;", "&#xDFFF;", "&#xFFFE;", "&#x110000;",
            "&#12345678;", "&#x0000041;", "&#-1;", "&#+65;", "&#x-1;", "&#a;", "&#xG;", "&AMP;",
            "&amp", "& amp;", "&verylongname;", "a & b", "&",
        )) {
            chyba("<X>$spatne</X>")
            chyba("<X a=\"$spatne\"/>")
        }
    }

    // ------------------------------------------------------------------ limity

    @Test
    fun limity() {
        ok("<a>".repeat(MiniXml.MAX_HLOUBKA) + "</a>".repeat(MiniXml.MAX_HLOUBKA))
        chyba("<a>".repeat(MiniXml.MAX_HLOUBKA + 1) + "</a>".repeat(MiniXml.MAX_HLOUBKA + 1))

        ok("<r>" + "<a/>".repeat(MiniXml.MAX_PRVKU - 1) + "</r>")
        chyba("<r>" + "<a/>".repeat(MiniXml.MAX_PRVKU) + "</r>")

        fun atributy(n: Int) = "<X" + (1..n).joinToString("") { " a$it=\"$it\"" } + "/>"
        ok(atributy(MiniXml.MAX_ATRIBUTU))
        chyba(atributy(MiniXml.MAX_ATRIBUTU + 1))
        // xmlns se do limitu počítá
        chyba("<X xmlns=\"u\"" + (1..MiniXml.MAX_ATRIBUTU).joinToString("") { " a$it=\"$it\"" } + "/>")

        ok("<" + "a".repeat(MiniXml.MAX_DELKA_JMENA) + "/>")
        chyba("<" + "a".repeat(MiniXml.MAX_DELKA_JMENA + 1) + "/>")
        ok("<X " + "b".repeat(MiniXml.MAX_DELKA_JMENA) + "=\"1\"/>")
        chyba("<X " + "b".repeat(MiniXml.MAX_DELKA_JMENA + 1) + "=\"1\"/>")
    }

    @Test
    fun zpravyVyjimekNeobsahujiVstup() {
        val tajne = "TAJNE-xyz-987"
        listOf(
            "<$tajne></Y>",
            "<X>&$tajne;</X>",
            "<X a=$tajne/>",
            "<X>$tajne</Y>",
            "$tajne<X/>",
            "<!DOCTYPE $tajne><X/>",
            "<X $tajne/>",
        ).forEach { xml ->
            val e = chyba(xml)
            assertFalse(tajne in e.message.orEmpty(), e.message)
        }
    }

    // ------------------------------------------------------------------ výkon (lineární čas)

    private fun rychle(nazev: String, xml: String) {
        // zahřátí (JIT), pak měření
        runCatching { MiniXml.parse(xml) }
        val mark = TimeSource.Monotonic.markNow()
        val vysledek = runCatching { MiniXml.parse(xml) }
        val r = EetResponseParser.parse(200, xml, null, null)
        val t = mark.elapsedNow()
        assertTrue(vysledek.exceptionOrNull() is XmlParseException?, nazev)
        assertEquals(200, r.httpStatus)
        // kvadratický průběh na 64 kB trvá sekundy; 1 s je rezerva proti náhodnému selhání na CI
        assertTrue(t < 1.seconds, "$nazev: $t")
    }

    @Test
    fun vykon() {
        val n = 64_000
        rychle("&", "<X>" + "&".repeat(n) + "</X>")
        rychle("&a", "<X>" + "&a".repeat(n / 2) + "</X>")
        rychle("&a v atributu", "<X a=\"" + "&a".repeat(n / 2) + "\"/>")
        rychle("jméno tagu", "<" + "a".repeat(n) + "/>")
        rychle("koncový tag", "<a></" + "a".repeat(n) + ">")
        rychle("atributy bez =", "<X " + "b ".repeat(n / 2) + "/>")
        rychle("atribut bez uzavření", "<X a=\"" + "b".repeat(n) + "")
        rychle("zanoření", "<a>".repeat(10_000) + "</a>".repeat(10_000))
        rychle("komentář", "<X><!--" + "-".repeat(n) + "</X>")
        rychle("text", "<X>" + "a".repeat(n) + "</X>")
        rychle("mnoho prvků", "<X>" + "<a/>".repeat(n / 4) + "</X>")
    }

    // ------------------------------------------------------------------ fuzz a regrese

    private fun podepsanyPozadavek(): String {
        val v = FsVzory.CZ00000019
        val signer = object : EetSigner {
            override val certificateDer: ByteArray = Base64.decode(v.certificateBase64)
            override fun sign(data: ByteArray): ByteArray = ByteArray(256)
        }
        return EetMessageBuilder(signer).build(v.hlavicka, EetXml.dataElement(v.data)).xml
    }

    private val vzoryOdpovedi = listOf(
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">" +
            "<soapenv:Header/><soapenv:Body><eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/schema/v4\">" +
            "<eet:Hlavicka uuid_zpravy=\"123e4567-e89b-42d3-a456-426655440000\"" +
            " dat_prij=\"2027-03-04T18:25:21+01:00\"/>" +
            "<eet:Potvrzeni pok=\"987a6be5-6af5-44f3-b4fc-987654321000-ff\" test=\"true\"/>" +
            "<eet:Varovani kod_varov=\"1\">EIC poplatnika</eet:Varovani></eet:Odpoved></soapenv:Body></soapenv:Envelope>",
        "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body>" +
            "<eet:Odpoved xmlns:eet=\"http://fs.gov.cz/eet/schema/v4\">" +
            "<eet:Hlavicka dat_odmit=\"2027-03-04T18:25:21+01:00\"/>" +
            "<eet:Chyba kod=\"-1\">Docasna &amp; chyba</eet:Chyba></eet:Odpoved></soapenv:Body></soapenv:Envelope>",
    )

    @Test
    fun regreseVzoru() {
        val pozadavek = ok(podepsanyPozadavek())
        assertEquals("Envelope", pozadavek.localName)
        assertEquals(1, pozadavek.descendants("DigestValue").size)
        assertEquals(listOf("Hlavicka", "Data"), pozadavek.first("Trzba")!!.children.map { it.localName })
        vzoryOdpovedi.forEach { assertEquals("Envelope", ok(it).localName) }
    }

    @Test
    fun descendantsVPoradiDokumentu() {
        val e = ok("<a><b id=\"1\"><b id=\"2\"/></b><c><b id=\"3\"/></c></a>")
        assertEquals(listOf("1", "2", "3"), e.descendants("b").map { it.attr("id") })
        assertEquals("1", e.first("b")?.attr("id"))
        assertEquals(listOf(e), e.descendants("a"))
        // hloubka na limitu bez rekurze
        val hluboky = ok("<a>".repeat(MiniXml.MAX_HLOUBKA) + "</a>".repeat(MiniXml.MAX_HLOUBKA))
        assertEquals(MiniXml.MAX_HLOUBKA, hluboky.descendants("a").size)
    }

    @Test
    fun mutacniFuzz() {
        val vzory = vzoryOdpovedi + podepsanyPozadavek()
        val rnd = Random(20261212)
        val znaky = "<>&\"'=:;/"
        repeat(10_000) { k ->
            val sb = StringBuilder(vzory[k % vzory.size])
            repeat(rnd.nextInt(1, 4)) {
                val p = rnd.nextInt(sb.length)
                when (rnd.nextInt(3)) {
                    0 -> sb.deleteAt(p)
                    1 -> sb.insert(p, sb[p])
                    else -> sb[p] = znaky[rnd.nextInt(znaky.length)]
                }
            }
            val xml = sb.toString()
            try {
                MiniXml.parse(xml)
            } catch (e: XmlParseException) {
                // očekávané
            }
            assertEquals(200, EetResponseParser.parse(200, xml, null, null).httpStatus) // vrátí výsledek, nevyhodí
        }
    }
}
