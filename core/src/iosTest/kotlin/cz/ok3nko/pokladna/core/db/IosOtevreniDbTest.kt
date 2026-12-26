package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Testy jen pro iOS (14; `fullfsync` docs/16 O4, R15). */
class IosOtevreniDbTest {

    /**
     * 14 (informativně): pragmy čtené mimo transakci (čtecí spojení SQLiteru, `query_only`)
     * jsou stejné – SQLiter je z `Extended` a háku `onCreateConnection` nastavuje na každém spojení.
     */
    @Test
    fun pragmyNaCtecimSpojeni() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        otevriDb(f, parametry()).pouzij { d ->
            val hodnoty = f.ocekavanePragmy.mapValues { (pragma, _) -> d.dotazString("PRAGMA $pragma") }
            println("14 iOS čtecí spojení: $hodnoty")
            assertEquals(emptyList(), PragmyDb.porovnej(f.ocekavanePragmy, hodnoty))
        }
    }

    /** iOS továrna čte zpět i `fullfsync` a `checkpoint_fullfsync`; na zapisujícím spojení jsou zapnuté. */
    @Test
    fun fullfsyncNaZapisujicimSpojeni() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        assertEquals(PragmyDb.OCEKAVANE + PragmyDb.FULLFSYNC, f.ocekavanePragmy)
        otevriDb(f, parametry()).pouzij { d ->
            assertEquals(listOf("1"), d.pragma("PRAGMA fullfsync", 1))
            assertEquals(listOf("1"), d.pragma("PRAGMA checkpoint_fullfsync", 1))
            assertEquals(emptyList(), PragmyDb.over(d, f.ocekavanePragmy))
        }
    }

    /**
     * Drift `fullfsync = OFF` na zapisujícím spojení (mimo transakci = spojení pro zápis SQLiteru): zápisová transakce
     * ho zjistí, `obnovPragmy` ho obnoví a blok proběhne právě jednou.
     */
    @Test
    fun driftFullfsyncObnovi() {
        for (pragma in PragmyDb.FULLFSYNC.keys) {
            vAdresari { adresar ->
                val f = platforma.tovarna(adresar)
                otevriDb(f, parametry()).pouzij { d ->
                    d.execute(null, "PRAGMA $pragma = OFF", 0)
                    assertEquals(listOf(NeshodaPragmy(pragma, "1", "0")), PragmyDb.over(d, f.ocekavanePragmy), pragma)
                    var obnoveno = 0
                    var bloku = 0
                    val z = ZapisDb(d, pokladnaDb(d), {
                        obnoveno++
                        f.obnovPragmy(it)
                    }, brana(adresar), PragmyDb.kontrola(f))
                    z.zapisovaTransakce {
                        bloku++
                        udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                    }
                    assertEquals(1, obnoveno, pragma)
                    assertEquals(1, bloku, pragma)
                    assertEquals(emptyList(), PragmyDb.over(d, f.ocekavanePragmy), pragma)
                }
            }
        }
    }

    /** Drift `fullfsync`, který obnova neopraví → `NeshodaPragmatZapisException`, blok neproběhne. */
    @Test
    fun driftFullfsyncBezObnovyNicNezapise() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        otevriDb(f, parametry()).pouzij { d ->
            d.execute(null, "PRAGMA fullfsync = OFF", 0)
            var bloku = 0
            val z = ZapisDb(d, pokladnaDb(d), { /* obnova selže potichu */ }, brana(adresar), PragmyDb.kontrola(f))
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

    private fun brana(adresar: String) = BranaDb(
        Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, {
            0
        }),
    )
}
