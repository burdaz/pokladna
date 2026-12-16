package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.castkaXml
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Neutralizace CSV injection jako vlastnost souboru (docs/35 kap. 7.5, 12; `bz` Z-1): prefixy z kategorií Cf, Cc,
 * Zs, Zl, Zp před znaky vzorce, výsledek proti nezávislé předloze (týž na JVM i iOS), buňky po parsování referenčním
 * parserem RFC 4180 nikdy nezačínají vzorcem (kromě záporných částek z formátovače), bez holých CR/LF a osamocených
 * surogátů; celý roční export s nepřátelskými texty v polích tržby a položek.
 */
class CsvNeutralizaceTest {
    // --- předloha (nezávislá na tabulkách Unicode platformy: členství jen ve výčtech níže) ---

    private val cf = listOf(
        "\u00AD", "\u061C", "\u180E", "\u200B", "\u200C", "\u200D", "\u200E", "\u200F", "\u202A", "\u202B", "\u202C",
        "\u202D", "\u202E", "\u2060", "\u2061", "\u2062", "\u2063", "\u2064", "\u2066", "\u2067", "\u2068", "\u2069",
        "\u206A", "\u206F", "\uFEFF", "\uFFF9", "\uFFFA", "\uFFFB",
        "\uD804\uDCBD", // U+110BD
        "\uD80D\uDC30", // U+13430
        "\uD82F\uDCA0", // U+1BCA0
        "\uD834\uDD73", // U+1D173
        "\uDB40\uDC01", // U+E0001
        "\uDB40\uDC20", // U+E0020
        "\uDB40\uDC7F", // U+E007F
    )
    private val cc = listOf(
        "\u0000", "\u0001", "\t", "\n", "\u000B", "\u000C", "\r", "\u001B", "\u001F", "\u007F", "\u0080", "\u0085",
        "\u009B", "\u009F",
    )
    private val zs = listOf(
        " ", "\u00A0", "\u1680", "\u2000", "\u2001", "\u2002", "\u2003", "\u2004", "\u2005", "\u2006", "\u2007",
        "\u2008", "\u2009", "\u200A", "\u202F", "\u205F", "\u3000",
    )
    private val zlZp = listOf("\u2028", "\u2029")
    private val prefixy = cf + cc + zs + zlZp
    private val vzorce = listOf("=", "+", "-", "@", "\t", "\r", "\n", "\uFF1D", "\uFF0B", "\uFF0D", "\uFF20")
    private val zbytky = listOf("SUM(A1)", "1+1", "cmd|' /C calc'!A0", "", "\"x\"")

    /** Očekávaný výsledek kap. 7.5 ze vstupu složeného z tokenů výčtů (prefixy, znak vzorce, zbytek). */
    private fun predloha(tokeny: List<String>, zbytek: String): String {
        val telo = tokeny.joinToString("") { t ->
            when (t) {
                in cf -> ""
                in cc, in zlZp -> " "
                else -> t
            }
        } + zbytek
        val prvni = telo.firstOrNull { it.toString() !in zs }
        return if (prvni != null && prvni in "=+-@\uFF1D\uFF0B\uFF0D\uFF20") "'$telo" else telo
    }

    // --- kontrola buňky (konzervativní: přeskočí i Cf, Cc, Zl, Zp a známé Cf mimo BMP) ---

    /** Číselné pole z formátovače (`Csv.castka`, `Csv.cislo`): záporné hodnoty se neneutralizují. */
    private val cislo = Regex("-?[0-9]+(,[0-9]{2})?")

    private fun cfMimoBmp(cp: Int) = cp == 0x110BD || cp == 0x110CD || cp in 0x13430..0x1343F ||
        cp in 0x1BCA0..0x1BCA3 || cp in 0x1D173..0x1D17A || cp == 0xE0001 || cp in 0xE0020..0xE007F

    private fun neviditelny(c: Char) = c.isWhitespace() || c.category in setOf(
        CharCategory.SPACE_SEPARATOR,
        CharCategory.FORMAT,
        CharCategory.CONTROL,
        CharCategory.LINE_SEPARATOR,
        CharCategory.PARAGRAPH_SEPARATOR,
    )

