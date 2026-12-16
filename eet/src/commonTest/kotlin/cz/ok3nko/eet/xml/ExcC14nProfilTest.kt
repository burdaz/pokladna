package cz.ok3nko.eet.xml

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

/**
 * Hranice profilu exc-c14n (docs/37 kap. 5.1, 5.3, P7): mimo profil → `kanonizuj` vrátí null (nikdy „něco“),
 * a to přesně pro podstromy, které vadný uzel obsahují. Nepřátelský vstup: hluboké vnoření s mnoha deklaracemi,
 * atributy na limitu, dlouhé texty – bez zacyklení, v rozumném čase, jiná než očekávaná chyba parseru nevznikne.
 */
class ExcC14nProfilTest {

    private fun verne(xml: String): XmlElement = MiniXml.parse(xml, verny = true)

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

    // ------------------------------------------------------------------ mimo profil → null

    @Test
    fun mimoProfilVKterekoliHloubceAPozici() {
        val vlozky = listOf(
            "<!---->", "<!-- k -->", "<!--<a/>-->", "<?pi?>", "<?pi data?>", "<?xml-stylesheet href=\"x\"?>",
            "<![CDATA[]]>", "<![CDATA[x]]>", "<![CDATA[<a/>]]>",
        )
        val sablony = listOf(
            "<a>@</a>",
            "<a>x@</a>",
            "<a>@x</a>",
            "<a><b/>@</a>",
            "<a>@<b/></a>",
            "<a xmlns=\"urn:x\">t@t</a>",
            "<r xmlns:p=\"urn:p\"><p:a><b><c><d>@</d></c></b></p:a></r>",
            "<a><b/><b>@</b><b/></a>",
        )
        for (s in sablony) {
            for (v in vlozky) {
                val koren = verne(s.replace("@", v))
                assertNull(ExcC14n.kanonizuj(koren), "$s / $v")
            }
        }
    }

    @Test
    fun xmlAtributyVPodstromuKdekoli() {
        val sablony = listOf(
            "<a @/>",
            "<a><b @/></a>",
            "<a><b><c><d @>t</d></c></b></a>",
            "<a xmlns=\"urn:x\"><b @/></a>",
        )
        for (a in listOf("xml:lang=\"cs\"", "xml:space=\"preserve\"", "xml:id=\"x\"", "xml:base=\"http://x/\"")) {
            for (s in sablony) {
                assertNull(ExcC14n.kanonizuj(verne(s.replace("@", a))), "$s / $a")
            }
        }
    }

    @Test
    fun nahodnaVlozkaMimoProfilOdmitnePravePodstromySNi() {
        // náhodný dokument v profilu, do jednoho prvku X vložka mimo profil: null právě pro X a jeho předky
        val rnd = Random(707)
        val gen = NahodneXml(rnd)
        val vlozky = listOf("<!-- k -->", "<?pi x?>", "<![CDATA[x]]>", "xml:lang=\"cs\"")
        var nullu = 0
        var bajtu = 0
        repeat(1_500) { k ->
            val model = gen.model()
            val modelPrvky = gen.prvky(model)
            val ix = rnd.nextInt(modelPrvky.size)
            val x = modelPrvky[ix]
            val vlozka = vlozky[k % vlozky.size]
            x.vlozka = vlozka
            x.vlozkaDoZnacky = vlozka.startsWith("xml:")
            x.vlozkaPozice = rnd.nextInt(x.obsah.size + 1)
            val xml = gen.xml(model)
            val strom = prvky(verne(xml))
            assertEquals(modelPrvky.size, strom.size, xml)
            val sVlozkou = generateSequence(strom[ix]) { it.parent }.toSet()
            for (e in strom) {
                val c = ExcC14n.kanonizuj(e)
                if (e in sVlozkou) {
                    assertNull(c, "podstrom s vložkou $vlozka: $xml")
                    nullu++
                } else {
                    assertNotNull(c, "podstrom bez vložky $vlozka: $xml")
                    bajtu++
                }
            }
        }
        assertTrue(nullu > 1_500 && bajtu > 1_500, "null $nullu, bajty $bajtu")
    }

    @Test
    fun stromMimoParserOdmitne() {
        // ruční stromy (věrný parser by je nepustil): výchozí prvek uvnitř věrného, nesvázaný prefix prvku a atributu
        val koren = XmlElement("a", emptyMap(), verny = true, qName = "a")
        koren.pridejUzel(XmlElement("b", emptyMap()))
        assertNull(ExcC14n.kanonizuj(koren), "výchozí režim v podstromu")
        assertNull(ExcC14n.kanonizuj(XmlElement("a", emptyMap(), verny = true, qName = "p:a", prefix = "p")))
        val atribut = XmlElement(
            "a",
            mapOf("x" to "1"),
            verny = true,
            qName = "a",
            atributyQ = listOf(AtributQ("p", "x", "urn:p", "1")),
        )
        assertNull(ExcC14n.kanonizuj(atribut), "nesvázaný prefix atributu")
    }

