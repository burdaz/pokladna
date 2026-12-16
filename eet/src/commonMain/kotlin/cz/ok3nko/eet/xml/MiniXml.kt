package cz.ok3nko.eet.xml

/**
 * Uzel obsahu prvku ve věrném režimu [MiniXml] v pořadí dokumentu: prvek ([XmlElement]) nebo text ([Uzel.Text]).
 */
internal sealed interface Uzel {
    /**
     * Souvislý text mezi značkami: entity dekódované, konce řádků normalizované (XML 1.0 §2.11), bílé znaky beze
     * změny. Text oddělený komentářem, PI nebo CDATA tvoří více uzlů (prvek je pak [XmlElement.mimoProfil]).
     */
    class Text(val text: String) : Uzel
}

/** Deklarace NS ve věrném režimu: [prefix] "" = výchozí NS; [uri] "" (jen u výchozího) = `xmlns=""`. */
internal class DeklaraceNs(val prefix: String, val uri: String)

/** Atribut (ne deklarace NS) ve věrném režimu; [prefix] a [namespaceUri] null = atribut bez NS. */
internal class AtributQ(val prefix: String?, val localName: String, val namespaceUri: String?, val value: String)

/**
 * Prvek dokumentu z [MiniXml]. Ve výchozím režimu se namespace neřeší – prvky i atributy jsou podle lokálního jména.
 *
 * [duplicitniAtributy]: lokální jména, která se v tagu opakují pod různými QName (`pok` + `x:pok`);
 * v [attributes] je hodnota prvního z nich.
 *
 * Věrný režim ([verny], `MiniXml.parse(xml, verny = true)`, jen odpověď FS pro ověření podpisu, docs/37 kap. 5.2)
 * navíc nese [qName], [prefix], [namespaceUri], [parent], [nsDeklarace] (v pořadí, i nepoužité a `xmlns=""`),
 * [atributyQ] (v pořadí), [uzly] a [mimoProfil]. Ve výchozím režimu jsou prázdné. Identita uzlu = instance.
 *
 * **Kontroly podpisu (PR 1b) ve věrném stromu** rozlišují prvky jen podle [namespaceUri] (a lokálního jména
 * spolu s ním) a atributy jen přes [atribut] (URI NS + lokální jméno), nikdy přes [attr], [attributes],
 * [deti], [descendants] či [first] podle samotného [localName] – ty NS neřeší (`Id` ≠ `wsu:Id`).
 */
internal class XmlElement(
    val localName: String,
    val attributes: Map<String, String>,
    val duplicitniAtributy: Set<String> = emptySet(),
    val verny: Boolean = false,
    val qName: String = "",
    val prefix: String? = null,
    val namespaceUri: String? = null,
    val parent: XmlElement? = null,
    val nsDeklarace: List<DeklaraceNs> = emptyList(),
    val atributyQ: List<AtributQ> = emptyList(),
) : Uzel {
    val children: MutableList<XmlElement> = mutableListOf()

    private val textBuilder = StringBuilder()
    val text: String get() = textBuilder.toString()
    internal fun appendText(t: CharSequence) {
        textBuilder.append(t)
    }

    /** Alokuje se až prvním uzlem (výchozí režim nealokuje nic). */
    private var uzlyVerne: ArrayList<Uzel>? = null

    /** Děti (prvky a texty) v pořadí dokumentu; jen věrný režim. */
    val uzly: List<Uzel> get() = uzlyVerne ?: emptyList()
    internal fun pridejUzel(u: Uzel) {
        (uzlyVerne ?: ArrayList<Uzel>().also { uzlyVerne = it }).add(u)
    }

    /** Přímý obsah prvku měl komentář, instrukci zpracování nebo CDATA (jen věrný režim). */
    var mimoProfil: Boolean = false
        internal set

    /** Podle lokálního jména bez NS – ve věrném stromu pro kontroly podpisu nepoužívat, viz [atribut]. */
    fun attr(localName: String): String? = attributes[localName]

    /**
     * Hodnota atributu s URI NS [namespaceUri] (null = bez NS) a lokálním jménem [localName]; jen věrný režim.
     * Jednoznačná: duplicitní (URI NS, lokální jméno) věrný parser odmítne. Jediný způsob čtení atributů pro
     * kontroly podpisu (PR 1b).
     */
    fun atribut(namespaceUri: String?, localName: String): String? =
        atributyQ.firstOrNull { it.namespaceUri == namespaceUri && it.localName == localName }?.value

    /**
     * URI NS svázané s [prefix] v rozsahu prvku (null nebo "" = výchozí NS). null = nesvázaný prefix nebo bez
     * výchozího NS (i po `xmlns=""`). Prefix `xml` je svázaný vždy. Jen věrný režim.
     */
    fun nsVRozsahu(prefix: String?): String? {
        val p = prefix ?: ""
        if (p == "xml") return MiniXml.NS_XML
        // nejbližší deklarace: prvek, pak předci (prefix je na jednom prvku deklarovaný nejvýš jednou)
        val d = generateSequence(this) { it.parent }
            .flatMap { it.nsDeklarace.asSequence() }
            .firstOrNull { it.prefix == p }
        return d?.uri?.ifEmpty { null }
    }

    /** Přímé děti s daným lokálním jménem. */
    fun deti(localName: String): List<XmlElement> = children.filter { it.localName == localName }

    /** Tento prvek a všichni potomci s daným jménem v pořadí dokumentu (bez rekurze). */
    fun descendants(localName: String): List<XmlElement> {
        val out = mutableListOf<XmlElement>()
        val stack = ArrayList<XmlElement>()
        stack.add(this)
        while (stack.isNotEmpty()) {
            val e = stack.removeAt(stack.lastIndex)
            if (e.localName == localName) out += e
            for (k in e.children.indices.reversed()) stack.add(e.children[k])
        }
        return out
    }

    fun first(localName: String): XmlElement? = descendants(localName).firstOrNull()
}

