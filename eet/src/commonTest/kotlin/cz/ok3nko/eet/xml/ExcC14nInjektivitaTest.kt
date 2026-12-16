package cz.ok3nko.eet.xml

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Injektivita exc-c14n v profilu (bz D1, docs/37 kap. 4.2 krok 7 „see what is signed“): kanonické bajty určují
 * strom jednoznačně. Důkaz vlastností: pro každý strom T v profilu dá zpětné parsování kanonických bajtů strom
 * ekvivalentní T (věrný režim: URI NS, QName, atributy, uzly v pořadí; výchozí režim, kterým `core` čte hodnoty
 * z kanonických bajtů: jména, atributy, text, děti). Pak c14n(T1) = c14n(T2) ⇒ T1 ≅ parse(c14n(T1)) ≅ T2.
 */
class ExcC14nInjektivitaTest {

    private fun verne(xml: String): XmlElement = MiniXml.parse(xml, verny = true)

    private fun c14n(e: XmlElement): String = assertNotNull(ExcC14n.kanonizuj(e)).decodeToString()

    /** Řetězec s délkou – jednoznačný zápis libovolného textu (i s oddělovači). */
    private fun d(s: String?): String = if (s == null) "-" else "${s.length}:$s"

    /** Věrný strom jako jednoznačný text: {URI}QName, atributy podle (URI, lokální jméno), uzly v pořadí. */
    private fun verna(e: XmlElement): String = StringBuilder().also { verna(e, it) }.toString()

    private fun verna(e: XmlElement, sb: StringBuilder) {
        sb.append("<{").append(d(e.namespaceUri)).append('}').append(e.qName)
        val atributy = e.atributyQ.sortedWith(compareBy({ it.namespaceUri ?: "" }, { it.localName }))
        for (a in atributy) {
            sb.append(" {").append(d(a.namespaceUri)).append('}').append(a.prefix).append(':')
            sb.append(a.localName).append('=').append(d(a.value))
        }
        sb.append('>')
        for (u in e.uzly) {
            when (u) {
                is Uzel.Text -> sb.append("T").append(d(u.text))
                is XmlElement -> verna(u, sb)
            }
        }
        sb.append("</>")
    }

    /**
     * Pohled výchozího režimu (jak ho čte `EetResponseParser`): lokální jméno, atributy podle lokálního jména
     * (u duplicit jen klíč – „první“ závisí na pořadí atributů, které c14n mění), duplicity, text, děti.
     */
    private fun vychozi(e: XmlElement): String = StringBuilder().also { vychozi(e, it) }.toString()

    private fun vychozi(e: XmlElement, sb: StringBuilder) {
        sb.append('<').append(e.localName)
        for ((k, v) in e.attributes.entries.sortedBy { it.key }) {
            sb.append(' ').append(k)
            if (k !in e.duplicitniAtributy) sb.append('=').append(d(v))
        }
        sb.append(" dup=").append(e.duplicitniAtributy.sorted()).append(" text=").append(d(e.text)).append('>')
        for (c in e.children) vychozi(c, sb)
        sb.append("</>")
    }

    private fun prvky(koren: XmlElement): List<XmlElement> {
        val out = ArrayList<XmlElement>()
        val z = ArrayList<XmlElement>()
        z.add(koren)
        while (z.isNotEmpty()) {
            val e = z.removeAt(z.lastIndex)
            out += e
            for (k in e.children.indices.reversed()) z.add(e.children[k])
        }
        return out
    }

