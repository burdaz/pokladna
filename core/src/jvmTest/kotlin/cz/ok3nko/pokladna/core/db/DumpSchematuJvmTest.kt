package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `databases/N.sql` (textový dump pro review, docs/32 kap. 5.4) odpovídá přesně `databases/N.db`: změna binárního
 * souboru bez změny dumpu (nebo naopak) = červený test. Dump se přegeneruje `OtiskSchematuGenerator`em.
 */
class DumpSchematuJvmTest {
    private val databases = File(
        System.getProperty("pokladna.schemaDatabases") ?: error("chybí pokladna.schemaDatabases"),
    )

    private fun cisla(pripona: String) = databases.listFiles().orEmpty()
        .mapNotNull { Regex("""(\d+)\.$pripona""").matchEntire(it.name)?.groupValues?.get(1)?.toLong() }.sorted()

    @Test
    fun kazdaDbMaDumpAObracene() {
        assertTrue(cisla("db").isNotEmpty())
        assertEquals(cisla("db"), cisla("sql"), "N.db a N.sql musí být ve dvojicích")
    }

    @Test
    fun dumpOdpovidaDb() {
        for (n in cisla("db")) {
            val adresar = Files.createTempDirectory("dump-schematu-").toFile()
            try {
                val kopie = File(adresar, "db.db")
                File(databases, "$n.db").copyTo(kopie)
                val dump = JdbcSqliteDriver("jdbc:sqlite:${kopie.absolutePath}").pouzij {
                    DumpSchematu.format(snimekSchematu(it))
                }
                assertEquals(File(databases, "$n.sql").readText(), dump, "$n.sql neodpovídá $n.db – spusť generátor")
            } finally {
                adresar.deleteRecursively()
            }
        }
    }

    @Test
    fun commitnutyZdrojDumpuOdpovidaSql() {
        val cil = File(System.getProperty("pokladna.dumpyData") ?: error("chybí pokladna.dumpyData"))
        assertEquals(
            DumpySchematuZdroj.vykresli(DumpySchematuZdroj.nactiDumpy(databases)),
            cil.readText(),
            "DumpySchematuData.kt neodpovídá N.sql – spusť generátor",
        )
    }

    @Test
    fun dumpSeDaRozebratAZnovuSlozit() {
        for (n in cisla("sql")) {
            val text = File(databases, "$n.sql").readText()
            assertEquals(text, DumpSchematu.format(DumpSchematu.parse(text)), "$n.sql: round-trip")
        }
    }
}