/** Chyba parsování. Zpráva obsahuje jen kategorii a pozici, nikdy obsah vstupu. */
internal class XmlParseException(message: String) : Exception(message)

/**
 * Minimální XML parser pro odpovědi EET (malé, pevně dané dokumenty), odolný proti nepřátelskému
 * vstupu (docs/18, kap. 3.1):
 *  - jeden průchod vstupem, lineární čas, bez regexu a bez rekurze;
 *  - striktní gramatika tagu, koncový tag musí mít stejný QName;
 *  - jen pět předdefinovaných entit a znakové odkazy na XML Char, přímo zapsané znaky v textu,
 *    CDATA a hodnotách atributů také jen XML Char, jinak výjimka;
 *  - limity hloubky, počtu prvků, atributů a délky jmen;
 *  - DOCTYPE/DTD odmítne (XXE); komentáře a instrukce zpracování přeskočí, CDATA jako text.
 *
 * **Věrný režim** (`verny = true`, jen odpověď FS pro exc-c14n a ověření podpisu, docs/37 kap. 5.2): stejná
 * gramatika, limity a odmítnutí DTD, navíc
 *  - normalizace XML 1.0: konce řádků (§2.11, CRLF a CR → LF, před parsováním) a hodnoty atributů (§3.3.3,
 *    doslovné TAB, LF → mezera; znakové odkazy `&#9;`, `&#10;`, `&#13;` zůstanou);
 *  - NS podle Namespaces in XML 1.0: deklarace v pořadí (i nepoužité, `xmlns=""`, dva prefixy na stejné URI),
 *    URI NS prvků i atributů; nesvázaný prefix, `xmlns:p=""`, deklarace `xml`/`xmlns` a prvek s prefixem
 *    `xml`/`xmlns` → výjimka; duplicitní atribut podle (URI NS, lokální jméno) → výjimka;
 *  - doslovné `]]>` v textu → výjimka (XML 1.0 §2.4);
 *  - strom s rodiči a uzly v pořadí (prvek | text); komentář, PI a CDATA uvnitř prvku označí prvek
 *    [XmlElement.mimoProfil] (c14n je pak odmítne).
 *
 * Výchozí režim (parser odpovědi, `EetPriprava.kontrolaDat`) se věrným režimem nemění.
 * [MAX_ATRIBUTU] počítá i deklarace `xmlns` (odpověď PG nejvýš 7, docs/37 P11).
 */
internal object MiniXml {

