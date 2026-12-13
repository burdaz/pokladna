package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Tabulka mapování (docs/22 kap. 4.1) po řádcích pro všechny kombinace `jeIos` × `chranenaDataDostupna`
 * ([Q9 A]) a rozšířené kódy SQLite. Doplňuje `MapovaniVyjimekTest`.
 */
class MapovaniTabulkaTest {
    private val korupce = Mapovani.Odlozit(DuvodPoskozeni.SQLITE_CORRUPT)

    /** (jeIos, chranena) – všechny větve. */
    private val varianty = listOf(
        false to null,
        false to false,
        false to true,
        true to null,
        true to false,
        true to true,
    )

    private fun m(t: Throwable, jeIos: Boolean, chranena: Boolean?) = mapuj(t, jeIos) { chranena }

    /** I/O podle [Q9 A]: iOS jen při `chranena == true` → `ChybaIo`, jinak `NedostupnaDoOdemceni`; jinde vždy `ChybaIo`. */
    private fun io(kod: Int, jeIos: Boolean, chranena: Boolean?): Mapovani =
        if (jeIos && chranena != true) Mapovani.NedostupnaDoOdemceni else Mapovani.ChybaIo(kod)

    /** Výsledek nezávislý na platformě (typované výjimky, korupce, FULL, BUSY …). */
    private fun vsude(t: () -> Throwable, ocekavano: Mapovani) {
        for ((ios, ch) in varianty) {
            assertEquals(
                ocekavano,
                m(t(), ios, ch),
                "${t()::class.simpleName} jeIos=$ios chranena=$ch",
            )
        }
    }

    @Test
    fun typovaneVyjimkyNezavisiNaPlatforme() {
        for (d in DuvodPoskozeni.entries) vsude({ PoskozenaDbException(d) }, Mapovani.Odlozit(d))
        vsude({ ZalozeniZakazanoException() }, Mapovani.ChybiPrazdny)
        vsude({ NovejsiSchemaException(3, 1) }, Mapovani.NovejsiSchema(3))
        vsude({
            NesouladProstrediException(EetEnvironment.PLAYGROUND)
        }, Mapovani.NesouladProstredi(EetEnvironment.PLAYGROUND))
        vsude({ NesouladRezimuException(RezimDb.PLNY) }, Mapovani.NesouladRezimu(RezimDb.PLNY))
        val n = listOf(NeshodaPragmy("foreign_keys", "1", "0"))
        vsude({ NeshodaPragmatException(n) }, Mapovani.NevhodnaPlatforma(n))
        vsude({ NeshodaPragmatZapisException(n) }, Mapovani.NevhodnaPlatforma(n))
        // FULL při kontrole místa není „nedostupné do odemčení“ ani na iOS
        vsude({ ChybaMistaException() }, Mapovani.ChybaIo(13))
        vsude({ IllegalArgumentException("x") }, Mapovani.NeocekavanaChyba("IllegalArgumentException"))
        vsude({ DbZavrenaException() }, Mapovani.NeocekavanaChyba("DbZavrenaException"))
    }

    /** Rozšířené kódy: rozhoduje primární kód (`kod and 0xFF`). */
    @Test
    fun rozsireneKody() {
        // CORRUPT_VTAB 267, CORRUPT_SEQUENCE 523, CORRUPT_INDEX 779, NOTADB 26
        for (k in listOf(11, 267, 523, 779, 26)) vsude({ SqliteKodException(k) }, korupce)
        // IOERR_READ 266, IOERR_FSYNC 1034, IOERR_CORRUPTFS 8458 (I/O, nikdy poškození), CANTOPEN_NOTEMPDIR 270,
        // CANTOPEN_ISDIR 526, PERM 3, AUTH 23, READONLY_RECOVERY 264, READONLY_DBMOVED 1032
        for (k in listOf(10, 266, 1034, 8458, 14, 270, 526, 3, 23, 8, 264, 1032)) {
            for ((ios, ch) in varianty) {
                assertEquals(
                    io(k and 0xFF, ios, ch),
                    m(SqliteKodException(k), ios, ch),
                    "kód $k jeIos=$ios ch=$ch",
                )
            }
        }
        // FULL, BUSY (BUSY_RECOVERY 261, BUSY_SNAPSHOT 517), LOCKED (LOCKED_SHAREDCACHE 262), NOMEM, INTERRUPT, PROTOCOL
        for (k in listOf(13, 5, 261, 517, 6, 262, 7, 9, 15)) {
            vsude({ SqliteKodException(k) }, Mapovani.ChybaIo(k and 0xFF))
        }
        // chyby programu: CONSTRAINT_UNIQUE 2067, CONSTRAINT_TRIGGER 1811, MISUSE, RANGE
        for (k in listOf(19, 2067, 1811, 21, 25)) {
            vsude({
                SqliteKodException(k)
            }, Mapovani.NeocekavanaChyba("SqliteKodException"))
        }
        // neznámý primární kód → ChybaIo(kód), nikdy poškození ani Chybi
        for (k in listOf(99, 200, 255, 0x1FF)) vsude({ SqliteKodException(k) }, Mapovani.ChybaIo(k and 0xFF))
        // ERROR (1) a jeho rozšířené kódy (ERROR_MISSING_COLLSEQ 257, ERROR_RETRY 513) jen jako poslední záloha
        for (k in listOf(1, 257, 513)) vsude({ SqliteKodException(k) }, Mapovani.ChybaIo(1))
    }

