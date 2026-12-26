package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Otevření DB a zápisová transakce čtou zpět pragmy **továrny** ([DriverFactory.ocekavanePragmy]), ne jen společné
 * [PragmyDb.OCEKAVANE] (iOS `fullfsync`, docs/16 O4). Továrna s nesplnitelným očekáváním (`fullfsync` vrací jen 0/1)
 * musí otevření i zápis zastavit.
 */
class PragmyTovarnyTest {
    private class NesplnitelnaTovarna(f: DriverFactory) : DriverFactory by f {
        override val ocekavanePragmy: Map<String, String> = PragmyDb.OCEKAVANE + ("fullfsync" to "2")
    }

    @Test
    fun otevreniPouzijePragmyTovarny() = vAdresari { adresar ->
        val e = assertFailsWith<NeshodaPragmatException> {
            otevriDb(NesplnitelnaTovarna(platforma.tovarna(adresar)), parametry()).pouzij { }
        }
        assertEquals(listOf("fullfsync"), e.neshody.map { it.pragma })
    }

    @Test
    fun zapisovaTransakcePouzijePragmyTovarny() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        otevriDb(f, parametry()).pouzij { d ->
            var bloku = 0
            val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
            val z = ZapisDb(d, pokladnaDb(d), f::obnovPragmy, brana, PragmyDb.kontrola(NesplnitelnaTovarna(f)))
            assertFailsWith<NeshodaPragmatZapisException> {
                z.zapisovaTransakce {
                    bloku++
                    udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                }
            }
            assertEquals(0, bloku)
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM udalost"))
        }
    }

    /**
     * B7: očekávané pragmy dává továrna, do SQL ale smějí jen názvy z [PragmyDb.OCEKAVANE] a [PragmyDb.FULLFSYNC];
     * jiný název (i skutečná pragma nebo přiřazení) se odmítne dřív, než se provede.
     */
    @Test
    fun nepovolenaPragmaSeDoSqlNedostane() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            for (nazev in listOf("user_version", "recursive_triggers = OFF", "FOREIGN_KEYS")) {
                assertFailsWith<IllegalArgumentException>(nazev) { PragmyDb.over(d, mapOf(nazev to "0")) }
            }
            assertNull(d.currentTransaction())
            assertEquals(1L, d.dotazLong("PRAGMA recursive_triggers"))
            assertEquals(1L, d.dotazLong("PRAGMA foreign_keys"))
        }
    }
}
