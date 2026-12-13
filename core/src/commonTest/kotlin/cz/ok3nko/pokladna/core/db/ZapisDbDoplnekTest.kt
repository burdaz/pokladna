package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** Doplněk `ZapisovaTransakceTest` (docs/22 kap. 6.4, 10). */
class ZapisDbDoplnekTest {
    private val neshoda = listOf(NeshodaPragmy("recursive_triggers", "1", "0"))

    private fun sZapisem(
        neshody: (Int) -> List<NeshodaPragmy>,
        blok: (ZapisDb, BranaDb, () -> Int, () -> Long) -> Unit,
    ) = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            var cteni = 0
            var obnoveno = 0
            val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
            val z = ZapisDb(d, pokladnaDb(d), { obnoveno++ }, brana, { neshody(cteni++) })
            blok(z, brana, { obnoveno }) { d.dotazLong("SELECT count(*) FROM udalost")!! }
        }
    }

    /** op N6 2. kola: `obnovPragmy` nejvýš 1× za život instance – druhá neshoda (později) rovnou výjimka, nic se nezapíše. */
    @Test
    fun obnovaJenJednou() = sZapisem({ i ->
        if (i == 0 ||
            i == 2
        ) {
            neshoda
        } else {
            emptyList()
        }
    }) { z, _, obnoveno, udalosti ->
        z.zapisovaTransakce { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) } // čtení 0 (neshoda), 1 (ok)
        assertEquals(1, obnoveno())
        var bloku = 0
        val e = assertFailsWith<NeshodaPragmatZapisException> {
            z.zapisovaTransakce {
                // čtení 2 (neshoda) → bez druhé obnovy
                bloku++
                udalostQueries.zapsat(2, TypUdalosti.MIGRACE, null)
            }
        }
        assertEquals(neshoda, e.neshody)
        assertEquals(0, bloku)
        assertEquals(1, obnoveno())
        assertEquals(1L, udalosti())
        z.zapisovaTransakce { udalostQueries.zapsat(3, TypUdalosti.MIGRACE, null) } // čtení 3 ok
        assertEquals(2L, udalosti())
    }

    /** Výjimka bloku → rollback celé transakce, brána zdravá (není to korupce); CORRUPT → POSKOZENA a další zápis odmítnut. */
    @Test
    fun vyjimkaBlokuAKorupce() = sZapisem({ emptyList() }) { z, brana, _, udalosti ->
        brana.spust { }
        assertFailsWith<IllegalStateException> {
            z.zapisovaTransakce {
                udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                error("chyba programu")
            }
        }
        assertEquals(0L, udalosti())
        assertEquals(ZdraviDb.OK, brana.zdravi.value)
        assertIs<SqliteKodException>(
            runCatching { z.zapisovaTransakce { throw SqliteKodException(KodSqlite.NOTADB) } }.exceptionOrNull(),
        )
        assertEquals(ZdraviDb.POSKOZENA, brana.zdravi.value)
        assertFailsWith<DbZavrenaException> {
            z.zapisovaTransakce { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
        }
        // I/O v bloku není poškození
    }

    /** I/O (IOERR, FULL, BUSY) v zápisu poškození nehlásí. */
    @Test
    fun ioNeniPoskozeni() = sZapisem({ emptyList() }) { z, brana, _, _ ->
        brana.spust { }
        for (k in listOf(10, 13, 5, 8458, 14)) {
            runCatching { z.zapisovaTransakce { throw SqliteKodException(k) } }
            assertEquals(ZdraviDb.OK, brana.zdravi.value, "kód $k")
        }
    }

    /** Režim otevírání (op N2 2. kola): hlášení před `spust` jen nastaví příznak poškození při otevírání, nic nezavírá. */
    @Test
    fun hlaseniPriOtevirani() = sZapisem({ emptyList() }) { _, brana, _, _ ->
        var zavreni = 0
        brana.hlasPoskozeni(DuvodPoskozeni.SQLITE_CORRUPT)
        assertEquals(true, brana.poskozeniPriOtevirani)
        assertEquals(ZdraviDb.OK, brana.zdravi.value)
        brana.spust { zavreni++ }
        brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
        brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
        assertEquals(ZdraviDb.POSKOZENA, brana.zdravi.value)
        assertEquals(1, zavreni, "zavření se spustí jen jednou")
    }
}
