package cz.ok3nko.eet.xml

/**
 * Exclusive XML Canonicalization 1.0 bez komentářů (W3C xml-exc-c14n) podstromu věrného stromu [MiniXml]
 * (apex = prvek a všichni potomci), **jen v profilu odpovědi FS z kroku 0** (docs/37 kap. 3, 5): bez
 * `InclusiveNamespaces` (PrefixList prázdný). Co profil nemá, se odmítne (`null` → `C14N`), nezobecňuje se:
 *  - prvek ne z věrného režimu;
 *  - komentář, instrukce zpracování nebo CDATA kdekoli v podstromu ([XmlElement.mimoProfil]);
 *  - atribut `xml:*` v podstromu (na předcích nevadí: exc-c14n je nedědí);
 *  - deklarace NS (i nepoužitá) na apexu, potomcích nebo předcích s URI, které není absolutní ASCII URI se
 *    schématem (relativní URI exc-c14n nedefinuje, lxml kanonizaci odmítne); `xmlns=""` je v pořádku.
 *
 * Pravidla (docs/37 kap. 5.3):
 *  - UTF-8; prvek `<qName` + deklarace NS + atributy + `>` … `</qName>`, prázdný prvek jako pár;
 *  - deklarace NS se vykreslí, když je prefix viditelně použit (prefix prvku, u prvku bez prefixu výchozí NS;
 *    prefixy atributů) a nejbližší vykreslený předek ho nevykreslil se stejnou hodnotou; `xmlns=""` jen u prvku
 *    bez prefixu, když předek vykreslil neprázdný výchozí NS; nepoužité deklarace vypadnou;
 *  - deklarace podle prefixu (výchozí první), atributy podle (URI NS, lokální jméno), bez NS první
 *    (pořadí kódových bodů);
 *  - escapování atributu `& < " #x9 #xA #xD`, textu `& < > #xD`; bílé textové uzly beze změny.
 *
 * Iterativně (bez rekurze); hloubku a velikost omezuje [MiniXml].
 */
internal object ExcC14n {

    /** Kanonické bajty podstromu [apex]; null = mimo profil kroku 0. */
    fun kanonizuj(apex: XmlElement): ByteArray? {
        val out = StringBuilder()
        val zasobnik = ArrayList<Ramec>()
        val predciVProfilu = generateSequence(apex.parent) { it.parent }.all { p -> p.nsDeklarace.all { platna(it) } }
        var dalsi: Ramec? = if (predciVProfilu) otevri(apex, emptyMap(), out) else null
        var vProfilu = dalsi != null
        while (dalsi != null) {
            zasobnik.add(dalsi)
            dalsi = null
            while (vProfilu && dalsi == null && zasobnik.isNotEmpty()) {
                val r = zasobnik[zasobnik.lastIndex]
                if (r.index < r.prvek.uzly.size) {
                    when (val u = r.prvek.uzly[r.index++]) {
                        is Uzel.Text -> escapujText(u.text, out)

                        is XmlElement -> {
                            dalsi = otevri(u, r.vykreslene, out)
                            vProfilu = dalsi != null
                        }
                    }
                } else {
                    out.append("</").append(r.prvek.qName).append('>')
                    zasobnik.removeAt(zasobnik.lastIndex)
                }
            }
        }
        return if (vProfilu) out.toString().encodeToByteArray() else null
    }

    /** Otevřený prvek: [vykreslene] = prefix ("" = výchozí) → URI vykreslené tímto prvkem nebo předky. */
    private class Ramec(val prvek: XmlElement, val vykreslene: Map<String, String>) {
        var index = 0
    }

