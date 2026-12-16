package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/** `predvolba` a `predvolba_id` v položkách rezervace (docs/35 kap. 3.2, 3.3; Q7 A). Základ; zbytek tester. */
class PredvolbaSchemaTest {

    private val chk = "CHECK constraint failed"

    private fun TestDb.radek() = mapOf(
        "nazev" to lit("Káva"),
        "cena_jednotkova" to "5000",
        "poradi" to "0",
        "vytvoreno" to "$cas",
        "zmeneno" to "$cas",
    )

    @Test
    fun vlozeniACheck() = sDb { t ->
        val nul = "'a' || char(0) || 'b'"
        for (prepis in listOf(
            "nazev" to "''",
            "nazev" to "'${"n".repeat(101)}'",
            "nazev" to nul,
            "cena_jednotkova" to "0",
            "cena_jednotkova" to "10000000000",
            "poradi" to "-1",
            "poradi" to "10000",
            "aktivni" to "2",
        )) {
            t.odmitneSql(chk, t.insert("predvolba", t.radek() + prepis), "predvolba")
        }
        val id = t.predvolba(nazev = "n".repeat(100), cena = 9_999_999_999, poradi = 9999)
        val p = t.db.predvolbaQueries.podleId(id).executeAsOne()
        assertEquals(
            listOf("n".repeat(100), "9999999999", "9999", "1"),
            listOf(p.nazev, "${p.cena_jednotkova}", "${p.poradi}", "${p.aktivni}"),
        )
    }

    /** Konfigurace: úprava a archivace projdou, id a mazání ne (Q7 A). */
    @Test
    fun archivaceAleNeMazani() = sDb { t ->
        val id = t.predvolba()
        t.sql("UPDATE predvolba SET nazev = 'Čaj', cena_jednotkova = 4000, aktivni = 0, zmeneno = 2 WHERE id = $id")
        assertEquals(listOf("Čaj|4000|0"), t.d.radky("SELECT nazev, cena_jednotkova, aktivni FROM predvolba", 3))
        for (s in listOf("id", "rowid", "_rowid_", "oid")) {
            t.odmitneSql("id predvolby je nemenne", "UPDATE predvolba SET $s = 99 WHERE id = $id", "predvolba")
        }
        t.odmitneSql("predvolbu nelze smazat", "DELETE FROM predvolba WHERE id = $id", "predvolba")
        t.odmitneSql("predvolbu nelze smazat", "DELETE FROM predvolba", "predvolba")
    }

    /**
     * Název: NUL kdekoli (i na konci, kde length() nic nepozná), délka 1–100 znaků (ne bajtů); stejné CHECKy v UPDATE;
     * archivace a obnovení (aktivni 0 ↔ 1) projdou, aktivni NULL ne.
     */
    @Test
    fun nazevNulDelkaAUpdate() = sDb { t ->
        for (n in listOf("'Káva' || char(0)", "char(0) || 'Káva'", "'Ká' || char(0) || 'va'", "char(0)")) {
            t.odmitneSql(chk, t.insert("predvolba", t.radek() + ("nazev" to n)), "predvolba")
        }
        t.odmitneSql(chk, t.insert("predvolba", t.radek() + ("nazev" to lit("ž".repeat(101)))), "predvolba")
        val id = t.predvolba(nazev = "ž".repeat(100))
        for (z in listOf(
            "nazev = 'a' || char(0)",
            "nazev = ''",
            "cena_jednotkova = 0",
            "cena_jednotkova = -100",
            "poradi = 10000",
            "aktivni = 2",
            "aktivni = -1",
        )) {
            t.odmitneSql(chk, "UPDATE predvolba SET $z WHERE id = $id", "predvolba")
        }
        t.odmitneSql("NOT NULL", "UPDATE predvolba SET aktivni = NULL WHERE id = $id", "predvolba")
        t.sql("UPDATE predvolba SET aktivni = 0, zmeneno = 2 WHERE id = $id")
        t.sql("UPDATE predvolba SET aktivni = 1, zmeneno = 3 WHERE id = $id")
        assertEquals(listOf("100|1|3"), t.d.radky("SELECT length(nazev), aktivni, zmeneno FROM predvolba", 3))
    }

    /**
     * REPLACE (recursive_triggers): kolize na id narazí na stráž mazání (předvolbu nelze nahradit jinou pod stejným
     * id – položky by ukazovaly na jiné zboží); UPDATE OR REPLACE na id stráží id.
     */
    @Test
    fun replaceNeprepiseIdPredvolby() = sDb { t ->
        val a = t.predvolba(nazev = "Káva")
        val b = t.predvolba(nazev = "Čaj")
        for (pr in listOf("INSERT OR REPLACE", "REPLACE")) {
            for (sl in listOf("id", "rowid")) {
                t.odmitneSql(
                    "predvolbu nelze smazat",
                    t.insert("predvolba", mapOf(sl to "$a") + t.radek() + ("nazev" to lit("Pivo")), pr),
                    "predvolba",
                )
            }
        }
        t.odmitneSql("UNIQUE constraint failed", t.insert("predvolba", mapOf("id" to "$a") + t.radek()), "predvolba")
        for (sl in listOf("id", "rowid", "oid")) {
            t.odmitneSql(
                "id predvolby je nemenne",
                "UPDATE OR REPLACE predvolba SET $sl = $a WHERE id = $b",
                "predvolba",
            )
        }
        assertEquals(listOf("$a|Káva", "$b|Čaj"), t.d.radky("SELECT id, nazev FROM predvolba ORDER BY id", 2))
    }

    /** docs/35 kap. 3.3: vazba i v položkách rezervace (T2a ji zkopíruje do položky tržby). */
    @Test
    fun predvolbaVRezervaci() = sDb { t ->
        val pv = t.predvolba()
        val porad = t.rezervace(polozek = 1)
        val radek = mapOf(
            "porad_cis" to lit(porad),
            "poradi" to "2",
            "nazev" to lit("Káva"),
            "mnozstvi_tisicin" to "1000",
            "cena_jednotkova" to "5000",
            "cena_celkem" to "5000",
        )
        val rp = "rezervace_polozka"
        t.odmitneSql("FOREIGN KEY constraint failed", t.insert(rp, radek + ("predvolba_id" to "999")), rp)
        t.vloz(rp, radek + ("predvolba_id" to "$pv"))
        assertEquals(
            listOf("1|∅", "2|$pv"),
            t.d.radky("SELECT poradi, predvolba_id FROM rezervace_polozka ORDER BY poradi", 2),
        )
        t.odmitneSql("polozky rezervace jsou nemenne", "UPDATE rezervace_polozka SET predvolba_id = NULL", rp)
    }
}
