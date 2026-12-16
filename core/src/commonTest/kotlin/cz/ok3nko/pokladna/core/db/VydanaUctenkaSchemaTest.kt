package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import kotlin.test.Test
import kotlin.test.assertEquals

/** `vydana_uctenka` (docs/35 kap. 3.4, docs/34 kap. 9.2). Základ (happy path + odmítnutí na trigger); zbytek tester. */
class VydanaUctenkaSchemaTest {

    private val chk = "CHECK constraint failed"
    private val tab = "vydana_uctenka"

    private fun TestDb.radek(trzbaId: Long, poradi: Long, kanal: String = "PDF", popis: String? = null) = mapOf(
        "trzba_id" to "$trzbaId",
        "poradi" to "$poradi",
        "kanal" to lit(kanal),
        "cas" to "$cas",
        "popis_sortimentu" to lit(popis),
    )

    @Test
    fun poradiAKanaly() = sDb { t ->
        val tr = t.trzba()
        t.polozka(tr)
        t.db.vydanaUctenkaQueries.vlozit(tr, 1, KanalUctenky.DISPLEJ, t.cas, null)
        for ((i, k) in listOf("PDF", "TISK", "EMAIL").withIndex()) t.vloz(tab, t.radek(tr, i + 2L, k))
        // mezera, opakování a NULL v pořadí
        t.odmitneSql("poradi vydani neni souvisle", t.insert(tab, t.radek(tr, 6)), tab)
        t.odmitneSql("poradi vydani neni souvisle", t.insert(tab, t.radek(tr, 4)), tab)
        t.odmitneSql("poradi vydani neni souvisle", t.insert(tab, t.radek(tr, 1) + ("poradi" to "NULL")), tab)
        // jiná tržba má vlastní pořadí od 1
        val tr2 = t.trzba()
        t.polozka(tr2)
        t.odmitneSql("poradi vydani neni souvisle", t.insert(tab, t.radek(tr2, 2)), tab)
        t.vloz(tab, t.radek(tr2, 1))
        assertEquals(
            listOf("$tr|1|DISPLEJ", "$tr|2|PDF", "$tr|3|TISK", "$tr|4|EMAIL", "$tr2|1|PDF"),
            t.d.radky("SELECT trzba_id, poradi, kanal FROM vydana_uctenka ORDER BY id", 3),
        )
    }

    @Test
    fun check() = sDb { t ->
        val tr = t.trzba()
        val nul = "'a' || char(0) || 'b'"
        t.odmitneSql(chk, t.insert(tab, t.radek(tr, 1, kanal = "SMS", popis = "Káva")), tab)
        t.odmitneSql(chk, t.insert(tab, t.radek(tr, 1, popis = "")), tab)
        t.odmitneSql(chk, t.insert(tab, t.radek(tr, 1, popis = "p".repeat(101))), tab)
        t.odmitneSql(chk, t.insert(tab, t.radek(tr, 1) + ("popis_sortimentu" to nul)), tab)
        t.odmitneSql("FOREIGN KEY constraint failed", t.insert(tab, t.radek(9999, 1, popis = "Káva")), tab)
        t.vloz(tab, t.radek(tr, 1, popis = "p".repeat(100)))
        assertEquals(1L, t.pocet(tab))
    }

    /** Popis sortimentu jen u prvního vydání; u tržby bez položek je tam povinný. */
    @Test
    fun popisSortimentu() = sDb { t ->
        val bez = t.trzba()
        t.odmitneSql("trzba bez polozek vyzaduje popis sortimentu", t.insert(tab, t.radek(bez, 1)), tab)
        t.vloz(tab, t.radek(bez, 1, popis = "Občerstvení"))
        t.odmitneSql("popis sortimentu jen u prvniho vydani", t.insert(tab, t.radek(bez, 2, popis = "Jiné")), tab)
        t.vloz(tab, t.radek(bez, 2))
        // s položkami popis nepovinný
        val sPolozkou = t.trzba()
        t.polozka(sPolozkou)
        t.vloz(tab, t.radek(sPolozkou, 1))
        assertEquals(
            listOf("Občerstvení", "∅", "∅"),
            t.d.radky("SELECT popis_sortimentu FROM vydana_uctenka ORDER BY id", 1),
        )
    }

