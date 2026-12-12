package cz.ok3nko.eet

import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.MiniXml
import cz.ok3nko.eet.xml.XmlElement
import cz.ok3nko.eet.xml.XmlParseException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** `MiniXml` – okrajové případy gramatiky, entit, limitů a výkonu nad rámec [MiniXmlTest] (docs/18, kap. 3.1). */
class MiniXmlOkrajeTest {

    private fun ok(xml: String): XmlElement = MiniXml.parse(xml)

    private fun chyba(xml: String): XmlParseException = assertFailsWith<XmlParseException>(xml.take(80)) { MiniXml.parse(xml) }

    @Test
    fun znakoveOdkazyHraniceDelky() {
        assertEquals("A", ok("<X>&#0000065;</X>").text)       // 7 desítkových číslic
        chyba("<X>&#00000065;</X>")                           // 8
        assertEquals("A", ok("<X>&#x000041;</X>").text)       // 6 hex číslic
        chyba("<X>&#x0000041;</X>")                           // 7
        assertEquals("\uD83D\uDE00", ok("<X>&#128512;</X>").text)
        assertEquals("\uFFFD", ok("<X>&#65533;</X>").text)
        chyba("<X>&#65534;</X>")                              // U+FFFE není XML Char
        chyba("<X>&#1114112;</X>")                            // 0x110000
        chyba("<X>&#X41;</X>")                                // velké X není platné
        chyba("<X>&#x 41;</X>")
        // odkazy na whitespace a znaky, které by jinak ukončily hodnotu / tag
        assertEquals("\"<'&", ok("<X a=\"&#34;&#60;&#39;&#38;\"/>").attr("a"))
        // dekódování neprobíhá rekurzivně
        assertEquals("&lt;", ok("<X>&amp;lt;</X>").text)
        assertEquals("&#65;", ok("<X>&#38;#65;</X>").text)
    }

    @Test
    fun hodnotyAtributu() {
        assertEquals("1>2", ok("<X a=\"1>2\"/>").attr("a"))
        assertEquals("\"", ok("<X a='\"'/>").attr("a"))
        assertEquals("'", ok("<X a=\"'\"/>").attr("a"))
        assertEquals("", ok("<X a=\"\"/>").attr("a"))
        chyba("<X a=\"1\"/")
        chyba("<X a=\"1\"")
        chyba("<X a=")
        chyba("<X a='1\"/>")
        chyba("<X a=\"1\"c/>")
    }

    @Test
    fun jmenaATagy() {
        assertEquals("a.b-c_d9", ok("<p:a.b-c_d9/>").localName)
        assertEquals("_x", ok("<_x/>").localName)
        chyba("<a:1b/>")
        chyba("<a:-b/>")
        chyba("<.a/>")
        chyba("<-a/>")
        chyba("<Odpověď/>")    // jen ASCII jména
        chyba("< X/>")
        chyba("<X/ >")
        chyba("<>")
        chyba("</>")
        // koncový tag: whitespace před > ano, jinde ne, atributy ne
        assertEquals("X", ok("<X></X \n\t>").localName)
        chyba("<X></ X>")
        chyba("<X></X a=\"1\">")
        chyba("<X></X")
        chyba("<X></X/>")
    }

    @Test
    fun obsahMimoKoren() {
        ok("<X/><!-- c --><?pi a?>\r\n\t ")
        ok("<?xml version=\"1.0\"?><!-- a --><?b?><X/>")
        chyba("<X/>&amp;")
        chyba("<X/><![CDATA[ ]]>")
        assertEquals("X", ok("\uFEFF<X/>").localName)  // jeden BOM na začátku je povolený
        assertEquals("X", ok("\uFEFF<?xml version=\"1.0\"?><X/>").localName)
        chyba("\uFEFF\uFEFF<X/>")  // druhý BOM už je text mimo kořen
        chyba(" \uFEFF<X/>")       // BOM jen na pozici 0
        chyba("<X/>\uFEFF")
        chyba("\u00A0<X/>")       // NBSP není XML whitespace
        chyba("<X/><Y/>")
        chyba("<?neukončená")
        chyba("<X><![CDATA[neukončená</X>")
        chyba("<X><!-- -- </X>")
        chyba("<!ELEMENT X ANY><X/>")
        chyba("<X><!DOCTYPE y></X>")
    }

    @Test
    fun textAPotomci() {
        val e = ok("<X>a<Y>b</Y>c<![CDATA[d]]><Z/>e</X>")
        assertEquals("acde", e.text)
        assertEquals("b", e.children[0].text)
        assertEquals(listOf("Y", "Z"), e.children.map { it.localName })
        assertEquals(listOf("Y"), e.deti("Y").map { it.localName })
        // CDATA se nedekóduje
        assertEquals("&amp;", ok("<X><![CDATA[&amp;]]></X>").text)
    }

