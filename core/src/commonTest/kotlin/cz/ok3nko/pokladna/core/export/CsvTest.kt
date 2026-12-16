package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.format.PragueTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Formátovače a neutralizace CSV (docs/35 kap. 7.2, 7.5, 12): pořadí kroků, Unicode, částky, časy, formát souboru. */
class CsvTest {
    private fun n(s: String) = Csv.neutralizuj(s)

    @Test
    fun bezNebezpecnehoPrvnihoZnakuBezZmeny() {
        assertEquals("Káva 2 ks", n("Káva 2 ks"))
        assertEquals("  mezery", n("  mezery"))
        assertEquals("a=b+c-d@e", n("a=b+c-d@e"))
        assertEquals("", n(""))
    }

    @Test
    fun nebezpecnyPrvniZnakDostaneApostrof() {
        for (z in listOf("=", "+", "-", "@")) assertEquals("'${z}1", n("${z}1"))
        assertEquals("'＝1", n("＝1"))
        assertEquals("'＋1", n("＋1"))
        assertEquals("'－1", n("－1"))
        assertEquals("'＠1", n("＠1"))
    }

    @Test
    fun uvodniBileZnakyVcetneZsSeVynechajiAApostrofJeNaZacatku() {
        assertEquals("'  =1+1", n("  =1+1"))
        assertEquals("' =cmd", n(" =cmd")) // NBSP (Zs)
        assertEquals("'　@x", n("　@x")) // ideografická mezera (Zs)
        assertEquals("' -1", n(" -1")) // em space (Zs)
    }

    @Test
    fun formatovaKategorieSeRusiPredKontrolouPrvnihoZnaku() {
        // ZWSP, BOM, bidi: bez kroku 3 by `=` nebyl první znak a vzorec by prošel
        assertEquals("'=1", n("​=1"))
        assertEquals("'=1", n("﻿=1"))
        assertEquals("'=1", n("‮=1"))
        assertEquals("'=1", n("⁠‍=1"))
        assertEquals("' =1", n(" ​=1")) // mezera zůstane, ZWSP pryč
        assertEquals("ab", n("a​b"))
    }

    @Test
    fun formatMimoBmpSeRusi() {
        assertEquals("'=x", n("󠀁=x")) // U+E0001 LANGUAGE TAG
        assertEquals("'=x", n("󠁁=x")) // U+E0041 tag A
        assertEquals("'=x", n("𝅳=x")) // U+1D173 MUSICAL SYMBOL BEGIN BEAM
    }

    @Test
    fun ridiciZnakyAC1AUnicodeOddelovaceNahradiMezera() {
        assertEquals("' =x", n("\u0085=x")) // NEL (C1)
        assertEquals("' @x", n(" @x")) // Zl
        assertEquals("' +x", n(" +x")) // Zp
        assertEquals("' =x", n("\t=x")) // TAB je řídicí znak → mezera (nikdy první znak)
        assertEquals("'  -x", n("\r\n-x")) // CR i LF → mezery
        assertEquals("a b", n("a\u0007b"))
        assertEquals("a b c", n("a\u009Fb\u0001c")) // C1 i C0
        assertTrue(n("x\u0000y\u001Fz\u007F").none { it.isISOControl() })
    }

    @Test
    fun osamoceneSurogatyNahradiU_FFFD() {
        assertEquals("a�b", n("a\uD800b"))
        assertEquals("a�b", n("a\uDC00b"))
        assertEquals("�", n("\uD800"))
        assertEquals("�", n("\uDBFF")) // vysoký na konci
        assertEquals("��", n("\uDC00\uD800")) // nízký před vysokým není pár
        assertEquals("a😀b", n("a😀b")) // platný pár zůstane
        assertEquals("�😀", n("\uD800😀"))
    }

