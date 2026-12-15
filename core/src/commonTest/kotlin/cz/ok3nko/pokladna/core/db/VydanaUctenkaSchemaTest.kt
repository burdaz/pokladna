package cz.ok3nko.pokladna.core.db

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
        t.db.vydanaUctenkaQueries.vlozit(tr, 1, "DISPLEJ", t.cas, null)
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
}