    @Test
    fun zpetneParsovaniKanonickychBajtuDaEkvivalentniStrom() {
        val gen = NahodneXml(Random(20261216))
        val videne = HashMap<String, String>() // kanonické bajty → věrný strom (injektivita přímo)
        var apexu = 0
        repeat(3_000) { k ->
            val xml = gen.xml(gen.model())
            val koren = verne(xml)
            for (apex in prvky(koren)) {
                val c = c14n(apex)
                val kontext = "dokument $k: $xml\nc14n: $c"
                // věrný režim: stejný strom (URI NS, QName, atributy s NS, uzly)
                val zpet = verne(c)
                assertEquals(verna(apex), verna(zpet), kontext)
                // výchozí režim (core čte hodnoty z kanonických bajtů): stejné hodnoty
                assertEquals(vychozi(apex), vychozi(MiniXml.parse(c)), kontext)
                // kanonická forma je pevný bod
                assertEquals(c, c14n(zpet), kontext)
                val drivejsi = videne.put(c, verna(apex))
                if (drivejsi != null) assertEquals(drivejsi, verna(apex), "stejné bajty, jiný strom: $kontext")
                apexu++
            }
        }
        assertTrue(apexu > 10_000, "málo apexů: $apexu")
        assertTrue(videne.size > 5_000, "málo různých kanonických tvarů: ${videne.size}")
    }

    @Test
    fun dvojiceRuznychStromuDajiRuzneBajty() {
        // téměř shodné dokumenty, které se liší ve stromu: kanonické bajty se musí lišit
        val dvojice = listOf(
            "<a>&lt;b/&gt;</a>" to "<a><b/></a>",
            "<a><b>x&lt;/b&gt;&lt;b&gt;y</b></a>" to "<a><b>x</b><b>y</b></a>",
            "<a x=\"&quot; b=&quot;1\"/>" to "<a x=\"\" b=\"1\"/>",
            "<a x=\"1\"/>" to "<a x=\"1 \"/>",
            "<a>a&#13;</a>" to "<a>a\r</a>",
            "<a>a&#13;&#10;</a>" to "<a>a\r\n</a>",
            "<a x=\"&#9;\"/>" to "<a x=\"\t\"/>",
            "<a x=\"&#10;\"/>" to "<a x=\"\n\"/>",
            "<a xmlns=\"urn:u\"><b/></a>" to "<a xmlns=\"urn:u\"><b xmlns=\"\"/></a>",
            "<a xmlns:p=\"urn:u\" p:x=\"1\"/>" to "<a xmlns:p=\"urn:v\" p:x=\"1\"/>",
            "<a xmlns:p=\"urn:u\" p:x=\"1\"/>" to "<a xmlns:p=\"urn:u\" x=\"1\"/>",
            "<a>x<b/>y</a>" to "<a>xy<b/></a>",
            "<a> </a>" to "<a/>",
            "<a>&amp;lt;</a>" to "<a>&lt;</a>",
            "<a x=\"&amp;quot;\"/>" to "<a x=\"&quot;\"/>",
            "<a><b/><b/></a>" to "<a><b><b/></b></a>",
        )
        for ((x1, x2) in dvojice) {
            val c1 = c14n(verne(x1))
            val c2 = c14n(verne(x2))
            assertNotEquals(c1, c2, "$x1 × $x2")
            assertNotEquals(verna(verne(c1)), verna(verne(c2)), "$x1 × $x2")
        }
    }

    @Test
    fun stejnyStromRuznyZapisDaStejneBajty() {
        // rozdíly, které exc-c14n smaže (nejsou ve stromu): stejné bajty
        val dvojice = listOf(
            "<a x='\"'/>" to "<a x=\"&quot;\"/>",
            "<a x=\"'\"/>" to "<a x='&apos;'/>",
            "<a\ty=\"2\"\nx=\"1\"/>" to "<a x=\"1\" y=\"2\"/>",
            "<a xmlns:p=\"urn:p\" xmlns:q=\"urn:q\"><p:b/></a>" to "<a><p:b xmlns:p=\"urn:p\"/></a>",
            "<a>&#65;&#x42;</a>" to "<a>AB</a>",
            "<a>l1\r\nl2</a>" to "<a>l1\nl2</a>",
            "<a x=\"a\tb\"/>" to "<a x=\"a b\"/>",
            "<a></a >" to "<a/>",
            "<a>&gt;</a>" to "<a>></a>",
        )
        for ((x1, x2) in dvojice) {
            assertContentEquals(ExcC14n.kanonizuj(verne(x2)), ExcC14n.kanonizuj(verne(x1)), "$x1 × $x2")
        }
    }
}