    /** První viditelný znak buňky (surogátový pár jako jeden kódový bod); `null` = jen neviditelné znaky. */
    @Suppress("ReturnCount") // průchod se dvěma druhy znaků
    private fun prvniViditelny(s: String): Int? {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) {
                val cp = 0x10000 + ((c.code - 0xD800) shl 10) + (s[i + 1].code - 0xDC00)
                if (!cfMimoBmp(cp)) return cp
                i += 2
            } else {
                if (!neviditelny(c)) return c.code
                i++
            }
        }
        return null
    }

    /** Kódy znaků vstupu do zprávy selhání (neviditelné znaky). */
    private fun kody(s: String) = "vstup " + s.map { it.code }

    /** Buňka by se v tabulkovém procesoru vyhodnotila jako vzorec. */
    @Suppress("ReturnCount") // strážní podmínky
    private fun jeVzorec(bunka: String): Boolean {
        if (bunka.startsWith("'") || cislo.matches(bunka)) return false
        val p = prvniViditelny(bunka) ?: return false
        return p in "=+-@\t\r\n\uFF1D\uFF0B\uFF0D\uFF20".map { it.code }
    }

    private fun overBunku(bunka: String, kontext: String) {
        assertFalse(jeVzorec(bunka), "vzorec v buňce $kontext: ${bunka.map { it.code }}")
        assertFalse(bunka.any { it == '\r' || it == '\n' }, "CR/LF v buňce $kontext")
        bunka.forEachIndexed { i, c ->
            if (c.isHighSurrogate()) assertTrue(i + 1 < bunka.length && bunka[i + 1].isLowSurrogate(), kontext)
            if (c.isLowSurrogate()) assertTrue(i > 0 && bunka[i - 1].isHighSurrogate(), kontext)
        }
    }

    /** Soubor z řádků (hodnota v textovém poli + záporná částka), naparsovaný referenčním parserem a ověřený. */
    private fun overSouborem(hodnoty: List<String>) {
        val sb = StringBuilder(Sloupec.hlavicka())
        hodnoty.forEach { h ->
            sb.append(
                RadekCsv("CISLO").also {
                    it[Sloupec.POLOZKY] = Csv.text(h)
                    it[Sloupec.ID_POKL] = Csv.text(h)
                    it[Sloupec.CELK_TRZBA_KC] = Csv.castka(-2_400)
                    it[Sloupec.INFO] = Csv.text("x;$h")
                }.serializuj(),
            )
        }
        val bajty = Csv.BOM + sb.toString().encodeToByteArray()
        assertContentEquals(bajty, bajty.decodeToString().encodeToByteArray(), "soubor není platné UTF-8")
        val tab = parsujCsv(bajty)
        assertEquals(hodnoty.size, tab.radky.size)
        tab.radky.forEachIndexed { i, r ->
            r.forEach { (sloupec, bunka) -> if (bunka != null) overBunku(bunka, "$sloupec řádku $i") }
            assertEquals("-24,00", r["celk_trzba_kc"])
            assertEquals(Csv.neutralizuj(hodnoty[i]), r["polozky"])
        }
    }

    @Test
    fun jedenPrefixPredZnakemVzorceOdpovidaPredloze() {
        val hodnoty = mutableListOf<String>()
        for (p in prefixy) {
            for (v in vzorce) {
                for (z in zbytky) {
                    val vstup = p + v + z
                    assertEquals(predloha(listOf(p, v), z), Csv.neutralizuj(vstup), kody(vstup))
                    hodnoty += vstup
                }
            }
        }
        overSouborem(hodnoty)
    }

    @Test
    fun dvojicePrefixuPredZnakemVzorceOdpovidajiPredloze() {
        for (a in prefixy) {
            for (b in prefixy) {
                for (v in vzorce) {
                    val vstup = a + b + v + "1"
                    assertEquals(predloha(listOf(a, b, v), "1"), Csv.neutralizuj(vstup), kody(vstup))
                }
            }
        }
    }

    @Test
    fun nahodnePosloupnostiPrefixuVzorcuATextuVSouboru() {
        val rnd = Random(20_261_216)
        val vse =
            prefixy + vzorce + listOf("a", "1", ";", "\"", "'", "|", "\\", "é", "\uD83D\uDE00", "\uD800", "\uDC00")
        val hodnoty = List(4_000) {
            List(rnd.nextInt(0, 7)) { vse[rnd.nextInt(vse.size)] }.joinToString("")
        }
        hodnoty.forEach { h ->
            val v = Csv.neutralizuj(h)
            assertEquals(v, Csv.neutralizuj(v), "idempotence ${h.map { it.code }}")
            overBunku(v, h.map { it.code }.toString())
        }
        overSouborem(hodnoty)
    }

    @Test
    fun kazdyZnakBmpPredVzorcemNeutralizovan() {
        for (k in 0..0xFFFF) {
            val c = k.toChar()
            if (c.isSurrogate()) continue
            for (v in listOf("=", "-", "\uFF0B", "@")) {
                val n = Csv.neutralizuj("$c${v}1")
                overBunku(n, "U+${k.toString(16)} $v")
                assertFalse(n.any { it.isISOControl() || it.category == CharCategory.FORMAT }, "U+${k.toString(16)}")
                assertFalse(n.any { it == '\u2028' || it == '\u2029' }, "U+${k.toString(16)}")
            }
        }
    }

    @Test
    fun osamoceneSurogatyNahraziU_FFFDIVZakodovanemSouboru() {
        val vstupy = listOf("\uD800", "\uDFFF", "a\uDBFF", "\uDC00b", "\uD83D\uD83D=1", "=\uDE00", "\uDC00\uD800")
        for (s in vstupy) {
            val pole = Csv.text(s)
            assertTrue(pole.contains('\uFFFD'), s.map { it.code }.toString())
            val bajty = pole.encodeToByteArray()
            assertEquals(pole, bajty.decodeToString()) // žádný osamocený surogát: kódování je bezeztrátové
            val r = bajty.toList().windowed(3).count { it == listOf(0xEF.toByte(), 0xBF.toByte(), 0xBD.toByte()) }
            assertEquals(pole.count { it == '\uFFFD' }, r)
        }
        assertEquals("\"'=\uFFFD\"", Csv.text("=\uDE00")) // apostrof podle prvního znaku, surogát nahrazen
        assertEquals("\"\uFFFD\uFFFD=1\"", Csv.text("\uD83D\uD83D=1")) // U+FFFD není bílý znak: bez apostrofu
    }

    @Test
    fun celyRocniExportSNepratelskymiTextyNemaVzorec() = sCore { adresar ->
        val nazvy = listOf(
            "=1+1", "\u200B=HYPERLINK(\"http://x\")", "\u00A0-2", "\u0085@SUM(1)", "\uFF1Dcmd", "\u2028+1", "\t=1",
            "\uFEFF\u202E=x", "|=a", "\\=b", "\uDB40\uDC01=c", "\uD83D\uDE00=d", "Káva",
        )
        pripravDb(adresar) { t ->
            t.pokladna()
            // tržba s identifikací, která by byla vzorcem (schéma hlídá jen shodu s Daty)
            val porad = t.cisloV(STARSI, T1)
            val data = EetXml.dataElement(
                mapOf(
                    "eic_popl" to "+CZ1",
                    "id_jednotky" to "1",
                    "id_pokl" to "-ABC",
                    "porad_cis" to porad,
                    "dat_trzby" to EetFormat.dateTime(T1),
                    "celk_trzba" to castkaXml(10_000),
                ),
            )
            t.vloz(
                "trzba",
                t.trzbaRadek(porad) + ("dat_trzby" to "$T1") + ("eic_popl" to lit("+CZ1")) +
                    ("id_pokl" to lit("-ABC")) + ("data_xml" to lit(data)),
            )
            val id = t.maxId("trzba")
            nazvy.forEachIndexed { i, n -> t.db.polozkaQueries.vlozit(id, i + 1L, n, -1000, -500, 500, null) }
            t.potvrd(id, odchylkaCasuS = -7) // záporná odchylka: číselné pole bez apostrofu
            // přijetí FS před časem tržby (hodiny napřed): záporné prijeti_po_s
            val druha = t.trzbaV(t.cisloV(STARSI, T3), T3)
            val p = t.pokus(druha)
            val pok = t.pokProstredi(t.uuid(p))
            t.ukonci(p, StavPokusu.PRIJATO, pok = pok, datPrij = T3 - 10)
            t.db.trzbaQueries.potvrdit(pok, T3 - 10, druha)
            t.audit(TypUdalosti.ZMENA_POKLADNY, "konce;rady=$porad", T2)
        }
        val c = Otevirac(adresar).ok()
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(STARSI)).hodnota
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(e.id, cil))
        val bajty = cil.bajty
        assertContentEquals(bajty, bajty.decodeToString().encodeToByteArray())
        val tab = parsujCsv(bajty)
        tab.radky.forEachIndexed { i, r -> r.forEach { (s, b) -> if (b != null) overBunku(b, "$s řádku $i") } }
        val cisla = tab.typ("CISLO")
        assertEquals(listOf("-7", null), cisla.map { it["odchylka_casu_s"] })
        assertEquals("-10", cisla[1]["prijeti_po_s"])
        val r = cisla.first()
        assertEquals("'+CZ1", r["eic_popl"])
        assertEquals("'-ABC", r["id_pokl"])
        assertTrue(r["polozky"]!!.startsWith("'=1+1 -1 × -5,00 = 5,00 | "), r["polozky"])
        // platný pár mimo BMP zůstane, Cf mimo BMP (U+E0001) zmizí
        assertTrue(r["polozky"]!!.contains(" | \uD83D\uDE00=d -1 × "), r["polozky"])
        assertTrue(r["polozky"]!!.contains(" | =c -1 × "), r["polozky"])
        // kontrolní a Cf znaky z názvů v souboru nejsou
        val text = bajty.decodeToString()
        assertFalse(text.any { it == '\u200B' || it == '\u202E' || it == '\u0085' || it == '\u2028' || it == '\t' })
        assertEquals(1, text.count { it == '\uFEFF' }) // jen BOM na začátku
    }
}