    const val MAX_HLOUBKA = 32
    const val MAX_PRVKU = 1000
    const val MAX_ATRIBUTU = 16
    const val MAX_DELKA_JMENA = 64
    const val MAX_DELKA_ENTITY = 10

    const val NS_XML = "http://www.w3.org/XML/1998/namespace"
    const val NS_XMLNS = "http://www.w3.org/2000/xmlns/"
    private const val XMLNS_PREFIX = "xmlns:"
    private const val BOM = 0xFEFF

    fun parse(xml: String, verny: Boolean = false): XmlElement =
        if (verny) Parser(normalizujKonceRadku(xml), true).parse() else Parser(xml, false).parse()

    /** XML 1.0 §2.11: CRLF a samotné CR → LF (procesor to dělá před parsováním). */
    private fun normalizujKonceRadku(s: String): String {
        if (s.indexOf('\r') < 0) return s
        val sb = StringBuilder(s.length)
        var j = 0
        while (j < s.length) {
            val c = s[j]
            if (c == '\r') {
                sb.append('\n')
                if (j + 1 < s.length && s[j + 1] == '\n') j++
            } else {
                sb.append(c)
            }
            j++
        }
        return sb.toString()
    }

    private class Parser(private val s: String, private val verny: Boolean) {
        private var i = 0
        private val stack = ArrayList<XmlElement>()
        private val qnames = ArrayList<String>()
        private var root: XmlElement? = null
        private var pocetPrvku = 0

        private fun fail(kategorie: String, pozice: Int = i): Nothing =
            throw XmlParseException("$kategorie (pozice $pozice)")

        fun parse(): XmlElement {
            // jeden BOM na začátku je v XML povolený (Ktor bodyAsText ho ponechá jako znak)
            if (s.isNotEmpty() && s[0].code == BOM) i = 1
            while (i < s.length) {
                if (s[i] != '<') {
                    text()
                    continue
                }
                when {
                    s.startsWith("<?", i) -> {
                        oznacMimoProfil()
                        skipPast(i + 2, "?>", "neukončená instrukce zpracování")
                    }

                    s.startsWith("<!--", i) -> {
                        oznacMimoProfil()
                        skipPast(i + 4, "-->", "neukončený komentář")
                    }

                    s.startsWith("<![CDATA[", i) -> cdata()

                    s.startsWith("<!", i) -> fail("DTD/DOCTYPE není podporováno")

                    s.startsWith("</", i) -> endTag()

                    else -> startTag()
                }
            }
            if (stack.isNotEmpty()) fail("neukončený prvek")
            return root ?: fail("prázdný dokument")
        }

        /** Věrný režim: komentář nebo PI uvnitř prvku (mimo kořen se nic neoznačí). */
        private fun oznacMimoProfil() {
            if (verny) stack.lastOrNull()?.mimoProfil = true
        }

        private fun skipPast(from: Int, terminator: String, kategorie: String) {
            val end = s.indexOf(terminator, from)
            if (end < 0) fail(kategorie)
            i = end + terminator.length
        }

        private fun text() {
            val end = s.indexOf('<', i).let { if (it < 0) s.length else it }
            val parent = stack.lastOrNull()
            if (parent == null) {
                for (k in i until end) if (!isWs(s[k])) fail("text mimo kořenový prvek", k)
            } else {
                if (verny) bezKonceCdata(i, end)
                val sb = StringBuilder(end - i)
                decode(i, end, sb)
                parent.appendText(sb)
                if (verny) parent.pridejUzel(Uzel.Text(sb.toString()))
            }
            i = end
        }

        /** Věrný režim: doslovné `]]>` v textu XML 1.0 (§2.4) nedovoluje (lxml ho odmítne); jen úsek [from, to). */
        private fun bezKonceCdata(from: Int, to: Int) {
            for (k in from until to - 2) {
                if (s[k] == ']' && s[k + 1] == ']' && s[k + 2] == '>') fail("]]> v textu", k)
            }
        }

        private fun cdata() {
            val parent = stack.lastOrNull() ?: fail("text mimo kořenový prvek")
            val end = s.indexOf("]]>", i + 9)
            if (end < 0) fail("neukončená CDATA")
            overZnaky(i + 9, end)
            parent.appendText(s.subSequence(i + 9, end))
            if (verny) {
                parent.mimoProfil = true
                parent.pridejUzel(Uzel.Text(s.substring(i + 9, end)))
            }
            i = end + 3
        }