    @Test
    fun relativniUriNsMimoProfil() {
        // NÁLEZ (tester, B-2 PR 1a): relativní URI NS exc-c14n nedefinuje (W3C C14N 1.0 / XML Plenary) a orákulum
        // lxml (libxml2) kanonizaci odmítne („C14N failed“); profil kroku 0 má jen absolutní URI (P9). ExcC14n vrací
        // bajty – „co profil nemá, se odmítne“ (docs/37 kap. 5.1) tu neplatí. Bez dopadu na bezpečnost (podpis FS
        // nad relativním URI nevznikne), jde o odchylku od orákula a principu fail-closed.
        val pripady = listOf(
            "<p:a xmlns:p=\"rel\"/>" to 0,
            "<a xmlns=\"rel/x\"/>" to 0,
            "<r xmlns:p=\"../p\"><p:b/></r>" to 1,
            "<r xmlns=\"d\"><b><c/></b></r>" to 1,
        )
        for ((xml, apex) in pripady) {
            val e = prvky(verne(xml))[apex]
            assertNull(ExcC14n.kanonizuj(e)?.decodeToString(), "relativní URI NS: $xml (apex $apex)")
        }
    }

    @Test
    fun inclusiveNamespacesJeJenData() {
        // kanonizuj nemá PrefixList: InclusiveNamespaces v SignedInfo se nevykoná (#default ani prefix se nevykreslí);
        // odmítnutí patří ověření SignedInfo (PR 1b, krok 3), c14n ho nesmí potichu použít
        val si = verne(
            "<Signature xmlns=\"urn:ds\" xmlns:soap=\"urn:s\"><SignedInfo><CanonicalizationMethod A=\"c\">" +
                "<ec:InclusiveNamespaces xmlns:ec=\"urn:ec\" PrefixList=\"#default soap\"/></CanonicalizationMethod>" +
                "</SignedInfo></Signature>",
        ).children.single()
        assertEquals(
            "<SignedInfo xmlns=\"urn:ds\"><CanonicalizationMethod A=\"c\">" +
                "<ec:InclusiveNamespaces xmlns:ec=\"urn:ec\" PrefixList=\"#default soap\"></ec:InclusiveNamespaces>" +
                "</CanonicalizationMethod></SignedInfo>",
            ExcC14n.kanonizuj(si)?.decodeToString(),
        )
    }

    // ------------------------------------------------------------------ nepřátelský vstup a výkon

    /** Limity s rezervou pro iOS simulátor (debug K/N je řádově pomalejší než JVM); hlídají zacyklení a blow-up. */
    private fun casem(limit: Duration, popis: String, blok: () -> Unit) {
        val t = measureTime(blok)
        assertTrue(t < limit, "$popis: $t (limit $limit)")
    }

    /** Parse + c14n z každého prvku jako apexu; vrátí délku kanonického výstupu kořene. */
    private fun vse(xml: String): Int {
        val koren = verne(xml)
        for (e in prvky(koren)) assertNotNull(ExcC14n.kanonizuj(e))
        return assertNotNull(ExcC14n.kanonizuj(koren)).size
    }

