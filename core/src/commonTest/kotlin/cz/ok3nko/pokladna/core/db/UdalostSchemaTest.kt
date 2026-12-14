package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals

/** `udalost` je jen pro připis (docs/16 kap. 4.3). */
class UdalostSchemaTest {

    @Test
    fun appendOnly() = sDb { t ->
        val a = t.udalost(TypUdalosti.BLOKACE)
        t.udalost(TypUdalosti.ZASAH_BLOKACE)
        t.odmitneSql("CHECK constraint failed", "INSERT INTO udalost (cas, typ) VALUES (1, 'migrace')", "udalost")
        t.odmitneSql("NOT NULL constraint failed", "INSERT INTO udalost (cas, typ) VALUES (NULL, 'MIGRACE')", "udalost")
        val msg = "udalost je jen pro pripis"
        for (sql in listOf("detail = 'x'", "typ = typ", "cas = cas", "id = 99", "rowid = 99")) {
            t.odmitneSql(msg, "UPDATE udalost SET $sql WHERE id = $a", "udalost")
        }
        t.odmitneSql(msg, "DELETE FROM udalost WHERE id = $a", "udalost")
        t.odmitneSql(msg, "DELETE FROM udalost", "udalost")
        assertEquals(2L, t.pocet("udalost"))
    }
}