        private fun startTag() {
            val zacatek = i
            i++ // '<'
            val qName = readName()
            if (stack.isEmpty() && root != null) fail("více kořenových prvků")
            if (++pocetPrvku > MAX_PRVKU) fail("překročen počet prvků")
            if (stack.size + 1 > MAX_HLOUBKA) fail("překročena hloubka zanoření")

            val attrs = LinkedHashMap<String, String>()
            val qnamesAtributu = HashSet<String>()
            val duplicitni = LinkedHashSet<String>()
            val surove = if (verny) ArrayList<Pair<String, String>>() else null
            var pocetAtributu = 0
            val selfClosing: Boolean
            while (true) {
                val mezera = skipWs()
                if (i >= s.length) fail("neukončený tag")
                val c = s[i]
                if (c == '>') {
                    i++
                    selfClosing = false
                    break
                }
                if (c == '/') {
                    if (i + 1 < s.length && s[i + 1] == '>') {
                        i += 2
                        selfClosing = true
                        break
                    }
                    fail("neplatný tag")
                }
                if (!mezera) fail("neplatný tag")
                val an = readName()
                if (++pocetAtributu > MAX_ATRIBUTU) fail("překročen počet atributů")
                skipWs()
                if (i >= s.length || s[i] != '=') fail("neplatný atribut")
                i++
                skipWs()
                if (i >= s.length) fail("neukončený tag")
                val quote = s[i]
                if (quote != '"' && quote != '\'') fail("hodnota atributu bez uvozovek")
                i++
                val valStart = i
                while (i < s.length && s[i] != quote) {
                    if (s[i] == '<') fail("znak < v hodnotě atributu")
                    i++
                }
                if (i >= s.length) fail("neukončená hodnota atributu", valStart)
                val valEnd = i
                i++ // uzavírací uvozovka
                if (!qnamesAtributu.add(an)) fail("duplicitní atribut", valStart)
                val sb = StringBuilder(valEnd - valStart)
                decode(valStart, valEnd, sb, atribut = true)
                surove?.add(an to sb.toString())
                if (an == "xmlns" || an.startsWith("xmlns:")) continue
                val local = localName(an)
                if (local in attrs) duplicitni += local else attrs[local] = sb.toString()
            }

            val parent = stack.lastOrNull()
            val element = if (surove != null) {
                vernyPrvek(qName, attrs, duplicitni, surove, parent, zacatek)
            } else {
                XmlElement(localName(qName), attrs, duplicitni)
            }
            if (parent == null) {
                root = element
            } else {
                parent.children += element
                if (verny) parent.pridejUzel(element)
            }
            if (!selfClosing) {
                stack.add(element)
                qnames.add(qName)
            }
        }

        /** Věrný režim: deklarace NS, URI NS prvku a atributů podle Namespaces in XML 1.0. */
        private fun vernyPrvek(
            qName: String,
            attrs: Map<String, String>,
            duplicitni: Set<String>,
            surove: List<Pair<String, String>>,
            parent: XmlElement?,
            pozice: Int,
        ): XmlElement {
            val deklarace = deklaraceNs(surove, pozice)

            /** URI NS prefixu ("" = výchozí) v rozsahu nového prvku; null = nesvázaný / bez výchozího. */
            fun uri(p: String): String? {
                val d = deklarace.firstOrNull { it.prefix == p }
                return if (d != null) d.uri.ifEmpty { null } else parent?.nsVRozsahu(p)
            }

            val prefix = prefixQName(qName)
            if (prefix == "xml" || prefix == "xmlns") fail("vyhrazený prefix prvku", pozice)
            val nsPrvku = if (prefix == null) uri("") else uri(prefix) ?: fail("nesvázaný prefix", pozice)
            val atributy = atributyQ(surove, pozice) { uri(it) }
            return XmlElement(
                localName = localName(qName),
                attributes = attrs,
                duplicitniAtributy = duplicitni,
                verny = true,
                qName = qName,
                prefix = prefix,
                namespaceUri = nsPrvku,
                parent = parent,
                nsDeklarace = deklarace,
                atributyQ = atributy,
            )
        }