    /** Vypíše počáteční tag [e]; null = mimo profil. */
    private fun otevri(e: XmlElement, vykreslenePredky: Map<String, String>, out: StringBuilder): Ramec? {
        val mimoProfil = !e.verny || e.mimoProfil || e.atributyQ.any { it.namespaceUri == MiniXml.NS_XML } ||
            !e.nsDeklarace.all { platna(it) }
        val nove = if (mimoProfil) null else noveDeklarace(e, vykreslenePredky)
        if (nove == null) return null
        out.append('<').append(e.qName)
        for ((p, uri) in nove.sortedWith { a, b -> porovnej(a.first, b.first) }) {
            out.append(if (p.isEmpty()) " xmlns=\"" else " xmlns:$p=\"")
            escapujAtribut(uri, out)
            out.append('"')
        }
        val atributy = e.atributyQ.sortedWith { a, b ->
            val podleNs = porovnej(a.namespaceUri ?: "", b.namespaceUri ?: "")
            if (podleNs != 0) podleNs else porovnej(a.localName, b.localName)
        }
        for (a in atributy) {
            out.append(' ')
            if (a.prefix != null) out.append(a.prefix).append(':')
            out.append(a.localName).append("=\"")
            escapujAtribut(a.value, out)
            out.append('"')
        }
        out.append('>')
        val vykreslene = if (nove.isEmpty()) vykreslenePredky else vykreslenePredky + nove
        return Ramec(e, vykreslene)
    }

    /**
     * Deklarace NS k vykreslení u [e]: viditelně použité prefixy, jejichž URI v rozsahu se liší od hodnoty
     * vykreslené předkem (u výchozího NS je nevykreslený = ""). null = nesvázaný prefix (věrný parser nepustí).
     */
    private fun noveDeklarace(e: XmlElement, vykreslenePredky: Map<String, String>): List<Pair<String, String>>? {
        val pouzite = LinkedHashSet<String>()
        pouzite += e.prefix ?: ""
        for (a in e.atributyQ) a.prefix?.let { pouzite += it }
        val nove = ArrayList<Pair<String, String>>()
        for (p in pouzite) {
            val vychozi = p.isEmpty()
            val uri = e.nsVRozsahu(p) ?: if (vychozi) "" else return null
            val predek = vykreslenePredky[p] ?: if (vychozi) "" else null
            if (uri != predek) nove += p to uri
        }
        return nove
    }

    /**
     * Deklarace v profilu: `xmlns=""`, nebo absolutní URI se schématem (`[A-Za-z][A-Za-z0-9+.-]*:`), celé jen
     * z tisknutelného ASCII bez mezery. Relativní URI exc-c14n nedefinuje (lxml kanonizaci odmítne).
     */
    private fun platna(d: DeklaraceNs): Boolean = (d.prefix.isEmpty() && d.uri.isEmpty()) || absolutniUri(d.uri)

    private fun absolutniUri(u: String): Boolean {
        val schema = u.indexOf(':')
        return schema > 0 && pismenoAscii(u[0]) &&
            (1 until schema).all { pismenoAscii(u[it]) || u[it] in '0'..'9' || u[it] in "+.-" } &&
            u.all { it.code in TISK_OD..TISK_DO }
    }

    private fun pismenoAscii(c: Char): Boolean = c in 'A'..'Z' || c in 'a'..'z'

    private fun escapujText(t: String, out: StringBuilder) {
        for (c in t) {
            when (c) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                '\r' -> out.append("&#xD;")
                else -> out.append(c)
            }
        }
    }

    private fun escapujAtribut(t: String, out: StringBuilder) {
        for (c in t) {
            when (c) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '"' -> out.append("&quot;")
                '\t' -> out.append("&#x9;")
                '\n' -> out.append("&#xA;")
                '\r' -> out.append("&#xD;")
                else -> out.append(c)
            }
        }
    }

    /** Pořadí kódových bodů Unicode (= pořadí bajtů UTF-8), ne jednotek UTF-16. */
    private fun porovnej(a: String, b: String): Int {
        val x = a.encodeToByteArray()
        val y = b.encodeToByteArray()
        for (k in 0 until minOf(x.size, y.size)) {
            val d = (x[k].toInt() and BAJT) - (y[k].toInt() and BAJT)
            if (d != 0) return d
        }
        return x.size - y.size
    }

    private const val BAJT = 0xFF
    private const val TISK_OD = 0x21
    private const val TISK_DO = 0x7E
}
