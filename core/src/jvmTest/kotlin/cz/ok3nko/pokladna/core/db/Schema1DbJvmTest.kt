package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `1.db` v repu (docs/16 kap. 8): normalizovaný text SQL = čerstvá DB = zlatý seznam; žádná data
 * ani zbytky stránek (N5). `1.db` se nikdy neporovnává bajtově (hlavička závisí na verzi sqlite-jdbc).
 * Cestu předává Gradle (`systemProperty` + `inputs.files`).
 */
class Schema1DbJvmTest {

    private fun kopie1Db(): File {
        val cesta = System.getProperty("pokladna.schema1db") ?: error("chybí systemProperty pokladna.schema1db")
        val zdroj = File(cesta)
        assertTrue(zdroj.isFile, "1.db neexistuje: $cesta")
        val adresar = Files.createTempDirectory("schema1db-").toFile()
        return File(adresar, "1.db").also { zdroj.copyTo(it) }
    }

    @Test
    fun jednaDbOdpovidaCerstveDb() {
        val soubor = kopie1Db()
        try {
            val z1Db = JdbcSqliteDriver("jdbc:sqlite:${soubor.absolutePath}").pouzij { snimekSchematu(it) }
            assertEquals(ZLATY_SEZNAM_V1, z1Db.map { it.klic })
            vAdresari { adresar ->
                val cerstva = otevriDb(platforma.tovarna(adresar), parametry()).pouzij { snimekSchematu(it) }
                assertEquals(ZLATY_SEZNAM_V1, cerstva.map { it.klic })
                for ((a, b) in z1Db.zip(cerstva)) assertEquals(b.sql, a.sql, "SQL objektu ${a.nazev} v 1.db se liší")
            }
        } finally {
            soubor.parentFile.deleteRecursively()
        }
    }

    @Test
    fun jednaDbBezDatAZbytku() {
        val soubor = kopie1Db()
        try {
            JdbcSqliteDriver("jdbc:sqlite:${soubor.absolutePath}").pouzij { d ->
                val tabulky = d.radky(
                    "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite\\_%' ESCAPE '\\'",
                    1,
                )
                // docs/35 kap. 3: + predvolba, vydana_uctenka, uzaverka, export_dat
                assertEquals(18, tabulky.size)
                for (t in tabulky) assertEquals(0L, d.dotazLong("SELECT count(*) FROM $t"), "tabulka $t v 1.db má data")
                assertEquals(0L, d.dotazLong("PRAGMA freelist_count"))
            }
        } finally {
            soubor.parentFile.deleteRecursively()
        }
    }
}
