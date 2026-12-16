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
        val sloupce = "trzba_id poradi nazev mnozstvi_tisicin cena_jednotkova cena_celkem predvolba_id".split(" ")
        for (s in sloupce) {
            t.odmitneSql("polozky jsou nemenne", "UPDATE polozka SET $s = $s WHERE id = $p", "polozka")
        }
        // polozka_nemenna bez výčtu sloupců běží i pro id; pořadí BEFORE triggerů SQLite nezaručuje
        for (s in listOf("id", "rowid", "_rowid_", "oid")) {
            t.odmitneNekterou(
                listOf("id polozky je nemenne", "polozky jsou nemenne"),
                "UPDATE polozka SET $s = 99 WHERE id = $p",
                "polozka",
            )
        }
        t.odmitneSql("polozku nelze smazat", "DELETE FROM polozka WHERE id = $p", "polozka")
        t.odmitneSql("polozku nelze smazat", "DELETE FROM polozka", "polozka")
    }

    /**
     * docs/35 kap. 3.3: polozka_nemenna bez výčtu sloupců – neměnný je i predvolba_id (dřív výjimka pro SET NULL, N11)
     * a každý budoucí sloupec (ADD COLUMN).
     */
    @Test
    fun predvolbaANovySloupecNemenne() = sDb { t ->
        val pv = t.predvolba()
        val p = t.polozka(t.trzba())
        t.odmitneSql("polozky jsou nemenne", "UPDATE polozka SET predvolba_id = $pv WHERE id = $p", "polozka")
        t.sql("ALTER TABLE polozka ADD COLUMN ext_x INTEGER")
        t.odmitneSql("polozky jsou nemenne", "UPDATE polozka SET ext_x = 7 WHERE id = $p", "polozka")
        assertEquals(listOf("∅|∅"), t.d.radky("SELECT predvolba_id, ext_x FROM polozka", 2))
    }

    /** docs/35 kap. 3.3: predvolba_id s FK na předvolbu (NULL povolený). */
    @Test
    fun predvolbaIdFk() = sDb { t ->
        val tr = t.trzba()
        val pv = t.predvolba()
        t.vloz("polozka", radek(tr) + ("predvolba_id" to "$pv"))
        val cizi = radek(tr, 2) + ("predvolba_id" to "999")
        t.odmitneSql("FOREIGN KEY constraint failed", t.insert("polozka", cizi), "polozka")
        t.vloz("polozka", radek(tr, 3))
        assertEquals(listOf("$pv", "∅"), t.d.radky("SELECT predvolba_id FROM polozka ORDER BY poradi", 1))
    }
}
