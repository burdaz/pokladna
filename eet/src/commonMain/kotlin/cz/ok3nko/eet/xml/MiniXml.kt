package cz.ok3nko.eet.xml

/**
 * Minimální XML parser pro odpovědi EET (malé, pevně dané dokumenty).
 * Namespace se neřeší – prvky se hledají podle lokálního jména (bez prefixu).
 * Nepodporuje DTD (DOCTYPE odmítne – ochrana proti XXE), CDATA zpracuje jako text.
 */
internal class XmlElement(
    val localName: String,
    val attributes: Map<String, String>,
    val children: MutableList<XmlElement> = mutableListOf(),
) {
    private val textBuilder = StringBuilder()
    val text: String get() = textBuilder.toString()
    internal fun appendText(t: String) { textBuilder.append(t) }

    fun attr(localName: String): String? = attributes[localName]

    fun descendants(localName: String): List<XmlElement> {
        val out = mutableListOf<XmlElement>()
        fun walk(e: XmlElement) {
            for (c in e.children) {
                if (c.localName == localName) out += c
                walk(c)
            }
        }
        if (this.localName == localName) out += this
        walk(this)
        return out
    }

    fun first(localName: String): XmlElement? = descendants(localName).firstOrNull()
}

internal class XmlParseException(message: String) : Exception(message)

internal object MiniXml {

    fun parse(xml: String): XmlElement {
        var i = 0
        val stack = ArrayDeque<XmlElement>()
        var root: XmlElement? = null

        fun fail(msg: String): Nothing = throw XmlParseException("$msg (pozice $i)")

        while (i < xml.length) {
            val c = xml[i]
            if (c != '<') {
                val end = xml.indexOf('<', i).let { if (it < 0) xml.length else it }
                val text = xml.substring(i, end)
                stack.lastOrNull()?.appendText(decodeEntities(text))
                i = end
                continue
            }
            when {
                xml.startsWith("<?", i) -> i = xml.indexOf("?>", i).takeIf { it >= 0 }?.plus(2) ?: fail("Neukončená deklarace")
                xml.startsWith("<!--", i) -> i = xml.indexOf("-->", i).takeIf { it >= 0 }?.plus(3) ?: fail("Neukončený komentář")
                xml.startsWith("<![CDATA[", i) -> {
                    val end = xml.indexOf("]]>", i).takeIf { it >= 0 } ?: fail("Neukončená CDATA")
                    stack.lastOrNull()?.appendText(xml.substring(i + 9, end))
                    i = end + 3
                }
                xml.startsWith("<!", i) -> fail("DTD/DOCTYPE není podporováno")
                xml.startsWith("</", i) -> {
                    val end = xml.indexOf('>', i).takeIf { it >= 0 } ?: fail("Neukončený koncový tag")
                    val name = localName(xml.substring(i + 2, end).trim())
                    val open = stack.removeLastOrNull() ?: fail("Koncový tag bez počátečního")
                    if (open.localName != name) fail("Nepárový tag </$name>, očekáváno </${open.localName}>")
                    i = end + 1
                }
                else -> {
                    val end = findTagEnd(xml, i) ?: fail("Neukončený tag")
                    val selfClosing = xml[end - 1] == '/'
                    val inner = xml.substring(i + 1, if (selfClosing) end - 1 else end)
                    val element = parseStartTag(inner)
                    val parent = stack.lastOrNull()
                    if (parent == null) {
                        if (root != null) fail("Více kořenových elementů")
                        root = element
                    } else {
                        parent.children += element
                    }
                    if (!selfClosing) stack.addLast(element)
                    i = end + 1
                }
            }
        }
        if (stack.isNotEmpty()) throw XmlParseException("Neukončený element <${stack.last().localName}>")
        return root ?: throw XmlParseException("Prázdný dokument")
    }

    /** Index znaku `>` konce tagu, s ohledem na uvozovky v hodnotách atributů. */
    private fun findTagEnd(xml: String, start: Int): Int? {
        var quote: Char? = null
        var j = start + 1
        while (j < xml.length) {
            val ch = xml[j]
            if (quote != null) {
                if (ch == quote) quote = null
            } else if (ch == '"' || ch == '\'') {
                quote = ch
            } else if (ch == '>') {
                return j
            }
            j++
        }
        return null
    }

    private val ATTR = Regex("""([A-Za-z_][\w.\-]*(?::[A-Za-z_][\w.\-]*)?)\s*=\s*("([^"]*)"|'([^']*)')""")

    private fun parseStartTag(inner: String): XmlElement {
        val trimmed = inner.trim()
        val nameEnd = trimmed.indexOfFirst { it.isWhitespace() }.let { if (it < 0) trimmed.length else it }
        val name = localName(trimmed.substring(0, nameEnd))
        val attrs = LinkedHashMap<String, String>()
        ATTR.findAll(trimmed.substring(nameEnd)).forEach { m ->
            val qName = m.groupValues[1]
            if (qName == "xmlns" || qName.startsWith("xmlns:")) return@forEach
            val raw = m.groups[3]?.value ?: m.groups[4]?.value ?: ""
            attrs[localName(qName)] = decodeEntities(raw)
        }
        return XmlElement(name, attrs)
    }

    private fun localName(qName: String): String = qName.substringAfter(':')

    fun decodeEntities(s: String): String {
        if ('&' !in s) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '&') {
                val semi = s.indexOf(';', i)
                if (semi > i) {
                    val ent = s.substring(i + 1, semi)
                    val decoded = when {
                        ent == "lt" -> "<"
                        ent == "gt" -> ">"
                        ent == "amp" -> "&"
                        ent == "quot" -> "\""
                        ent == "apos" -> "'"
                        ent.startsWith("#x") -> ent.substring(2).toIntOrNull(16)?.let { codePointToString(it) }
                        ent.startsWith("#") -> ent.substring(1).toIntOrNull()?.let { codePointToString(it) }
                        else -> null
                    }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun codePointToString(cp: Int): String =
        if (cp < 0x10000) cp.toChar().toString()
        else {
            val v = cp - 0x10000
            charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
        }
}
