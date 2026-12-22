package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Plné úložiště (docs/16 kap. 3.1): původní chyba zůstane, vlákno není zablokované a další zápis projde. */
class PlnyDiskTest {
    private fun sZapisem(obal: (SqlDriver) -> SqlDriver = { it }, blok: (ZapisDb, SqlDriver, BranaDb) -> Unit) =
        vAdresari { adresar ->
            otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
                val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
                brana.spust { }
                val o = obal(d)
                blok(ZapisDb(o, pokladnaDb(o), {}, brana, { emptyList() }), d, brana)
            }
        }

    /** Opakovaně na témže vlákně: FULL s kódem 13, chyba `ROLLBACK` jen potlačená, nic nezapsáno, pak zápis projde. */
    @Test
    fun plnyDiskNezablokujeVlakno() = sZapisem { z, d, brana ->
        d.pripravPlnyDisk()
        repeat(3) {
            val e = assertFailsWith<Throwable> {
                z.zapisovaTransakce {
                    udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                    d.zaplnDisk()
                }
            }
            assertEquals(KodSqlite.FULL, sqliteKod(e)?.and(0xFF), "$e")
            val potlacena = e.suppressedExceptions.single()
            assertTrue(potlacena.zpravy().contains("no transaction is active"), potlacena.zpravy())
            assertNull(d.currentTransaction())
            assertEquals(ZdraviDb.OK, brana.zdravi.value)
        }
        assertEquals(0L, d.dotazLong("SELECT count(*) FROM udalost"))
        z.zapisovaTransakce {
            d.uvolniDisk()
            udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
        }
        assertEquals(1L, d.dotazLong("SELECT count(*) FROM udalost"))
        // kontrola vnořené transakce zůstává
        assertFailsWith<IllegalStateException> { z.zapisovaTransakce { z.zapisovaTransakce { } } }
        assertNull(d.currentTransaction())
        assertTrue(PragmySchematu.quickCheckOk(d))
    }

    /** Hlídání poškození vidí výjimku bloku i ukončení; ven jde vždy výjimka bloku. */
    @Test
    fun korupceVBlokuIPriUkonceni() {
        val full = KodSqlite.FULL
        val corrupt = KodSqlite.CORRUPT
        for ((vBloku, priUkonceni, zdravi) in listOf(
            Triple(corrupt, KodSqlite.ERROR, ZdraviDb.POSKOZENA),
            Triple(full, corrupt, ZdraviDb.POSKOZENA),
            Triple(full, KodSqlite.NOTADB, ZdraviDb.POSKOZENA),
            Triple(full, KodSqlite.ERROR, ZdraviDb.OK),
            Triple(KodSqlite.IOERR, full, ZdraviDb.OK),
        )) {
            val konec = SqliteKodException(priUkonceni)
            sZapisem({ FakeTransakce(it, priUkonceni = konec) }) { z, _, brana ->
                val puvodni = SqliteKodException(vBloku)
                val e = assertFailsWith<SqliteKodException> { z.zapisovaTransakce { throw puvodni } }
                assertSame(puvodni, e)
                assertEquals(listOf<Throwable>(konec), e.suppressedExceptions)
                assertEquals(zdravi, brana.zdravi.value, "$vBloku/$priUkonceni")
            }
        }
    }

    /** Chyba jen při `BEGIN` nebo `COMMIT` jde ven beze změny, CORRUPT ohlásí poškození. */
    @Test
    fun chybaBeginACommit() {
        for ((kod, zdravi) in listOf(KodSqlite.FULL to ZdraviDb.OK, KodSqlite.CORRUPT to ZdraviDb.POSKOZENA)) {
            val chyba = SqliteKodException(kod)
            for (obal in listOf<(SqlDriver) -> SqlDriver>(
                { FakeTransakce(it, priZahajeni = chyba) },
                { FakeTransakce(it, priUkonceni = chyba) },
            )) {
                sZapisem(obal) { z, _, brana ->
                    assertSame(chyba, assertFailsWith<SqliteKodException> { z.zapisovaTransakce { } })
                    assertEquals(zdravi, brana.zdravi.value)
                }
            }
        }
    }

    /** Pět neúspěšných prodejů, pak prodej bez zavření pokladny: čísla navazují, DB v pořádku, záloha projde. */
    @Test
    fun prodejPoUvolneniMista() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        assertEquals("2700000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        c.driver.pripravPlnyDisk()
        var plny = true
        c.sestavData = { p, porad, t, celk ->
            if (plny) c.driver.zaplnDisk()
            DataTrzby.sestav(p, porad, t, celk)
        }
        repeat(5) {
            assertTrue(assertIs<ProdejVysledek.Chyba>(c.prodej.prodejHotove(listOf(pol()), h(4_500))).plneUloziste)
        }
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        plny = false
        c.uvolniDisk()
        assertEquals("2700000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        c.vytvorNeboNull() // záloha po chybě (iOS bez balení se přeskočí)
        assertTrue(PragmySchematu.quickCheckOk(c.driver))
        overInvariantRady(c.driver)
    }

    /** QR „Zaplaceno“ při plném úložišti: rezervace zůstane otevřená a po uvolnění jde dokončit pod týmž číslem. */
    @Test
    fun zaplacenoQrPoUvolneniMista() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.driver.pripravPlnyDisk()
        var plny = true
        c.sestavData = { p, porad, t, celk ->
            if (plny) c.driver.zaplnDisk()
            DataTrzby.sestav(p, porad, t, celk)
        }
        assertTrue(assertIs<ProdejVysledek.Chyba>(c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0))).plneUloziste)
        assertEquals(r.poradCis, c.prodej.otevrenaRezervace().ok()?.poradCis)
        plny = false
        c.uvolniDisk()
        assertEquals(r.poradCis, c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok().poradCis)
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        overInvariantRady(c.driver)
    }

    /**
     * Haléřová částka při plném úložišti: opakovaný prodej převzaté hotovosti eviduje přesně ji a prodej Hotově
     * zaokrouhlený celek (250,50 → 251 Kč) s jedinou položkou zaokrouhlení, z neúspěšných pokusů nezbude nic.
     */
    @Test
    fun hotovostPoUvolneniMistaMaSpravnouCastku() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol(cena = 25_050)), h(25_050), h(10_000)).ok()
        c.driver.pripravPlnyDisk()
        var plny = true
        c.sestavData = { p, porad, t, celk ->
            if (plny) c.driver.zaplnDisk()
            DataTrzby.sestav(p, porad, t, celk)
        }
        suspend fun hotove() = c.prodej.prodejHotove(listOf(pol(cena = 25_050)), h(25_100), Doplnek.Zaokrouhleni)
        repeat(2) {
            assertTrue(assertIs<ProdejVysledek.Chyba>(c.prodej.zrusQrProdejHotove(r.poradCis)).plneUloziste)
            assertTrue(assertIs<ProdejVysledek.Chyba>(hotove()).plneUloziste)
        }
        assertEquals(r.poradCis, c.prodej.otevrenaRezervace().ok()?.poradCis)
        plny = false
        c.uvolniDisk()
        c.prodej.zrusQrProdejHotove(r.poradCis).ok()
        assertEquals(10_000L, c.driver.dotazLong("SELECT sum(celk_trzba) FROM trzba"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM polozka"))
        hotove().ok()
        assertEquals(35_100L, c.driver.dotazLong("SELECT sum(celk_trzba) FROM trzba"))
        assertEquals(25_100L, c.driver.dotazLong("SELECT sum(cena_celkem) FROM polozka"))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM polozka"))
        overInvariantRady(c.driver)
    }

    /** Transakce bez DB: jen výjimky zahájení a ukončení (skutečný driver by CORRUPT při `ROLLBACK` nevyvolal). */
    private class FakeTransakce(
        d: SqlDriver,
        private val priZahajeni: Throwable? = null,
        private val priUkonceni: Throwable? = null,
    ) : SqlDriver by d {
        private var aktualni: Transacter.Transaction? = null

        override fun currentTransaction() = aktualni

        override fun newTransaction(): QueryResult<Transacter.Transaction> {
            priZahajeni?.let { throw it }
            val t = object : Transacter.Transaction() {
                override val enclosingTransaction: Transacter.Transaction? = null

                override fun endTransaction(successful: Boolean): QueryResult<Unit> {
                    aktualni = null
                    priUkonceni?.let { throw it }
                    return QueryResult.Unit
                }
            }
            aktualni = t
            return QueryResult.Value(t)
        }
    }
}