        /**
         * Atributy tagu (bez deklarací NS) v pořadí s URI NS: bez prefixu bez NS, `xml` → [NS_XML], jinak podle [uri].
         * Nesvázaný prefix a duplicitní (URI NS, lokální jméno) → výjimka.
         */
        private fun atributyQ(
            surove: List<Pair<String, String>>,
            pozice: Int,
            uri: (String) -> String?,
        ): List<AtributQ> {
            val out = ArrayList<AtributQ>()
            val klice = HashSet<Pair<String?, String>>()
            for ((an, v) in surove) {
                if (jeDeklaraceNs(an)) continue
                val ap = prefixQName(an)
                val ns = when (ap) {
                    null -> null
                    "xml" -> NS_XML
                    else -> uri(ap) ?: fail("nesvázaný prefix", pozice)
                }
                val local = localName(an)
                if (!klice.add(ns to local)) fail("duplicitní atribut (NS)", pozice)
                out += AtributQ(ap, local, ns, v)
            }
            return out
        }

        /**
         * Deklarace NS z atributů tagu v pořadí. `xmlns:p=""`, deklarace prefixu `xml`/`xmlns` a vazba na URI
         * `xml`/`xmlns` → výjimka (Namespaces in XML 1.0; v profilu kroku 0 nejsou).
         */
        private fun deklaraceNs(surove: List<Pair<String, String>>, pozice: Int): List<DeklaraceNs> {
            val out = ArrayList<DeklaraceNs>()
            for ((an, v) in surove) {
                if (!jeDeklaraceNs(an)) continue
                val p = if (an == "xmlns") "" else an.substring(XMLNS_PREFIX.length)
                val vyhrazene = p == "xml" || p == "xmlns" || v == NS_XML || v == NS_XMLNS
                if (vyhrazene || (p.isNotEmpty() && v.isEmpty())) fail("neplatná deklarace NS", pozice)
                out += DeklaraceNs(p, v)
            }
            return out
        }

        private fun endTag() {
            i += 2 // '</'
            val qName = readName()
            skipWs()
            if (i >= s.length || s[i] != '>') fail("neplatný koncový tag")
            i++
            if (stack.isEmpty()) fail("koncový tag bez počátečního")
            if (qnames[qnames.lastIndex] != qName) fail("nepárový koncový tag")
            stack.removeAt(stack.lastIndex)
            qnames.removeAt(qnames.lastIndex)
        }

        /** QName = Name (':' Name)?, Name = [A-Za-z_][A-Za-z0-9_.-]*, celkem nejvýš [MAX_DELKA_JMENA] znaků. */
        private fun readName(): String {
            val start = i
            if (i >= s.length || !isNameStart(s[i])) fail("neplatné jméno")
            i++
            var dvojtecka = false
            while (i < s.length) {
                val c = s[i]
                if (isNameChar(c)) {
                    i++
                } else if (c == ':' && !dvojtecka) {
                    dvojtecka = true
                    i++
                    if (i >= s.length || !isNameStart(s[i])) fail("neplatné jméno")
                    i++
                } else {
                    break
                }
                if (i - start > MAX_DELKA_JMENA) fail("příliš dlouhé jméno", start)
            }
            return s.substring(start, i)
        }

        /** Přeskočí whitespace; vrací true, pokud nějaký byl. */
        private fun skipWs(): Boolean {
            val start = i
            while (i < s.length && isWs(s[i])) i++
            return i > start
        }

        /**
         * Dekóduje entity v úseku [from, to) vstupu do [sb]. Jméno entity se hledá jen v okně [MAX_DELKA_ENTITY]
         * znaků. Ve věrném režimu u hodnoty atributu ([atribut]) doslovné TAB, LF a CR → mezera (XML 1.0 §3.3.3).
         */
        private fun decode(from: Int, to: Int, sb: StringBuilder, atribut: Boolean = false) {
            val normalizuj = verny && atribut
            var j = from
            while (j < to) {
                val c = s[j]
                j = when {
                    c == '&' -> entita(j, to, sb)

                    normalizuj && isWs(c) -> {
                        sb.append(' ') // TAB, LF (CR po §2.11 nezbývá); mezera zůstane mezerou
                        j + 1
                    }

                    else -> pripojZnak(j, to, sb)
                }
            }
        }

