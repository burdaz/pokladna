package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** D2 = B1 (docs/22 kap. 10, 11 `ZapisovaTransakceTest`). */
class ZapisovaTransakceTest {
    private fun sZapisem(neshody: (Int) -> List<NeshodaPragmy>, blok: (ZapisDb, () -> Int, () -> Long) -> Unit) =
        vAdresari { adresar ->
            otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
                var cteni = 0
                var obnoveno = 0
                val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
                val z = ZapisDb(d, pokladnaDb(d), { obnoveno++ }, brana, { neshody(cteni++) })
                blok(z, { obnoveno }) { d.dotazLong("SELECT count(*) FROM udalost")!! }
            }
        }

    private val neshoda = listOf(NeshodaPragmy("synchronous", "2", "1"))

    @Test
    fun neshodaNapoprveObnovi() = sZapisem({ i -> if (i == 0) neshoda else emptyList() }) { z, obnoveno, udalosti ->
        var bloku = 0
        z.zapisovaTransakce {
            bloku++
            udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
        }
        assertEquals(1, bloku)
        assertEquals(1, obnoveno())
        assertEquals(1L, udalosti())
        // obnova nejvýš 1× za život instance (op N6 2. kola): další neshoda rovnou výjimka
    }

    @Test
    fun trvalaNeshodaNicNezapise() = sZapisem({ neshoda }) { z, obnoveno, udalosti ->
        var bloku = 0
        val e = assertFailsWith<NeshodaPragmatZapisException> {
            z.zapisovaTransakce {
                bloku++
                udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
            }
        }
        assertEquals(neshoda, e.neshody)
        assertEquals(0, bloku)
        assertEquals(1, obnoveno())
        assertEquals(0L, udalosti())
        assertFailsWith<NeshodaPragmatZapisException> { z.zapisovaTransakce { } }
        assertEquals(1, obnoveno())
    }

    @Test
    fun vnorenaTransakce() = sZapisem({ emptyList() }) { z, _, _ ->
        assertFailsWith<IllegalStateException> { z.zapisovaTransakce { z.zapisovaTransakce { } } }
    }

    /** Skutečné pragmy zapisujícího spojení jsou v pořádku (bez fake). */
    @Test
    fun skutecnePragmy() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
            val z = ZapisDb(d, pokladnaDb(d), { error("obnova nečekaná") }, brana)
            z.zapisovaTransakce { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
            assertEquals(ZdraviDb.OK, brana.zdravi.value)
        }
    }
}
