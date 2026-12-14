package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/** `polozka` (docs/16 kap. 4.3; D2, D5, N11). */
class PolozkaSchemaTest {

    private fun radek(trzbaId: Long, poradi: Int = 1) = mapOf(
        "trzba_id" to "$trzbaId",
        "poradi" to "$poradi",
        "nazev" to "'Káva'",
        "mnozstvi_tisicin" to "1000",
        "cena_jednotkova" to "5000",
        "cena_celkem" to "5000",
    )

    @Test
    fun checkAUnique() = sDb { t ->
        val tr = t.trzba()
        val chk = "CHECK constraint failed"
        t.odmitneSql(chk, t.insert("polozka", radek(tr) + ("nazev" to "''")), "polozka")
        t.odmitneSql(chk, t.insert("polozka", radek(tr) + ("nazev" to "'${"n".repeat(101)}'")), "polozka")
        t.odmitneSql(chk, t.insert("polozka", radek(tr) + ("mnozstvi_tisicin" to "0")), "polozka")
        t.odmitneSql("FOREIGN KEY constraint failed", t.insert("polozka", radek(9999)), "polozka")
        t.vloz("polozka", radek(tr) + ("nazev" to "'${"n".repeat(100)}'") + ("mnozstvi_tisicin" to "-1000"))
        t.odmitneSql("UNIQUE constraint failed", t.insert("polozka", radek(tr)), "polozka")
        t.vloz("polozka", radek(tr, 2))
        t.vloz("polozka", radek(t.trzba(), 1))
        assertEquals(3L, t.pocet("polozka"))
    }

    @Test
    fun nemennaANesmazatelna() = sDb { t ->
        val p = t.polozka(t.trzba())
        for (s in listOf("trzba_id", "poradi", "nazev", "mnozstvi_tisicin", "cena_jednotkova", "cena_celkem")) {
            t.odmitneSql("polozky jsou nemenne", "UPDATE polozka SET $s = $s WHERE id = $p", "polozka")
        }
        for (s in listOf("id", "rowid", "_rowid_", "oid")) {
            t.odmitneSql("id polozky je nemenne", "UPDATE polozka SET $s = 99 WHERE id = $p", "polozka")
        }
        t.odmitneSql("polozku nelze smazat", "DELETE FROM polozka WHERE id = $p", "polozka")
        t.odmitneSql("polozku nelze smazat", "DELETE FROM polozka", "polozka")
    }

    /** N11: sloupec fáze 4 (predvolba_id, ON DELETE SET NULL) jde měnit, polozka_nemenna vyjmenovává sloupce. */
    @Test
    fun sloupecFaze4JdeMenit() = sDb { t ->
        val p = t.polozka(t.trzba())
        t.sql("ALTER TABLE polozka ADD COLUMN predvolba_id INTEGER")
        t.sql("UPDATE polozka SET predvolba_id = 7 WHERE id = $p")
        t.sql("UPDATE polozka SET predvolba_id = NULL WHERE id = $p")
        assertEquals(listOf("∅"), t.d.radky("SELECT predvolba_id FROM polozka", 1))
    }
}