        /** Entita nebo znakový odkaz na pozici [j] (`&`) v úseku do [to]: připojí znak do [sb], vrátí index za `;`. */
        private fun entita(j: Int, to: Int, sb: StringBuilder): Int {
            val maxK = minOf(to - 1, j + 1 + MAX_DELKA_ENTITY)
            var k = j + 1
            while (k <= maxK && s[k] != ';') k++
            if (k > maxK) fail("neukončená nebo příliš dlouhá entita", j)
            when (val name = s.substring(j + 1, k)) {
                "lt" -> sb.append('<')

                "gt" -> sb.append('>')

                "amp" -> sb.append('&')

                "quot" -> sb.append('"')

                "apos" -> sb.append('\'')

                else -> if (name.startsWith("#")) {
                    appendCodePoint(sb, charRef(j + 2, k, j))
                } else {
                    fail("neznámá entita", j)
                }
            }
            return k + 1
        }

        /** Ověří, že úsek [from, to) obsahuje jen XML Char. */
        private fun overZnaky(from: Int, to: Int) {
            var j = from
            while (j < to) j = pripojZnak(j, to, null)
        }

        /**
         * Přímo zapsaný znak na pozici [j]: musí být XML Char (TAB, LF, CR, U+0020–D7FF, U+E000–FFFD,
         * pár surrogátů), jinak výjimka. Připojí ho do [sb] a vrátí index dalšího znaku.
         */
        private fun pripojZnak(j: Int, to: Int, sb: StringBuilder?): Int {
            val c = s[j]
            if (c.isHighSurrogate() && j + 1 < to && s[j + 1].isLowSurrogate()) {
                sb?.append(c)?.append(s[j + 1])
                return j + 2
            }
            if (c.isSurrogate() || !isXmlChar(c.code)) fail("znak mimo XML Char", j)
            sb?.append(c)
            return j + 1
        }

        /** Znakový odkaz `&#[0-9]{1,7};` nebo `&#x[0-9a-fA-F]{1,6};` na XML Char; [from, to) je úsek za `&#`. */
        private fun charRef(from: Int, to: Int, pozice: Int): Int {
            val hex = from < to && s[from] == 'x'
            val start = if (hex) from + 1 else from
            val pocet = to - start
            if (pocet < 1 || pocet > (if (hex) 6 else 7)) fail("neplatný znakový odkaz", pozice)
            var v = 0
            for (k in start until to) {
                val d = digit(s[k], hex)
                if (d < 0) fail("neplatný znakový odkaz", pozice)
                v = v * (if (hex) 16 else 10) + d
            }
            if (!isXmlChar(v)) fail("znakový odkaz mimo XML Char", pozice)
            return v
        }
    }

    private fun digit(c: Char, hex: Boolean): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> if (hex) c - 'a' + 10 else -1
        in 'A'..'F' -> if (hex) c - 'A' + 10 else -1
        else -> -1
    }

    private fun isXmlChar(cp: Int): Boolean = cp == 0x9 || cp == 0xA || cp == 0xD ||
        cp in 0x20..0xD7FF || cp in 0xE000..0xFFFD || cp in 0x10000..0x10FFFF

    private fun isWs(c: Char) = c == ' ' || c == '\t' || c == '\r' || c == '\n'

    private fun isNameStart(c: Char) = c in 'A'..'Z' || c in 'a'..'z' || c == '_'

    private fun isNameChar(c: Char) = isNameStart(c) || c in '0'..'9' || c == '.' || c == '-'

    private fun localName(qName: String): String = qName.substringAfter(':')

    private fun jeDeklaraceNs(qName: String): Boolean = qName == "xmlns" || qName.startsWith(XMLNS_PREFIX)

    /** Prefix QName, null = bez prefixu. */
    private fun prefixQName(qName: String): String? =
        qName.indexOf(':').let { if (it < 0) null else qName.substring(0, it) }

    private fun appendCodePoint(sb: StringBuilder, cp: Int) {
        if (cp < 0x10000) {
            sb.append(cp.toChar())
        } else {
            val v = cp - 0x10000
            sb.append((0xD800 + (v shr 10)).toChar())
            sb.append((0xDC00 + (v and 0x3FF)).toChar())
        }
    }
}