    @Test
    fun limityHraniceSamouzaviraciPrvek() {
        val n = MiniXml.MAX_HLOUBKA
        // list na hloubce 32 projde, na 33 ne – i samouzavírací
        ok("<a>".repeat(n - 1) + "<b/>" + "</a>".repeat(n - 1))
        chyba("<a>".repeat(n) + "<b/>" + "</a>".repeat(n))
        // počet prvků se počítá napříč dokumentem, ne jen v jedné větvi
        val pul = (MiniXml.MAX_PRVKU - 1) / 2
        ok("<r><x>" + "<a/>".repeat(pul) + "</x><y>" + "<a/>".repeat(MiniXml.MAX_PRVKU - 3 - pul) + "</y></r>")
        chyba("<r><x>" + "<a/>".repeat(pul) + "</x><y>" + "<a/>".repeat(MiniXml.MAX_PRVKU - 2 - pul) + "</y></r>")
        // počet atributů včetně xmlns:* na hranici
        ok("<X" + (1..MiniXml.MAX_ATRIBUTU).joinToString("") { " xmlns:p$it=\"u\"" } + "/>")
        chyba("<X" + (1..MiniXml.MAX_ATRIBUTU + 1).joinToString("") { " xmlns:p$it=\"u\"" } + "/>")
        // délka QName se počítá včetně prefixu
        ok("<" + "p".repeat(31) + ":" + "a".repeat(32) + "/>")
        chyba("<" + "p".repeat(32) + ":" + "a".repeat(32) + "/>")
        // limit platí i pro jméno v koncovém tagu
        chyba("<a></" + "a".repeat(MiniXml.MAX_DELKA_JMENA + 1) + ">")
    }

    @Test
    fun jenXmlParseException() {
        // vstupy, které by v naivním parseru vedly na IndexOutOfBounds / NumberFormat
        val vstupy = listOf(
            "<", "<X", "<X ", "<X a", "<X a ", "<X a=", "<X a=\"", "<X/", "</", "</X", "<!", "<!-", "<!--", "<![CDATA[",
            "<?", "<X>&", "<X>&#", "<X>&#x", "<X>&#x;", "<X>&#99999999999999999999;</X>", "<X>&#xFFFFFFFFFFFF;</X>",
            "<X a=\"&#\"/>", "<X>]]></X>", "<X:/>", "<:X/>", "<X::Y/>", "\uD800", "<X>\uD800</X>",
        )
        vstupy.forEach { s ->
            val r = runCatching { MiniXml.parse(s) }
            val e = r.exceptionOrNull()
            assertTrue(e == null || e is XmlParseException, "$s: $e")
            assertEquals(200, EetResponseParser.parse(200, s, null).httpStatus) // vrátí výsledek, nevyhodí
        }
    }

    // ------------------------------------------------------------------ výkon

    private fun zmer(blok: () -> Unit): Duration {
        val mark = TimeSource.Monotonic.markNow()
        blok()
        return mark.elapsedNow()
    }

    private fun rychle(nazev: String, xml: String) {
        runCatching { MiniXml.parse(xml) } // zahřátí
        val t = zmer {
            val r = runCatching { MiniXml.parse(xml) }
            assertTrue(r.exceptionOrNull().let { it == null || it is XmlParseException }, nazev)
            assertEquals(200, EetResponseParser.parse(200, xml, null).httpStatus) // vrátí výsledek, nevyhodí
        }
        assertTrue(t < 1.seconds, "$nazev: $t") // kvadratický průběh na 64 kB trvá sekundy
    }

    @Test
    fun vykonDalsiVzory() {
        val n = 64_000
        rychle("komentáře", "<X>" + "<!---->".repeat(n / 7) + "</X>")
        rychle("PI", "<X>" + "<?a?>".repeat(n / 5) + "</X>")
        rychle("CDATA", "<X>" + "<![CDATA[]]>".repeat(n / 12) + "</X>")
        rychle("entity amp", "<X>" + "&amp;".repeat(n / 5) + "</X>")
        rychle("znakové odkazy", "<X a=\"" + "&#x41;".repeat(n / 6) + "\"/>")
        rychle("mezery v tagu", "<X" + " ".repeat(n) + "/>")
        rychle("neukončené komentáře", "<X>" + "<!--".repeat(n / 4))
        rychle("neukončené PI", "<X>" + "<?".repeat(n / 2))
        rychle("koncové tagy", "<X>" + "</X>".repeat(n / 4))
        rychle("text za kořenem", "<X/>" + " ".repeat(n) + "x")
        rychle("dlouhá hodnota atributu", "<X a=\"" + "b".repeat(n) + "\"/>")
        val pok = "987a6be5-6af5-44f3-b4fc-987654321000-02"
        rychle(
            "mnoho Varovani",
            "<Envelope><Body><Odpoved><Hlavicka dat_prij=\"2027-03-04T18:25:21+01:00\"/><Potvrzeni pok=\"$pok\"/>" +
                "<Varovani kod_varov=\"1\">t</Varovani>".repeat(990) + "</Odpoved></Body></Envelope>",
        )
        rychle("dlouhé dat_prij", "<Envelope><Body><Odpoved><Hlavicka dat_prij=\"" + " ".repeat(n) + "\"/><Potvrzeni pok=\"$pok\"/></Odpoved></Body></Envelope>")
    }
}