    @Test
    fun pospojeneKrokyVPresnemPoradi() {
        // surogát → U+FFFD (není bílý znak), proto první znak U+FFFD, žádný apostrof
        assertEquals("�=1", n("\uD800=1"))
        // řídicí znak → mezera, Cf pryč, pak `=` je první nebílý znak
        assertEquals("' =1", n("\u0001​=1"))
    }

    @Test
    fun textVUvozovkachSeZdvojenimAZachovanymNull() {
        assertEquals("\"a\"\"b\"", Csv.text("a\"b"))
        assertEquals("\"'=1\"", Csv.text("=1"))
        assertEquals("\"\"", Csv.text(""))
        assertEquals("", Csv.text(null))
        assertEquals("\"a;b\"", Csv.text("a;b"))
    }

    @Test
    fun uvozovkaJeAzPoNeutralizaci() {
        // `"=1` : první znak je uvozovka, ne `=` – neutralizace běží před uvozovkami, vzorec se nevytvoří
        assertEquals("\"\"\"=1\"", Csv.text("\"=1"))
    }

    @Test
    fun neutralizaceJeIdempotentniABezNebezpecnychZnaku() {
        val pool = listOf(
            '=', '+', '-', '@', ' ', '\t', '\r', '\n', 'a', 'Z', '1', ';', '"', '\'', '|', '\\', ' ', '​',
            '﻿', '\u0085', ' ', ' ', '\u0000', '\u001F', '＝', '＋', '－', '＠',
            '\uD800', '\uDC00', '\uD83D', '\uDE00', '　', '‮', '­', 'é',
        )
        val rnd = Random(20_261_216)
        repeat(3000) {
            val s = CharArray(rnd.nextInt(0, 8)) { pool[rnd.nextInt(pool.size)] }.concatToString()
            val v = n(s)
            assertEquals(v, n(v), "není idempotentní pro ${s.map { it.code }}")
            assertTrue(v.none { it.isISOControl() || it.category == CharCategory.FORMAT }, "řídicí nebo Cf znak")
            assertTrue(v.none { it == ' ' || it == ' ' }, "oddělovač řádků")
            val prvni = v.firstOrNull { !(it.isWhitespace() || it.category == CharCategory.SPACE_SEPARATOR) }
            assertTrue(prvni == null || prvni !in "=+-@\t\r\n＝＋－＠" || v.startsWith("'"), "první znak ${prvni?.code}")
        }
    }

    @Test
    fun castkyMajiTvarZnamenkoCeleCarkaDveDesetinna() {
        val re = Regex("-?[0-9]+,[0-9]{2}")
        assertEquals("0,00", Csv.castka(0))
        assertEquals("0,05", Csv.castka(5))
        assertEquals("-0,05", Csv.castka(-5))
        assertEquals("1234,56", Csv.castka(123_456))
        assertEquals("-24,00", Csv.castka(-2_400))
        assertEquals("99999999,99", Csv.castka(9_999_999_999))
        assertEquals("", Csv.castka(null))
        listOf(0L, 1L, 99L, 100L, -1L, -100L, 9_999_999_999L, -9_999_999_999L).forEach {
            assertTrue(re.matches(Csv.castka(it)), Csv.castka(it))
        }
    }

