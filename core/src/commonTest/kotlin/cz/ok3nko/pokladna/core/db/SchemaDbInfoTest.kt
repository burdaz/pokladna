package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith

/** Schéma `db_info` a funkční sondy pragmat (testy 4–7). */
class SchemaDbInfoTest {

    private class Rollback : RuntimeException()

    /** Spustí blok v transakci a vždy ji odvolá (sondy nad TEMP tabulkami). */
    private fun SqlDriver.sonda(blok: () -> Unit) {
        try {
            vTransakci(this) {
                blok()
                throw Rollback()
            }
        } catch (@Suppress("SwallowedException") _: Rollback) {
            // záměrný rollback testu
        }
    }

    /** 4: FK působí (sirotek → výjimka). */
    @Test
    fun sondaCiziKlice() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            d.sonda {
                d.exec("CREATE TEMP TABLE sonda_rodic (id INTEGER PRIMARY KEY)")
                d.exec("CREATE TEMP TABLE sonda_dite (rodic_id INTEGER NOT NULL REFERENCES sonda_rodic (id))")
                d.exec("INSERT INTO sonda_rodic (id) VALUES (1)")
                d.exec("INSERT INTO sonda_dite (rodic_id) VALUES (1)")
                ocekavejChybu("FOREIGN KEY") { d.exec("INSERT INTO sonda_dite (rodic_id) VALUES (2)") }
            }
        }
    }

    /** 5: recursive_triggers působí – REPLACE spustí DELETE trigger. */
    @Test
    fun sondaRekurzivnichTriggeru() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            d.sonda {
                d.exec("CREATE TEMP TABLE sonda_t (k INTEGER NOT NULL UNIQUE, v TEXT)")
                d.exec(
                    "CREATE TEMP TRIGGER sonda_t_nemazat BEFORE DELETE ON sonda_t " +
                        "BEGIN SELECT RAISE(ABORT, 'sonda delete trigger'); END",
                )
                d.exec("INSERT INTO sonda_t (k, v) VALUES (1, 'a')")
                ocekavejChybu("sonda delete trigger") {
                    d.exec("INSERT OR REPLACE INTO sonda_t (k, v) VALUES (1, 'b')")
                }
            }
        }
    }

    /** 6: CHECK db_info nad schématem bez řádku; ParametryDb zrcadlí CHECK. */
    @Test
    fun checkDbInfo() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry().soubor, JenSchema).pouzij { d ->
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM db_info"))
            val vloz = { id: Int, prostredi: String, rezim: String ->
                d.exec(
                    "INSERT INTO db_info (id, prostredi, rezim, instalace, vytvoreno) " +
                        "VALUES ($id, '$prostredi', '$rezim', 'x', 0)",
                )
            }
            assertFails { vloz(2, "PLAYGROUND", "PLNY") }
            assertFails { vloz(1, "TEST", "PLNY") }
            assertFails { vloz(1, "PLAYGROUND", "CASTECNY") }
            assertFails { vloz(1, "PRODUKCE", "JEN_OVERENI") }
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM db_info"))
            vloz(1, "PLAYGROUND", "JEN_OVERENI")
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM db_info"))
        }
        assertFailsWith<IllegalArgumentException> { parametry(EetEnvironment.PRODUKCE, RezimDb.JEN_OVERENI) }
    }

    /** 7: triggery db_info (přímé SQL, O8). */
    @Test
    fun triggeryDbInfo() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            ocekavejChybu("db_info je nemenne") { d.exec("UPDATE db_info SET id = 1") }
            ocekavejChybu("db_info je nemenne") { d.exec("UPDATE db_info SET prostredi = 'PRODUKCE'") }
            ocekavejChybu("db_info je nemenne") { d.exec("UPDATE db_info SET rezim = 'JEN_OVERENI'") }
            ocekavejChybu("db_info je nemenne") { d.exec("UPDATE db_info SET vytvoreno = 0") }

            // změna instalace jen těsně po auditu (db_info_instalace_audit, docs/25 kap. 2.5)
            ocekavejChybu("zmena instalace bez auditu") {
                d.execute(null, "UPDATE db_info SET instalace = ?", 1) { bindString(0, "nova-instalace") }
            }
            d.exec(AUDIT_OBNOVY)
            d.execute(null, "UPDATE db_info SET instalace = ?", 1) { bindString(0, "nova-instalace") }
            assertEquals("nova-instalace", d.dbInfo().instalace)

            val vloz =
                "INTO db_info (id, prostredi, rezim, instalace, vytvoreno) VALUES (1, 'PLAYGROUND', 'PLNY', 'y', 0)"
            ocekavejChybu("db_info uz existuje") { d.exec("INSERT $vloz") }
            ocekavejChybu("db_info uz existuje") { d.exec("INSERT OR REPLACE $vloz") }
            ocekavejChybu("db_info nelze smazat") { d.exec("DELETE FROM db_info") }
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM db_info"))
        }
    }
}