    /** Kód 0 (OK) nic neznamená: přeskočí se a rozhoduje další v řetězci, jinak `NeocekavanaChyba`. */
    @Test
    fun kodNulaSePreskoci() {
        vsude({ SqliteKodException(0) }, Mapovani.NeocekavanaChyba("SqliteKodException"))
        vsude({ SqliteKodException(0, SqliteKodException(11)) }, korupce)
    }

    /** Průchod řetězcem příčin má hloubku 16: korupce na 16. místě se najde, na 17. ne (fail-closed → nikdy odložení). */
    @Test
    fun hloubkaRetezce() {
        fun retezec(delka: Int, posledni: Throwable): Throwable =
            (1 until delka).fold(posledni) { pricina, _ -> IllegalStateException("obal", pricina) }
        assertEquals(korupce, m(retezec(16, SqliteKodException(11)), false, null))
        assertEquals(
            Mapovani.NeocekavanaChyba("IllegalStateException"),
            m(retezec(17, SqliteKodException(11)), false, null),
        )
        assertEquals(
            Mapovani.Odlozit(DuvodPoskozeni.HLAVICKA),
            m(retezec(16, PoskozenaDbException(DuvodPoskozeni.HLAVICKA)), true, null),
        )
    }

    /** Typovaná výjimka hlouběji v řetězci má přednost před kódem výše (i před I/O na iOS). */
    @Test
    fun typovanaMaPrednost() {
        vsude({
            SqliteKodException(10, NesouladRezimuException(RezimDb.JEN_OVERENI))
        }, Mapovani.NesouladRezimu(RezimDb.JEN_OVERENI))
        vsude({ SqliteKodException(14, ZalozeniZakazanoException()) }, Mapovani.ChybiPrazdny)
        vsude({ SqliteKodException(11, NovejsiSchemaException(5, 1)) }, Mapovani.NovejsiSchema(5))
        // kód 1 výše a konkrétní kód níž: rozhoduje konkrétní
        vsude({ SqliteKodException(1, SqliteKodException(13)) }, Mapovani.ChybaIo(13))
        vsude({ SqliteKodException(1, SqliteKodException(26)) }, korupce)
    }