    @Test
    fun casIsoSOffsetemPrahyOdlisiDvaOffsetyPriPrechodu() {
        // 31. 10. 2027: konec letního času v 01:00 UTC; 02:30 místního času nastane dvakrát (dva různé offsety)
        val pulnoc = 1_798_761_600L + 303 * 86_400L // 2027-10-31 00:00 UTC
        assertEquals("2027-10-31T02:30:00+02:00", Csv.cas(pulnoc + 1_800))
        assertEquals("2027-10-31T02:30:00+01:00", Csv.cas(pulnoc + 5_400))
        assertEquals("2027-01-02T09:14:03+01:00", Csv.cas(1_798_761_600L + 86_400 + 8 * 3_600 + 14 * 60 + 3))
        assertEquals("", Csv.cas(null))
        val re = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}[+-][0-9]{2}:[0-9]{2}")
        assertTrue(re.matches(Csv.cas(1_800_000_000L)))
    }

    @Test
    fun zacatekRokuJeNovorocniPulnocVPraze() {
        assertEquals(1_798_761_600L - 3_600, ExportDb.zacatekRoku(2027))
        for (rok in 2026..2100) {
            val t = ExportDb.zacatekRoku(rok)
            assertEquals("$rok-01-01T00:00:00+01:00", PragueTime.format(t), "rok $rok")
            assertEquals(rok - 1, PragueTime.rok(t - 1))
            assertEquals(rok, PragueTime.rok(t))
        }
    }

    @Test
    fun sloupcuJe47APrvniJeTypRadkuAPosledniInfo() {
        assertEquals(47, Sloupec.entries.size)
        assertEquals("typ_radku", Sloupec.entries.first().nazev)
        assertEquals("info", Sloupec.entries.last().nazev)
        assertEquals(Sloupec.entries.size, Sloupec.entries.map { it.nazev }.toSet().size)
        assertTrue(Sloupec.entries.all { Regex("[a-z][a-z0-9_]*").matches(it.nazev) })
        assertTrue(Sloupec.hlavicka().endsWith("\r\n"))
        assertEquals(46, Sloupec.hlavicka().count { it == ';' })
    }

    @Test
    fun radekMaVzdy47PoliACrlf() {
        val r = RadekCsv("CISLO")
        r[Sloupec.PORAD_CIS] = Csv.text("2600000001")
        r[Sloupec.INFO] = Csv.text("x")
        val s = r.serializuj()
        assertTrue(s.endsWith("\r\n"))
        assertEquals(46, s.count { it == ';' })
        assertTrue(s.startsWith("\"CISLO\";\"2600000001\";"))
    }

    @Test
    fun polozkyEscapujiPipeAZpetneLomitko() {
        assertEquals("a\\|b\\\\c", ExportGenerator.escapuj("a|b\\c"))
        assertEquals("\\\\\\|", ExportGenerator.escapuj("\\|"))
        assertEquals("1", ExportGenerator.mnozstvi(1000))
        assertEquals("1,5", ExportGenerator.mnozstvi(1500))
        assertEquals("0,25", ExportGenerator.mnozstvi(250))
        assertEquals("0,001", ExportGenerator.mnozstvi(1))
        assertEquals("-2", ExportGenerator.mnozstvi(-2000))
    }

    @Test
    fun atributDatTrzbyZUlozenychDat() {
        val x = "<v4:Data celk_trzba=\"1.00\" dat_trzby=\"2027-01-02T09:14:03+01:00\" id_pokl=\"p\"/>"
        assertEquals("2027-01-02T09:14:03+01:00", ExportGenerator.atributDatTrzby(x))
        assertNull(ExportGenerator.atributDatTrzby("<v4:Data celk_trzba=\"1.00\"/>"))
        assertNull(ExportGenerator.atributDatTrzby(x + x)) // dvakrát = nejednoznačné
        assertNull(ExportGenerator.atributDatTrzby(null))
        assertNull(ExportGenerator.atributDatTrzby("<v4:Data dat_trzby=\"neuzavrene"))
    }

    @Test
    fun transactionIdJenTisknutelneAsciiBezMezery() {
        val re = ExportGenerator.TRANSACTION_ID
        assertTrue(re.matches("abc-123_X"))
        assertFalse(re.matches("a b"))
        assertFalse(re.matches("é"))
        assertFalse(re.matches("a\u0000"))
        assertFalse(re.matches(""))
        assertFalse(re.matches("x".repeat(65)))
    }

    @Test
    fun bajtovyBuferHlidaLimit() {
        val b = BajtovyBufer(10)
        assertTrue(b.pridej("12345"))
        assertTrue(b.pridej("67890"))
        assertFalse(b.pridej("x"))
        assertEquals(10, b.delka)
        assertEquals("1234567890", b.bajty().decodeToString())
    }
}
