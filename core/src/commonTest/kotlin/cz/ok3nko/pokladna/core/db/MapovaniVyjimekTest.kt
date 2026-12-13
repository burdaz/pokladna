package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Platformní výjimka SQLite s kódem (Android podle třídy, JVM `SQLException.errorCode`, iOS SQLiter). */
internal expect fun platformniSqliteVyjimka(kod: Int): Throwable

/** Holá platformní výjimka bez kódu, která obaluje [cause] (Android „Failed to change locale…“, op S1). */
internal expect fun holaPlatformniVyjimka(cause: Throwable): Throwable

/** Mapování výjimek na výsledek otevření (docs/22 kap. 4.1) – čistá funkce, obě větve `jeIos`. */
class MapovaniVyjimekTest {
    private fun m(t: Throwable, jeIos: Boolean = false, chranena: Boolean? = null) = mapuj(t, jeIos) { chranena }

    private val korupce = Mapovani.Odlozit(DuvodPoskozeni.SQLITE_CORRUPT)

    @Test
    fun poskozeniVedeNaOdlozeni() {
        for (d in DuvodPoskozeni.entries) assertEquals(Mapovani.Odlozit(d), m(PoskozenaDbException(d)))
        for (k in listOf(11, 267, 523, 779, 26)) {
            assertEquals(korupce, m(SqliteKodException(k)), "kód $k")
            assertEquals(korupce, m(SqliteKodException(k), jeIos = true), "iOS kód $k")
        }
        assertEquals(korupce, m(platformniSqliteVyjimka(11)))
        assertEquals(korupce, m(platformniSqliteVyjimka(26)))
    }

    @Test
    fun ioNikdyNeniPoskozeni() {
        for (k in listOf(10, 8458, 14, 3, 23, 8, 266)) {
            val p = k and 0xFF
            assertEquals(Mapovani.ChybaIo(p), m(SqliteKodException(k)), "kód $k")
            assertEquals(Mapovani.ChybaIo(p), m(platformniSqliteVyjimka(k)), "platformní $k")
            // Q9 A: iOS jen při chranenaDataDostupna == true → ChybaIo, jinak NedostupnaDoOdemceni
            assertEquals(Mapovani.NedostupnaDoOdemceni, m(SqliteKodException(k), jeIos = true, chranena = null))
            assertEquals(Mapovani.NedostupnaDoOdemceni, m(SqliteKodException(k), jeIos = true, chranena = false))
            assertEquals(Mapovani.ChybaIo(p), m(SqliteKodException(k), jeIos = true, chranena = true))
        }
        for (k in listOf(13, 5, 6, 7, 9, 15, 1)) {
            assertEquals(Mapovani.ChybaIo(k), m(SqliteKodException(k)), "kód $k")
            assertEquals(Mapovani.ChybaIo(k), m(SqliteKodException(k), jeIos = true), "iOS kód $k")
        }
        assertEquals(Mapovani.ChybaIo(13), m(platformniSqliteVyjimka(13)))
        assertEquals(Mapovani.ChybaIo(13), m(ChybaMistaException()))
    }

    @Test
    fun chybySouboru() {
        val pristup = ChybaSouboruException(13, ChybaSouboruException.POSIX, pristup = true)
        val jina = ChybaSouboruException.symlink()
        assertEquals(Mapovani.ChybaIo(3), m(pristup))
        assertEquals(Mapovani.ChybaIo(10), m(jina))
        assertEquals(Mapovani.NedostupnaDoOdemceni, m(pristup, jeIos = true))
        assertEquals(Mapovani.ChybaIo(3), m(pristup, jeIos = true, chranena = true))
        assertEquals(Mapovani.NedostupnaDoOdemceni, m(jina, jeIos = true, chranena = false))
    }

    @Test
    fun typovaneVyjimky() {
        assertEquals(Mapovani.ChybiPrazdny, m(ZalozeniZakazanoException()))
        assertEquals(Mapovani.NovejsiSchema(7), m(NovejsiSchemaException(7, 1)))
        assertEquals(
            Mapovani.NesouladProstredi(EetEnvironment.PRODUKCE),
            m(NesouladProstrediException(EetEnvironment.PRODUKCE)),
        )
        assertEquals(Mapovani.NesouladRezimu(RezimDb.JEN_OVERENI), m(NesouladRezimuException(RezimDb.JEN_OVERENI)))
        val n = listOf(NeshodaPragmy("synchronous", "2", "1"))
        assertEquals(Mapovani.NevhodnaPlatforma(n), m(NeshodaPragmatException(n)))
        assertEquals(Mapovani.NevhodnaPlatforma(n), m(NeshodaPragmatZapisException(n)))
        // typovaná výjimka v řetězci má přednost před kódem nad ní
        assertEquals(
            Mapovani.Odlozit(DuvodPoskozeni.HLAVICKA),
            m(obal(SqliteKodException(10), PoskozenaDbException(DuvodPoskozeni.HLAVICKA))),
        )
    }

    @Test
    fun migraceRozhodujePodlePriciny() {
        assertEquals(Mapovani.ChybaIo(13), m(MigraceException(1, 2, SqliteKodException(13))))
        assertEquals(Mapovani.ChybaIo(10), m(MigraceException(1, 2, platformniSqliteVyjimka(10))))
        assertEquals(korupce, m(MigraceException(1, 2, SqliteKodException(11))))
        assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, SqliteKodException(19))))
        assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, IllegalStateException("chyba DDL"))))
        assertEquals(Mapovani.NedostupnaDoOdemceni, m(MigraceException(1, 2, SqliteKodException(10)), jeIos = true))
    }

    /** op S1: holá výjimka bez kódu se přeskočí; kód 1 až jako poslední záloha. */
    @Test
    fun retezecPricin() {
        assertEquals(korupce, m(holaPlatformniVyjimka(platformniSqliteVyjimka(11))))
        assertEquals(korupce, m(obal(SqliteKodException(1), SqliteKodException(11))))
        assertEquals(Mapovani.ChybaIo(1), m(SqliteKodException(1)))
        assertEquals(Mapovani.ChybaIo(10), m(obal(SqliteKodException(1), SqliteKodException(10))))
    }

    @Test
    fun chybaProgramu() {
        assertEquals(Mapovani.NeocekavanaChyba("IllegalStateException"), m(IllegalStateException("x")))
        assertEquals(Mapovani.NeocekavanaChyba("SqliteKodException"), m(SqliteKodException(19)))
        assertEquals(Mapovani.NeocekavanaChyba("SqliteKodException"), m(SqliteKodException(21)))
        assertEquals(Mapovani.NeocekavanaChyba("SqliteKodException"), m(SqliteKodException(25)))
        assertFailsWith<CancellationException> { m(CancellationException("zrušeno")) }
    }

    private fun obal(vnejsi: SqliteKodException, pricina: Throwable) = SqliteKodException(vnejsi.kod, pricina)
}