    @Test
    fun nemennaANesmazatelna() = sDb { t ->
        val tr = t.trzba()
        t.vloz(tab, t.radek(tr, 1, popis = "Káva"))
        for (s in listOf("trzba_id", "poradi", "kanal", "cas", "popis_sortimentu", "id", "rowid")) {
            t.odmitneSql("vydana uctenka je nemenna", "UPDATE vydana_uctenka SET $s = $s", tab)
        }
        t.odmitneSql("vydanou uctenku nelze smazat", "DELETE FROM vydana_uctenka", tab)
    }

    /** Smazání jen kaskádou se smazáním tržby (stráž mazání tržby zde vypnutá, roční mazání je PR D). */
    @Test
    fun kaskadaSeSmazanimTrzby() = sDb { t ->
        val tr = t.trzba()
        val jina = t.trzba()
        t.vloz(tab, t.radek(tr, 1, popis = "Káva"))
        t.vloz(tab, t.radek(jina, 1, popis = "Čaj"))
        t.sql("DROP TRIGGER trzba_nemazat")
        t.sql("DELETE FROM trzba WHERE id = $tr")
        assertEquals(listOf("$jina"), t.d.radky("SELECT trzba_id FROM vydana_uctenka", 1))
    }

    /** Pořadí 0, záporné a neceločíselné odmítne stráž souvislosti; CHECK 1–9999 platí i bez ní (2. vrstva). */
    @Test
    fun poradiHranice() = sDb { t ->
        val tr = t.trzba()
        t.polozka(tr)
        val souvisle = "poradi vydani neni souvisle"
        for (p in listOf("0", "-1", "1.5", "'1x'")) {
            t.odmitneSql(souvisle, t.insert(tab, t.radek(tr, 1) + ("poradi" to p)), tab)
        }
        t.sql("DROP TRIGGER vydana_uctenka_poradi")
        for (p in listOf("0", "-1", "10000")) t.odmitneSql(chk, t.insert(tab, t.radek(tr, 1) + ("poradi" to p)), tab)
        t.vloz(tab, t.radek(tr, 9999))
        assertEquals(listOf("9999"), t.d.radky("SELECT poradi FROM vydana_uctenka", 1))
    }

    /**
     * Popis: povinný u prvního vydání tržby bez položek (i storna) bez ohledu na položky jiné tržby; u dalších vydání
     * zakázaný i u tržby s položkami; délka 1–100 znaků (ne bajtů), bez NUL kdekoli.
     */
    @Test
    fun popisPravidla() = sDb { t ->
        val sPolozkou = t.trzba()
        t.polozka(sPolozkou)
        val bez = t.trzba()
        t.potvrd(sPolozkou)
        val storno = t.storno(sPolozkou, -10_000)
        val povinny = "trzba bez polozek vyzaduje popis sortimentu"
        for (tr in listOf(bez, storno)) {
            for (k in listOf("DISPLEJ", "PDF", "TISK", "EMAIL")) {
                t.odmitneSql(povinny, t.insert(tab, t.radek(tr, 1, kanal = k)), tab)
            }
        }
        t.vloz(tab, t.radek(sPolozkou, 1))
        t.odmitneSql("popis sortimentu jen u prvniho vydani", t.insert(tab, t.radek(sPolozkou, 2, popis = "Káva")), tab)
        // NUL na začátku, uprostřed i na konci; délka ve znacích (ž = 2 bajty)
        for (p in listOf("char(0) || 'Káva'", "'Ká' || char(0) || 'va'", "'Káva' || char(0)", "char(0)")) {
            t.odmitneSql(chk, t.insert(tab, t.radek(bez, 1) + ("popis_sortimentu" to p)), tab)
        }
        t.odmitneSql(chk, t.insert(tab, t.radek(bez, 1, popis = "ž".repeat(101))), tab)
        t.vloz(tab, t.radek(bez, 1, popis = "ž".repeat(100)))
        t.vloz(tab, t.radek(storno, 1, popis = "K"))
        assertEquals(
            listOf("$sPolozkou|1|∅", "$bez|1|100", "$storno|1|1"),
            t.d.radky("SELECT trzba_id, poradi, length(popis_sortimentu) FROM vydana_uctenka ORDER BY id", 3),
        )
    }

