package cz.ok3nko.eet.xml

import kotlin.random.Random

/**
 * Generátor náhodných well-formed dokumentů v profilu exc-c14n (docs/37 kap. 5) pro vlastnostní testy [ExcC14n]:
 * prefixy (i alias URI), výchozí NS a `xmlns=""`, atributy s NS i bez, bílé znaky ve značkách, obě uvozovky,
 * entity, znakové odkazy (CR, TAB, LF), doslovné CR (normalizace §2.11) a znaky mimo BMP. Bez komentářů, PI,
 * CDATA a `xml:*` – ty lze do hotového modelu vložit přes [NahodneXml.Prvek.vlozka] (test odmítnutí mimo profil).
 * Absolutní URI NS (relativní exc-c14n nedefinuje).
 */
internal class NahodneXml(private val rnd: Random, private val maxPrvku: Int = 12) {

    /** Prvek modelu: [polozky] = (QName, hodnota v uvozovkách vč. uvozovek) – deklarace NS i atributy v pořadí. */
    class Prvek(val qName: String, val polozky: List<Pair<String, String>>, val obsah: List<Any>) {
        /** Volitelná vložka do obsahu (komentář, PI, CDATA) nebo do značky (atribut `xml:*`). */
        var vlozka: String? = null
        var vlozkaDoZnacky: Boolean = false
        var vlozkaPozice: Int = 0
        var samouzavreny: Boolean = false
    }

    private val emoji = "${Char(0xD83D)}${Char(0xDE00)}"
    private val prefixy = listOf("p", "q", "soap", "soapenv", "A", "_x", "p.1")
    private val uri = listOf("urn:a", "urn:b", "urn:a:b", "http://x.cz/n#", "urn:A", "urn:a-")
    private val lokalni = listOf("a", "b", "x", "Id", "B", "_", "a-b", "a.b")
    private val textCasti = listOf(
        "x", "${Char(0x17D)}", " ", "\n", "\t", "\r\n", "\r", "&amp;", "&lt;", ">", "&gt;", "\"", "'", "&#13;",
        "&#9;", "&#10;", "&#xD;&#xA;", emoji, "&#x1F600;", "QUJD&#13;\n", "&quot;", "&apos;",
    )
    private val hodnotaCasti = listOf(
        "x", " ", "\t", "\n", "\r\n", "\r", "&amp;", "&lt;", ">", "&gt;", "&#9;", "&#10;", "&#13;", "&#32;",
        "${Char(0x17E)}", "&#x1F600;", "=", "/", "#", "\"", "'",
    )
    private val bile = listOf(" ", "\n", "\t", "  ", "\r\n", "\r")

    private var pocet = 0

    /** Nový náhodný model dokumentu (kořen). */
    fun model(): Prvek {
        pocet = 0
        return prvek(0, emptyMap())
    }

    /** Text XML z modelu (vložky se vykreslí). */
    fun xml(koren: Prvek): String = StringBuilder().also { vypis(koren, it) }.toString()

    /** Prvky modelu v pořadí dokumentu (pre-order) – odpovídá pořadí prvků věrného stromu. */
    fun prvky(koren: Prvek): List<Prvek> {
        val out = ArrayList<Prvek>()
        val z = ArrayList<Prvek>()
        z.add(koren)
        while (z.isNotEmpty()) {
            val e = z.removeAt(z.lastIndex)
            out += e
            val deti = e.obsah.filterIsInstance<Prvek>()
            for (k in deti.indices.reversed()) z.add(deti[k])
        }
        return out
    }

    private fun hodnota(uvozovka: Char): String {
        val sb = StringBuilder().append(uvozovka)
        repeat(rnd.nextInt(5)) {
            val f = hodnotaCasti.random(rnd)
            sb.append(
                when {
                    f == "\"" && uvozovka == '"' -> "&quot;"
                    f == "'" && uvozovka == '\'' -> "&apos;"
                    else -> f
                },
            )
        }
        return sb.append(uvozovka).toString()
    }