    /** `MigraceException` podle příčiny, obě platformy; CONSTRAINT a obecná chyba → `MigraceSelhala`. */
    @Test
    fun migracePodlePriciny() {
        for ((ios, ch) in varianty) {
            val s = "jeIos=$ios ch=$ch"
            assertEquals(io(10, ios, ch), m(MigraceException(1, 2, SqliteKodException(8458)), ios, ch), s)
            assertEquals(Mapovani.ChybaIo(13), m(MigraceException(1, 2, SqliteKodException(13)), ios, ch), s)
            assertEquals(korupce, m(MigraceException(1, 2, SqliteKodException(779)), ios, ch), s)
            assertEquals(
                Mapovani.Odlozit(DuvodPoskozeni.KONTROLA),
                m(MigraceException(1, 2, PoskozenaDbException(DuvodPoskozeni.KONTROLA)), ios, ch),
                s,
            )
            assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, SqliteKodException(2067)), ios, ch), s)
            assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, RuntimeException("x")), ios, ch), s)
            // příčina obalená holou výjimkou bez kódu
            assertEquals(
                Mapovani.ChybaIo(13),
                m(MigraceException(1, 2, holaPlatformniVyjimka(SqliteKodException(13))), ios, ch),
                s,
            )
        }
    }

    /**
     * Tester 1 (docs/22 kap. 4.1): chyba DDL migrace nese SQLITE_ERROR (1) – „no such table“, syntaxe –
     * a je to `MigraceSelhala`, ne `ChybaIo(1)`.
     */
    @Test
    fun migraceSChybouSqlJeMigraceSelhala() {
        for ((ios, ch) in varianty) {
            assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, SqliteKodException(1)), ios, ch))
            assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, platformniSqliteVyjimka(1)), ios, ch))
        }
    }

    /** BUSY (5) je přechodné → `ChybaIo(5)`; LOCKED (6) a jiné kódy mimo I/O a FULL → `MigraceSelhala`. */
    @Test
    fun migraceBusyJeChybaIoOstatniMigraceSelhala() {
        for ((ios, ch) in varianty) {
            val s = "ios=$ios chranena=$ch"
            assertEquals(Mapovani.ChybaIo(5), m(MigraceException(1, 2, SqliteKodException(5)), ios, ch), s)
            assertEquals(Mapovani.ChybaIo(5), m(MigraceException(1, 2, SqliteKodException(261)), ios, ch), s)
            assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, SqliteKodException(6)), ios, ch), s)
            assertEquals(Mapovani.MigraceSelhala(1, 2), m(MigraceException(1, 2, SqliteKodException(7)), ios, ch), s)
        }
    }

    @Test
    fun zruseniPropagujeVzdy() {
        for ((ios, ch) in varianty) {
            assertFailsWith<CancellationException> { m(CancellationException("x"), ios, ch) }
        }
        // zrušení zabalené jako příčina se nemapuje na poškození
        assertEquals(
            Mapovani.NeocekavanaChyba("IllegalStateException"),
            m(IllegalStateException("x", CancellationException("y")), false, null),
        )
    }

    /** Platformní výjimky (Android podle třídy, JVM `errorCode`, iOS kód) – stejné výsledky jako kód. */
    @Test
    fun platformniVyjimky() {
        for ((ios, ch) in varianty) {
            assertEquals(korupce, m(platformniSqliteVyjimka(11), ios, ch))
            assertEquals(korupce, m(platformniSqliteVyjimka(26), ios, ch))
            assertEquals(Mapovani.ChybaIo(13), m(platformniSqliteVyjimka(13), ios, ch))
            assertEquals(Mapovani.ChybaIo(5), m(platformniSqliteVyjimka(5), ios, ch))
            for (k in listOf(
                10,
                14,
                3,
                8,
            )) {
                assertEquals(io(k, ios, ch), m(platformniSqliteVyjimka(k), ios, ch), "kód $k")
            }
            assertEquals(korupce, m(holaPlatformniVyjimka(platformniSqliteVyjimka(11)), ios, ch))
        }
    }

    /**
     * `jeTrvalaChybaCteni` zúžené (op N5): jen READONLY_CANTINIT/DIRECTORY/DBMOVED a CANTOPEN se známým
     * `errno` mimo vyčerpání prostředků a oprávnění; na iOS bez dostupných chráněných dat nikdy ([Q9 A]).
     */
    @Test
    fun trvalaChybaCteni() {
        val trvala = { t: Throwable -> jeTrvalaChybaCteni(t, jeIos = false) { null } }
        for (k in listOf(1288, 1544, 1032)) assertEquals(true, trvala(SqliteKodException(k)), "kód $k")
        // CANTOPEN jen se známým errno, které není EMFILE/ENFILE/EPERM/EACCES …
        assertEquals(true, trvala(SqliteKodException(14, errno = 21)), "EISDIR")
        assertEquals(true, trvala(SqliteKodException(14, errno = 2)), "ENOENT (iOS: WAL bez -wal)")
        assertEquals(true, trvala(IllegalStateException("x", SqliteKodException(14, errno = 62))), "ELOOP v řetězci")
        for (e in listOf(1, 4, 5, 12, 13, 23, 24, 35)) {
            assertEquals(false, trvala(SqliteKodException(14, errno = e)), "CANTOPEN errno $e")
        }
        for (k in listOf(14, 270, 8, 264, 520, 10, 5, 11, 26, 13, 1)) {
            assertEquals(false, trvala(SqliteKodException(k)), "kód $k")
        }
        // iOS: Q9 dřív – bez potvrzených chráněných dat nic není trvalé; s nimi platí stejná pravidla
        for (ch in listOf(null, false)) {
            assertEquals(false, jeTrvalaChybaCteni(SqliteKodException(1288), jeIos = true) { ch }, "iOS chranena=$ch")
        }
        assertEquals(true, jeTrvalaChybaCteni(SqliteKodException(1288), jeIos = true) { true })
        assertEquals(true, jeKorupce(IllegalStateException("x", SqliteKodException(779))))
        assertEquals(false, jeKorupce(SqliteKodException(8458)))
    }
}