    /** Kanál jen přesně z výčtu (velikost písmen, mezera, prázdný, NUL); NULL ne (NOT NULL). */
    @Test
    fun kanalMimoVycet() = sDb { t ->
        val tr = t.trzba()
        t.polozka(tr)
        for (k in listOf("'pdf'", "'Pdf'", "'PDF '", "' PDF'", "''", "'SMS'", "'KOPIE'", "'PDF' || char(0)")) {
            t.odmitneSql(chk, t.insert(tab, t.radek(tr, 1) + ("kanal" to k)), tab)
        }
        t.odmitneSql("NOT NULL", t.insert(tab, t.radek(tr, 1) + ("kanal" to "NULL")), tab)
        t.odmitneSql("NOT NULL", t.insert(tab, t.radek(tr, 1) + ("cas" to "NULL")), tab)
        t.selze(t.insert(tab, t.radek(tr, 1, popis = "Káva") + ("trzba_id" to "NULL")), tab)
        assertEquals(0L, t.pocet(tab))
    }

    /** UPDATE zakázán i s konfliktní klauzulí (OR REPLACE / IGNORE / FAIL / ROLLBACK), i bez změny hodnoty. */
    @Test
    fun updateSKonfliktniKlauzuli() = sDb { t ->
        val tr = t.trzba()
        t.polozka(tr)
        t.vloz(tab, t.radek(tr, 1))
        t.vloz(tab, t.radek(tr, 2))
        for (pr in listOf("UPDATE OR REPLACE", "UPDATE OR IGNORE", "UPDATE OR FAIL", "UPDATE OR ROLLBACK")) {
            t.odmitneSql("vydana uctenka je nemenna", "$pr vydana_uctenka SET poradi = 1 WHERE poradi = 2", tab)
            t.odmitneSql("vydana uctenka je nemenna", "$pr vydana_uctenka SET rowid = 1 WHERE poradi = 2", tab)
            t.odmitneSql("vydana uctenka je nemenna", "$pr vydana_uctenka SET kanal = kanal", tab)
        }
        assertEquals(listOf("1|PDF", "2|PDF"), t.d.radky("SELECT poradi, kanal FROM vydana_uctenka ORDER BY id", 2))
    }

    /**
     * Mazání: přímé odmítnuto vždy; kaskádu se smazáním tržby nad DB vyvolat nejde – `trzba_nemazat` (D1) smazání
     * tržby odmítne celé, vydání zůstanou (kaskádu kryje roční mazání, PR D).
     */
    @Test
    fun mazaniJenKaskadouANadDbVubec() = sDb { t ->
        val tr = t.trzba()
        t.polozka(tr)
        t.vloz(tab, t.radek(tr, 1))
        t.vloz(tab, t.radek(tr, 2, kanal = "TISK"))
        for (kde in listOf("id = 1", "trzba_id = $tr", "poradi = 2", "1 = 1")) {
            t.odmitneSql("vydanou uctenku nelze smazat", "DELETE FROM vydana_uctenka WHERE $kde", tab)
        }
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = $tr", tab, "trzba", "polozka")
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba", tab, "trzba", "polozka")
        assertEquals(2L, t.pocet(tab, "trzba_id = $tr"))
    }

    /**
     * REPLACE (recursive_triggers): kolize na id s platným dalším pořadím → stráž mazání; kolize na UNIQUE (trzba_id,
     * poradi) zastaví už stráž souvislosti (i u OR IGNORE), bez ní (druhá vrstva) stráž mazání.
     */
    @Test
    fun replace() = sDb { t ->
        val tr = t.trzba()
        t.polozka(tr)
        t.vloz(tab, t.radek(tr, 1))
        t.vloz(tab, t.radek(tr, 2))
        val nemazat = "vydanou uctenku nelze smazat"
        for (pr in listOf("INSERT OR REPLACE", "REPLACE")) {
            for (sl in listOf("id", "rowid", "oid")) {
                t.odmitneSql(nemazat, t.insert(tab, mapOf(sl to "1") + t.radek(tr, 3), pr), tab)
            }
            t.odmitneSql("poradi vydani neni souvisle", t.insert(tab, t.radek(tr, 2), pr), tab)
        }
        t.odmitneSql("poradi vydani neni souvisle", t.insert(tab, t.radek(tr, 1), "INSERT OR IGNORE"), tab)
        t.sql("DROP TRIGGER vydana_uctenka_poradi")
        t.odmitneSql("UNIQUE constraint failed", t.insert(tab, t.radek(tr, 2)), tab)
        for (pr in listOf("INSERT OR REPLACE", "REPLACE")) t.odmitneSql(nemazat, t.insert(tab, t.radek(tr, 2), pr), tab)
        // kontrola: platné další vydání projde
        t.vloz(tab, t.radek(tr, 3))
        assertEquals(listOf("1|1", "2|2", "3|3"), t.d.radky("SELECT id, poradi FROM vydana_uctenka ORDER BY id", 2))
    }
}