    private fun uvozovka(): Char = if (rnd.nextBoolean()) '"' else '\''

    /** Náhodné deklarace NS do [polozky]; [novy] = rozsah prefix → URI ("" = výchozí, hodnota "" = `xmlns=""`). */
    private fun deklarace(polozky: MutableList<Pair<String, String>>, novy: MutableMap<String, String>) {
        val deklarovane = HashSet<String>()
        repeat(listOf(0, 0, 1, 1, 2, 3).random(rnd)) {
            val p = (prefixy + listOf("", "")).random(rnd)
            if (!deklarovane.add(p)) return@repeat
            val u = if (p.isEmpty() && rnd.nextInt(10) < 3) "" else uri.random(rnd)
            novy[p] = u
            val q = uvozovka()
            polozky += (if (p.isEmpty()) "xmlns" else "xmlns:$p") to "$q$u$q"
        }
    }

    /** Náhodné atributy do [polozky]: bez prefixu nebo se svázaným prefixem, (URI, lokální jméno) jednoznačné. */
    private fun atributy(polozky: MutableList<Pair<String, String>>, novy: Map<String, String>, vazane: List<String>) {
        val klice = HashSet<Pair<String?, String>>()
        repeat(listOf(0, 0, 1, 1, 2, 3).random(rnd)) {
            val loc = lokalni.random(rnd)
            val ap = if (vazane.isNotEmpty() && rnd.nextBoolean()) vazane.random(rnd) else null
            if (!klice.add(ap?.let { novy[it] } to loc)) return@repeat
            polozky += (if (ap != null) "$ap:$loc" else loc) to hodnota(uvozovka())
        }
    }

    private fun prvek(hloubka: Int, rozsah: Map<String, String>): Prvek {
        pocet++
        val polozky = ArrayList<Pair<String, String>>()
        val novy = HashMap(rozsah)
        deklarace(polozky, novy)
        val vazane = novy.keys.filter { it.isNotEmpty() }.sorted()
        val prefix = if (vazane.isNotEmpty() && rnd.nextBoolean()) vazane.random(rnd) else null
        atributy(polozky, novy, vazane)
        polozky.shuffle(rnd)
        val qName = (if (prefix != null) "$prefix:" else "") + lokalni.random(rnd)
        val obsah = ArrayList<Any>()
        repeat(listOf(0, 1, 2, 3, 3, 4).random(rnd)) {
            val sance = if (hloubka < 2) 70 else 45
            if (hloubka < 6 && pocet < maxPrvku && rnd.nextInt(100) < sance) {
                obsah += prvek(hloubka + 1, novy)
            } else {
                obsah += (1..rnd.nextInt(1, 4)).joinToString("") { textCasti.random(rnd) }
            }
        }
        return Prvek(qName, polozky, obsah).also { it.samouzavreny = obsah.isEmpty() && rnd.nextBoolean() }
    }

    private fun vypis(e: Prvek, sb: StringBuilder) {
        sb.append('<').append(e.qName)
        for ((jmeno, hodnota) in e.polozky) sb.append(bile.random(rnd)).append(jmeno).append('=').append(hodnota)
        val vlozka = e.vlozka
        if (vlozka != null && e.vlozkaDoZnacky) sb.append(' ').append(vlozka)
        val vlozkaObsah = if (e.vlozkaDoZnacky) null else vlozka
        if (e.samouzavreny && vlozkaObsah == null) {
            sb.append(listOf("", " ", "\n").random(rnd)).append("/>")
            return
        }
        sb.append('>')
        for ((k, u) in e.obsah.withIndex()) {
            if (vlozkaObsah != null && k == e.vlozkaPozice) sb.append(vlozkaObsah)
            if (u is Prvek) vypis(u, sb) else sb.append(u as String)
        }
        if (vlozkaObsah != null && e.vlozkaPozice >= e.obsah.size) sb.append(vlozkaObsah)
        sb.append("</").append(e.qName).append(listOf("", " ", "\n").random(rnd)).append('>')
    }
}
