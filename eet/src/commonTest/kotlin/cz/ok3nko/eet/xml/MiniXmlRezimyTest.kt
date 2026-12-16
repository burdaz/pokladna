package cz.ok3nko.eet.xml

import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Výchozí režim [MiniXml] (parser odpovědi, `EetPriprava.kontrolaDat`) je po přidání věrného režimu beze změny
 * (docs/37 kap. 5.2, PR 1a): na každém vstupu dá stejný strom (jména, atributy, duplicity, text, děti) nebo stejnou
 * chybu (zprávu vč. pozice) jako zmrazená kopie původního parseru [MiniXmlPuvodni].
 */
class MiniXmlRezimyTest {

    /** Výsledek parseru jako text: strom, nebo zpráva chyby. */
    private fun puvodni(xml: String): String = try {
        vypis(MiniXmlPuvodni.parse(xml))
    } catch (e: XmlParseException) {
        "CHYBA " + e.message
    }

    private fun novy(xml: String): String = try {
        val e = MiniXml.parse(xml)
        overVychoziBezVernychUdaju(e)
        vypis(e)
    } catch (e: XmlParseException) {
        "CHYBA " + e.message
    }

    private fun vypis(e: PuvodniPrvek): String = buildString {
        append('<').append(e.localName).append(' ').append(e.attributes.entries.toList())
        append(' ').append(e.duplicitniAtributy.toList()).append(" text=").append(e.text.toList())
        for (d in e.children) append(vypis(d))
        append('>')
    }

    private fun vypis(e: XmlElement): String = buildString {
        append('<').append(e.localName).append(' ').append(e.attributes.entries.toList())
        append(' ').append(e.duplicitniAtributy.toList()).append(" text=").append(e.text.toList())
        for (d in e.children) append(vypis(d))
        append('>')
    }

    private fun overVychoziBezVernychUdaju(e: XmlElement) {
        assertTrue(!e.verny && e.qName.isEmpty() && e.parent == null && e.uzly.isEmpty() && !e.mimoProfil)
        assertTrue(e.nsDeklarace.isEmpty() && e.atributyQ.isEmpty() && e.prefix == null && e.namespaceUri == null)
        e.children.forEach { overVychoziBezVernychUdaju(it) }
    }

    private val korpus: List<String> =
        C14nVektory.ODPOVEDI.map { Base64.decode(it.b64).decodeToString() } +
            C14nVektory.OKRAJE.map { it.xml } +
            C14nVektory.NAHODNE.map { it.xml } +
            listOf(
                "${Char(0xFEFF)}<a/>",
                "<?xml version=\"1.0\"?>\r\n<!-- k --><a b=\"x\ty\r\nz\" c='&#13;&#9;'>" +
                    "t\r\nu\r<![CDATA[c\r\nd]]><?pi?></a>",
                "<p:a q:b=\"1\" b=\"2\" xmlns:p=\"urn:p\"><x:c/></p:a>",
                "<a xmlns:p=\"u\" xmlns:q=\"u\" p:x=\"1\" q:x=\"2\" x=\"3\"/>",
                "<a xmlns:p=\"\" xmlns:xml=\"urn:x\"><xml:b/><xmlns:c/></a>",
                "<a>&lt;&gt;&amp;&quot;&apos;&#x1F600;&#65;</a>",
                "<!DOCTYPE a><a/>",
                "<a>&x;</a>",
                "<a></b>",
                "<a/><b/>",
                "text<a/>",
                "<a b=\"1\" b=\"2\"/>",
                "<a>" + "<b/>".repeat(MiniXml.MAX_PRVKU) + "</a>",
                "<a>".repeat(MiniXml.MAX_HLOUBKA) + "</a>".repeat(MiniXml.MAX_HLOUBKA),
                "<a " + (1..MiniXml.MAX_ATRIBUTU).joinToString(" ") { "xmlns:p$it=\"u\"" } + " x=\"1\"/>",
                "<a>\u0001</a>",
                "<a b=\"\uD800\"/>",
            )

    @Test
    fun korpusStejneJakoPuvodni() {
        for (x in korpus) assertEquals(puvodni(x), novy(x), x.take(80))
    }

    @Test
    fun vernyAVychoziStromShodneNaOdpovedichPg() {
        // vektory PG nemají CR ani bílé znaky v atributech → normalizace věrného režimu nic nemění
        for (v in C14nVektory.ODPOVEDI) {
            val x = Base64.decode(v.b64).decodeToString()
            assertTrue('\r' !in x, v.nazev)
            val verny = MiniXml.parse(x, verny = true)
            val atributy = prvkyVerne(verny).flatMap { it.atributyQ }
            assertTrue(atributy.isNotEmpty() && atributy.none { a -> a.value.any { it in "\t\n" } }, v.nazev)
            assertEquals(vypis(MiniXml.parse(x)), vypis(verny), v.nazev)
        }
    }

    private fun prvkyVerne(e: XmlElement): List<XmlElement> = listOf(e) + e.children.flatMap { prvkyVerne(it) }

    @Test
    fun mutaceStejneJakoPuvodni() {
        val rnd = Random(20261216)
        val znaky = "<>&\"'=:;/\r\n\t x![]?-#"
        repeat(20_000) { k ->
            val sb = StringBuilder(korpus[k % korpus.size])
            repeat(rnd.nextInt(1, 5)) {
                if (sb.isEmpty()) return@repeat
                val p = rnd.nextInt(sb.length)
                when (rnd.nextInt(4)) {
                    0 -> sb.deleteAt(p)
                    1 -> sb.insert(p, sb[p])
                    2 -> sb.insert(p, znaky[rnd.nextInt(znaky.length)])
                    else -> sb[p] = znaky[rnd.nextInt(znaky.length)]
                }
            }
            val x = sb.toString()
            assertEquals(puvodni(x), novy(x), x.take(80))
        }
    }

    @Test
    fun vernyRezimNaKorpusuNehaziNicJinehoNezXmlParseException() {
        // fuzz věrného režimu: jen strom nebo XmlParseException (jiná výjimka test shodí)
        val rnd = Random(37)
        repeat(20_000) { k ->
            val sb = StringBuilder(korpus[k % korpus.size])
            repeat(rnd.nextInt(1, 5)) {
                if (sb.isNotEmpty()) sb.deleteAt(rnd.nextInt(sb.length))
            }
            try {
                MiniXml.parse(sb.toString(), verny = true)
            } catch (_: XmlParseException) {
                // očekávané
            }
        }
    }
}
