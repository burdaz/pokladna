package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** JVM: snímek vyžaduje `synchronous = FULL` (bz N-g); čtení jen pro čtení opravdu nezapisuje. */
class JvmOtevreniPokladnyTest {
    @Test
    fun snimekBezFullSynchronous() = vAdresari { adresar ->
        val p = parametry()
        otevriDb(JvmDriverFactory(File(adresar)), p).close()
        val d =
            JdbcSqliteDriver(
                "jdbc:sqlite:" + File(adresar, p.soubor.nazev).absolutePath,
                Properties().apply {
                    put("synchronous", "NORMAL")
                },
            )
        try {
            val e =
                assertFailsWith<NeshodaPragmatException> {
                    Snimkovac(ulozisteDbVAdresari(File(adresar)), p.soubor) { false }.snimek(d, 1)
                }
            assertEquals("synchronous", e.neshody.single().pragma)
        } finally {
            d.close()
        }
        assertTrue(File(adresar).list()!!.none { "pred-migraci" in it })
    }

    @Test
    fun cteciSpojeniNezapisuje() = vAdresari { adresar ->
        val p = parametry()
        otevriDb(JvmDriverFactory(File(adresar)), p).close()
        CteciSpojeniJdbc(File(adresar, p.soubor.nazev).absolutePath).use { c ->
            val e = assertFailsWith<Exception> { c.dotaz("INSERT INTO udalost (cas, typ) VALUES (1, 'MIGRACE')") }
            assertEquals(8, sqliteKod(e)) // SQLITE_READONLY
        }
    }
}
