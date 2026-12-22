package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `1.db` a `N.db` verze kódu v repu (docs/16 kap. 8): vydaná v1 = zlatý seznam v1 a otisk v1, `N.db` = normalizovaný
 * text SQL čerstvé DB; žádná data ani zbytky stránek (N5). Soubory se nikdy neporovnávají bajtově (hlavička závisí na
 * verzi sqlite-jdbc). Cestu předává Gradle (`systemProperty` + `inputs.files`).
 */
class Schema1DbJvmTest {

    private fun kopie1Db(verze: Long = 1): File {
        val cesta = System.getProperty("pokladna.schema1db") ?: error("chybí systemProperty pokladna.schema1db")
        val zdroj = File(cesta).resolveSibling("$verze.db")
        assertTrue(zdroj.isFile, "$verze.db neexistuje: $zdroj")
        val adresar = Files.createTempDirectory("schema1db-").toFile()
        return File(adresar, "$verze.db").also { zdroj.copyTo(it) }
    }

    @Test
    fun jednaDbJeVydanaV1() {
        val soubor = kopie1Db()
        try {
            JdbcSqliteDriver("jdbc:sqlite:${soubor.absolutePath}").pouzij { d ->
                assertEquals(ZLATY_SEZNAM_V1, snimekSchematu(d).map { it.klic })
                assertNull(OtiskSchematu.over(d, 1, OTISKY))
            }
        } finally {
            soubor.parentFile.deleteRecursively()
        }
    }

    @Test
    fun dbVerzeKoduOdpovidaCerstveDb() {
        val soubor = kopie1Db(VERZE_KODU)
        try {
            val zRepa = JdbcSqliteDriver("jdbc:sqlite:${soubor.absolutePath}").pouzij { snimekSchematu(it) }
            assertEquals(ZLATY_SEZNAM, zRepa.map { it.klic })
            vAdresari { adresar ->
                val cerstva = otevriDb(platforma.tovarna(adresar), parametry()).pouzij { snimekSchematu(it) }
                assertEquals(ZLATY_SEZNAM, cerstva.map { it.klic })
                for ((a, b) in zRepa.zip(cerstva)) assertEquals(b.sql, a.sql, "SQL objektu ${a.nazev} se liší")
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