    @Test
    fun hlubokeVnoreniSMnohaDeklaracemi() {
        // kořen deklaruje 15 prefixů, každá úroveň předeklaruje 15 jiných (nsVRozsahu prochází předky), prvky
        // používají prefix z kořene; 32 úrovní (limit hloubky) v 7 větvích ≈ 64 KiB (limit těla odpovědi)
        val n = MiniXml.MAX_ATRIBUTU - 1
        val koren = (0 until n).joinToString(" ", "<k ", ">") { "xmlns:p$it=\"urn:p$it\"" }
        val uroven = (0 until n).joinToString(" ", "<p0:e ", ">") { "xmlns:q$it=\"urn:q$it\"" }
        val vetev = uroven.repeat(MiniXml.MAX_HLOUBKA - 1) + "t" + "</p0:e>".repeat(MiniXml.MAX_HLOUBKA - 1)
        val xml = koren + vetev.repeat(7) + "</k>"
        assertTrue(xml.length in 60_000..70_000, "${xml.length}")
        casem(1.seconds, "hluboké vnoření, ${xml.length} znaků") { assertTrue(vse(xml) > 0) }
        // limity parseru na maximu (≈ 1000 prvků, 290 kB – nad limitem těla): jen bez blow-upu
        val max = koren + vetev.repeat((MiniXml.MAX_PRVKU - 1) / (MiniXml.MAX_HLOUBKA - 1)) + "</k>"
        casem(5.seconds, "limity parseru, ${max.length} znaků") { assertTrue(vse(max) > 0) }
        // atributy z kořenových prefixů na každé úrovni: nejhlubší prvek jako apex vykreslí všech 15 deklarací
        val atr = (0 until n).joinToString(" ", "<p1:e ", ">") { "p$it:a=\"$it\"" }
        val xml2 = koren + atr.repeat(MiniXml.MAX_HLOUBKA - 1) + "</p1:e>".repeat(MiniXml.MAX_HLOUBKA - 1) + "</k>"
        casem(1.seconds, "atributy přes předky") { assertTrue(vse(xml2) > 0) }
        val nejhlubsi = prvky(verne(xml2)).last()
        val c = assertNotNull(ExcC14n.kanonizuj(nejhlubsi)).decodeToString()
        assertEquals(n, Regex("xmlns:p[0-9]+=").findAll(c).count(), c)
        assertTrue(c.startsWith("<p1:e xmlns:p0=\"urn:p0\" xmlns:p1=\"urn:p1\" xmlns:p10=\"urn:p10\""), c)
    }

    @Test
    fun atributyNaLimituA12kB() {
        // 16 atributů (limit) s NS i bez, prefixy se předeklarují u každého prvku → c14n vykresluje deklarace znovu
        val prvek = (0 until 8).joinToString(" ", "<p:e ", "/>") { "xmlns:p$it=\"urn:$it\" p$it:a=\"&amp;&#9;\"" }
        val xml = "<r xmlns:p=\"urn:p\">" + prvek.repeat(12_000 / prvek.length) + "</r>"
        assertTrue(xml.length in 11_000..13_000)
        casem(1.seconds, "12 kB, 16 atributů na prvek") { vse(xml) }
        val nadLimit = "<r xmlns:p=\"urn:p\">" + prvek.replace("<p:e ", "<p:e x=\"1\" ") + "</r>"
        val chyba = assertFailsWith<XmlParseException> { verne(nadLimit) }
        assertTrue(chyba.message.orEmpty().startsWith("překročen počet atributů"), chyba.message)
    }

    @Test
    fun dlouheTextyAHodnoty() {
        val text = "&amp;&#13;\n&lt;x&#x1F600;".repeat(4_000) // ~100 kB vstupu
        val hodnota = "&quot;\t&#9;".repeat(4_000)
        val xml = "<a xmlns=\"urn:a\" v=\"$hodnota\"><b>$text</b>$text</a>"
        casem(2.seconds, "dlouhé texty ${xml.length} znaků") {
            val c = assertNotNull(ExcC14n.kanonizuj(verne(xml))).decodeToString()
            assertTrue(c.startsWith("<a xmlns=\"urn:a\" v=\"&quot; &#x9;&quot;"))
            assertEquals(4_000 * 2, c.split("&#xD;").size - 1)
        }
    }

    @Test
    fun nadLimitemJenXmlParseException() {
        val hloubka = "<a>".repeat(MiniXml.MAX_HLOUBKA + 1) + "</a>".repeat(MiniXml.MAX_HLOUBKA + 1)
        val prvku = "<a>" + "<b/>".repeat(MiniXml.MAX_PRVKU) + "</a>"
        val atributu = (0..MiniXml.MAX_ATRIBUTU).joinToString(" ", "<a ", "/>") { "a$it=\"\"" }
        val deklaraci = (0..MiniXml.MAX_ATRIBUTU).joinToString(" ", "<a ", "/>") { "xmlns:p$it=\"urn:x\"" }
        val jmeno = "<" + "a".repeat(MiniXml.MAX_DELKA_JMENA + 1) + "/>"
        val prefixJmeno = "<p:" + "a".repeat(MiniXml.MAX_DELKA_JMENA) + " xmlns:p=\"urn:p\"/>"
        val entita = "<a>&" + "a".repeat(MiniXml.MAX_DELKA_ENTITY + 1) + ";</a>"
        val neukoncena = "<a b=\"" + "x".repeat(100_000)
        for (x in listOf(hloubka, prvku, atributu, deklaraci, jmeno, prefixJmeno, entita, neukoncena)) {
            casem(1.seconds, x.take(20)) { assertFailsWith<XmlParseException>(x.take(40)) { verne(x) } }
        }
    }
}
