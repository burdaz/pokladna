package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Pravidlo #26 (docs/16 kap. 3.5 krok 4): produkční pomocník [PragmySchematu] a výjimky čekající na autora. */
class PragmySchematuTest {
    /** Driver, který zaznamená transakce a to, zda dotaz běžel uvnitř transakce. */
    private class ZaznamDriver(private val d: SqlDriver) : SqlDriver by d {
        var transakci = 0
        val dotazy = mutableListOf<Pair<String, Boolean>>()

        override fun newTransaction(): QueryResult<Transacter.Transaction> {
            transakci++
            return d.newTransaction()
        }

        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<R> {
            dotazy += sql to (d.currentTransaction() != null)
            return d.executeQuery(identifier, sql, mapper, parameters, binders)
        }
    }

    @Test
    fun synchronniQuickCheckBeziVTransakci() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val z = ZaznamDriver(d)
            KontrolaIntegrity.quickCheck(z)
            assertEquals(1, z.transakci)
            assertEquals(listOf("PRAGMA quick_check(10)" to true), z.dotazy)
        }
    }

    @Test
    fun radkyVRozbehnuteTransakciNezacinajiDalsi() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val z = ZaznamDriver(d)
            val r = vTransakci(z) { PragmySchematu.radky(z, "PRAGMA table_info(db_info)", 6) }
            assertEquals(1, z.transakci)
            assertTrue(r.any { it[1] == "instalace" }, "$r")
            assertTrue(z.dotazy.all { it.second })
            assertTrue(PragmySchematu.integrityCheckOk(d))
        }
    }

    @Test
    fun jenPragma() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            assertFailsWith<IllegalArgumentException> { PragmySchematu.radky(d, "SELECT 1", 1) }
        }
    }

    /** Výjimka z pravidla (rozhodnutí autora 13. 12. 2026, oponent V1): kontrola na pozadí transakci nezačíná. */
    @Test
    fun kontrolaNaPozadiNezacinaTransakci() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val z = ZaznamDriver(d)
            assertTrue(KontrolaIntegrity.quickCheckOk(z))
            assertEquals(0, z.transakci)
            assertEquals(listOf("PRAGMA quick_check(10)" to false), z.dotazy)
        }
    }

    /** Výjimka z pravidla (rozhodnutí autora, oponent V1): `CteciDb.integrityCheck` na spojení jen pro čtení transakci nezačíná. */
    @Test
    fun kontrolaPresCteciDbNezacinaTransakci() {
        val sql = mutableListOf<String>()
        val spojeni = object : CteciSpojeni {
            override fun dotaz(sql0: String): List<List<String?>> {
                sql += sql0
                return listOf(listOf("ok"))
            }

            override fun close() = Unit
        }
        assertTrue(CteciDb(spojeni).use { it.integrityCheck() })
        assertEquals(listOf("PRAGMA integrity_check(10)"), sql)
    }

    /** Totéž nad skutečným spojením jen pro čtení: kontrola projde (transakce by na Androidu < 35 skončila READONLY). */
    @Test
    fun kontrolaPresSkutecneCteciSpojeni() = vAdresari { adresar ->
        val p = parametry()
        otevriDb(platforma.tovarna(adresar), p).close()
        val u = platforma.uloziste(adresar)
        assertTrue(CteciDb(u.otevriJenProCteni(p.soubor.db)).use { it.integrityCheck() })
    }
}
