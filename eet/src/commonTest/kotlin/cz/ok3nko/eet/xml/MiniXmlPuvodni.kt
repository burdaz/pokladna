// Nálezy detektu u originálu jsou v baseline pod MiniXml.kt; kopie se nemění, proto potlačeno celé.
@file:Suppress("CyclomaticComplexMethod", "LoopWithTooManyJumpStatements", "MaxLineLength")

package cz.ok3nko.eet.xml

// ZMRAZENÁ KOPIE `MiniXml` před věrným režimem (větev feat/eet-overeni-podpisu, b23d3939), jen pro test
// `MiniXmlRezimyTest`: výchozí režim nového `MiniXml` musí dát na stejném vstupu stejný strom i stejnou chybu
// (docs/37 kap. 5.2, PR 1a „bez změny chování“). Mimo přejmenování (`PuvodniPrvek`, `MiniXmlPuvodni`, bez
// vlastní `XmlParseException`) beze změny; neupravovat. Smazat v PR 1b, pokud 1b nemění výchozí režim MiniXml.

/** Prvek dokumentu z [MiniXmlPuvodni] (zmrazená kopie `XmlElement`). */
internal class PuvodniPrvek(
    val localName: String,
    val attributes: Map<String, String>,
    val duplicitniAtributy: Set<String> = emptySet(),
) {
    val children: MutableList<PuvodniPrvek> = mutableListOf()

    private val textBuilder = StringBuilder()
    val text: String get() = textBuilder.toString()
    internal fun appendText(t: CharSequence) {
        textBuilder.append(t)
    }

    fun attr(localName: String): String? = attributes[localName]

    /** Přímé děti s daným lokálním jménem. */
    fun deti(localName: String): List<PuvodniPrvek> = children.filter { it.localName == localName }

    /** Tento prvek a všichni potomci s daným jménem v pořadí dokumentu (bez rekurze). */
    fun descendants(localName: String): List<PuvodniPrvek> {
        val out = mutableListOf<PuvodniPrvek>()
        val stack = ArrayList<PuvodniPrvek>()
        stack.add(this)
        while (stack.isNotEmpty()) {
            val e = stack.removeAt(stack.lastIndex)
            if (e.localName == localName) out += e
            for (k in e.children.indices.reversed()) stack.add(e.children[k])
        }
        return out
    }

    fun first(localName: String): PuvodniPrvek? = descendants(localName).firstOrNull()
}

/**
 * Minimální XML parser pro odpovědi EET (malé, pevně dané dokumenty), odolný proti nepřátelskému
 * vstupu (docs/18, kap. 3.1):
 *  - jeden průchod vstupem, lineární čas, bez regexu a bez rekurze;
 *  - striktní gramatika tagu, koncový tag musí mít stejný QName;
 *  - jen pět předdefinovaných entit a znakové odkazy na XML Char, přímo zapsané znaky v textu,
 *    CDATA a hodnotách atributů také jen XML Char, jinak výjimka;
 *  - limity hloubky, počtu prvků, atributů a délky jmen;
 *  - DOCTYPE/DTD odmítne (XXE); komentáře a instrukce zpracování přeskočí, CDATA jako text.
 */
internal object MiniXmlPuvodni {

    const val MAX_HLOUBKA = 32
    const val MAX_PRVKU = 1000
    const val MAX_ATRIBUTU = 16
    const val MAX_DELKA_JMENA = 64
    const val MAX_DELKA_ENTITY = 10

    fun parse(xml: String): PuvodniPrvek = Parser(xml).parse()

    private class Parser(private val s: String) {
        private var i = 0
        private val stack = ArrayList<PuvodniPrvek>()
        private val qnames = ArrayList<String>()
        private var root: PuvodniPrvek? = null
        private var pocetPrvku = 0

        private fun fail(kategorie: String, pozice: Int = i): Nothing =
            throw XmlParseException("$kategorie (pozice $pozice)")

        fun parse(): PuvodniPrvek {
            // jeden BOM na začátku je v XML povolený (Ktor bodyAsText ho ponechá jako znak)
            if (s.isNotEmpty() && s[0] == '\uFEFF') i = 1
            while (i < s.length) {
                if (s[i] != '<') {
                    text()
                    continue
                }
                when {
                    s.startsWith("<?", i) -> skipPast(i + 2, "?>", "neukončená instrukce zpracování")
                    s.startsWith("<!--", i) -> skipPast(i + 4, "-->", "neukončený komentář")
                    s.startsWith("<![CDATA[", i) -> cdata()
                    s.startsWith("<!", i) -> fail("DTD/DOCTYPE není podporováno")
                    s.startsWith("</", i) -> endTag()
                    else -> startTag()
                }
            }
            if (stack.isNotEmpty()) fail("neukončený prvek")
            return root ?: fail("prázdný dokument")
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
                val sb = StringBuilder(end - i)
                decode(i, end, sb)
                parent.appendText(sb)
            }
            i = end
        }

        private fun cdata() {
            val parent = stack.lastOrNull() ?: fail("text mimo kořenový prvek")
            val end = s.indexOf("]]>", i + 9)
            if (end < 0) fail("neukončená CDATA")
            overZnaky(i + 9, end)
            parent.appendText(s.subSequence(i + 9, end))
            i = end + 3
        }

        private fun startTag() {
            i++ // '<'
            val qName = readName()
            if (stack.isEmpty() && root != null) fail("více kořenových prvků")
            if (++pocetPrvku > MAX_PRVKU) fail("překročen počet prvků")
            if (stack.size + 1 > MAX_HLOUBKA) fail("překročena hloubka zanoření")

            val attrs = LinkedHashMap<String, String>()
            val qnamesAtributu = HashSet<String>()
            val duplicitni = LinkedHashSet<String>()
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
                decode(valStart, valEnd, sb)
                if (an == "xmlns" || an.startsWith("xmlns:")) continue
                val local = localName(an)
                if (local in attrs) duplicitni += local else attrs[local] = sb.toString()
            }

            val element = PuvodniPrvek(localName(qName), attrs, duplicitni)
            val parent = stack.lastOrNull()
            if (parent == null) root = element else parent.children += element
            if (!selfClosing) {
                stack.add(element)
                qnames.add(qName)
            }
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

        /** Dekóduje entity v úseku [from, to) vstupu do [sb]. Jméno entity se hledá jen v okně [MAX_DELKA_ENTITY] znaků. */
        private fun decode(from: Int, to: Int, sb: StringBuilder) {
            var j = from
            while (j < to) {
                val c = s[j]
                if (c != '&') {
                    j = pripojZnak(j, to, sb)
                    continue
                }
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
                j = k + 1
            }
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
