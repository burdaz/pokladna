package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pragma
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Pády ročního mazání (docs/48 kap. 8, 15): vždy buď celý rok, nebo nic. */
class MazaniPadyTest {
    private val y = 2026

    @Test
    fun chybaPoKazdemKrokuNicNezmeni() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val m = c.mazani as RocniMazaniDb
        val n = c.navrhOk(y)
        val pred = c.obsah()
        val prosle = mutableListOf<RocniMazaniDb.Krok>()
        for (krok in RocniMazaniDb.Krok.entries) {
            m.poKroku = {
                prosle += it
                check(it != krok) { "pád po $krok" }
            }
            assertEquals(MazaniVysledek.Chyba("IllegalStateException"), c.mazani.smaz(n, "$y"), "$krok")
            assertEquals(krok, prosle.last())
            assertEquals(pred, c.obsah(), "$krok")
            assertEquals(ZdraviDb.OK, c.zdravi.value)
        }
        m.poKroku = null
        c.mazani.smaz(n, "$y").ok()
        c.overIntegritu()
    }

    /** Cizí zápis uprostřed mazání (jiné počty, jiný záznam mezi audity) závěrečný audit nepřijme. */
    @Test
    fun zasahMeziAudityVratiVse() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val m = c.mazani as RocniMazaniDb
        val n = c.navrhOk(y)
        val pred = c.obsah()
        m.poKroku = {
            if (it == RocniMazaniDb.Krok.CISLA) c.driver.exec("INSERT INTO udalost (cas, typ) VALUES (1, 'MIGRACE')")
        }
        assertIs<MazaniVysledek.Chyba>(c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
    }

    /** Plný disk uprostřed transakce: `PRAGMA max_page_count` na současné velikosti a zápis, který se nevejde. */
    @Test
    fun plnyDisk() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val m = c.mazani as RocniMazaniDb
        val n = c.navrhOk(y)
        val pred = c.obsah()
        var chyba: Throwable? = null
        m.poKroku = {
            if (it == RocniMazaniDb.Krok.REZERVACE) {
                c.driver.exec("CREATE TABLE plny (x BLOB)")
                c.driver.pragma("PRAGMA max_page_count = 1", 1)
                val zapis = runCatching { c.driver.exec("INSERT INTO plny VALUES (zeroblob(10000000))") }
                chyba = zapis.exceptionOrNull()
                zapis.getOrThrow()
            }
        }
        assertIs<MazaniVysledek.Chyba>(c.mazani.smaz(n, "$y"))
        assertTrue(chyba?.message.orEmpty().contains("full"), "zápis selhal na plné databázi: $chyba")
        c.driver.pragma("PRAGMA max_page_count = 1073741823", 1)
        assertEquals(pred, c.obsah())
        m.poKroku = null
        // Android: po SQLITE_FULL zůstane v driveru rozpracovaná transakce a každý další zápis v téže instanci selže
        // („Vnořená zápisová transakce“, chyba mimo mazání); evidence je v pořádku až po novém otevření pokladny
        if (!platforma.nazev.startsWith("Android")) c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.zavri()
        val c2 = o.ok()
        c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c2.smazRok(y)
        c2.overIntegritu()
    }

    /** Zrušení obrazovky uprostřed transakce mazání nepřeruší; výsledek ukáže [RocniMazani.smazane]. */
    @Test
    fun zruseniVolajicihoMazaniDokonci() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val m = c.mazani as RocniMazaniDb
        val n = c.navrhOk(y)
        val obrazovka = CoroutineScope(Job() + Dispatchers.Default)
        m.poKroku = { if (it == RocniMazaniDb.Krok.TRZBY) obrazovka.coroutineContext[Job]!!.cancel() }
        val uloha = obrazovka.launch { c.mazani.smaz(n, "$y") }
        realne { uloha.join() }
        assertTrue(uloha.isCancelled)
        assertEquals(listOf(y), c.mazani.smazane().ok().map { it.rok })
        c.overIntegritu()
        assertIs<ProdejVysledek.Ok<*>>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }
}
