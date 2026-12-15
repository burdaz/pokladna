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
