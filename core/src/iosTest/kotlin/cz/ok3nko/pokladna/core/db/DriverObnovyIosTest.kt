@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import cnames.structs.sqlite3
import co.touchlab.sqliter.sqlite3.SQLITE_OK
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_CREATE
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_READWRITE
import co.touchlab.sqliter.sqlite3.sqlite3_close_v2
import co.touchlab.sqliter.sqlite3.sqlite3_exec
import co.touchlab.sqliter.sqlite3.sqlite3_open_v2
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Driver dočasné kopie obnovy na iOS ([DriverObnovyIos], docs/53 kap. 4.2): soubor se nezakládá, poškozený soubor
 * a novější schéma se odmítnou bez zámku a bez `-wal`/`-shm`, opakované `close`, transakce (vnořená, chyba `COMMIT`),
 * vazby a kurzor bez ztráty a návrat z WAL bez pomocných souborů.
 */
class DriverObnovyIosTest {
    private class Radek(
        val s: String?,
        val b: ByteArray?,
        val l: Long?,
        val r: Double?,
        val z: Boolean?,
        val typ: String?,
    )

    private val pg = EetEnvironment.PLAYGROUND
    private val s = SouborDb(pg)
    private val tmpNazev = s.obnovaTmp.nazev

    private fun tmp(a: String) = "$a/$tmpNazev"

    private fun spravaObnovy() = ZalozeniDb(parametry(pg), povolitZalozeni = false, kryti = Snimek.ZeZalohy)

    private fun <T> cApi(cesta: String, priznaky: Int, blok: (CPointer<sqlite3>) -> T): T = memScoped {
        val pp = alloc<CPointerVar<sqlite3>>()
        val rc = sqlite3_open_v2(cesta, pp.ptr, priznaky, null)
        val db = pp.value
        try {
            check(rc == SQLITE_OK && db != null) { "open $rc" }
            blok(db)
        } finally {
            sqlite3_close_v2(db)
        }
    }

    private fun exec(db: CPointer<sqlite3>, sql: String): Int = sqlite3_exec(db, sql, null, null, null)

    /** Prostý soubor SQLite (C API, bez driveru) s příkazy [sql]. */
    private fun zalozSqlite(cesta: String, vararg sql: String) =
        cApi(cesta, SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE) { db -> for (p in sql) check(exec(db, p) == 0) { p } }

    /** Jiné spojení dostane výlučný zámek hned: driver po sobě zámek (`locking_mode = EXCLUSIVE`) nenechal. */
    private fun bezZamku(cesta: String) = cApi(cesta, SQLITE_OPEN_READWRITE) { db ->
        assertEquals(SQLITE_OK, exec(db, "BEGIN EXCLUSIVE"), "zámek po zavření driveru")
        assertEquals(SQLITE_OK, exec(db, "COMMIT"))
    }

    /** Kopie obnovy = platná DB PLAYGROUNDU ve verzi kódu (ne ve WAL, jako po `VACUUM INTO`); [uprav] nad zdrojem. */
    private fun kopieObnovy(a: String, uprav: (CPointer<sqlite3>) -> Unit = {}) {
        val zdroj = platforma.novyAdresar()
        try {
            pripravDb(zdroj, pg)
            val db = "$zdroj/${s.nazev}"
            platforma.naNeWal(db)
            cApi(db, SQLITE_OPEN_READWRITE, uprav)
            platforma.zapis(tmp(a), platforma.cti(db))
        } finally {
            platforma.smaz(zdroj)
        }
    }

    /**
     * Pomocné soubory, které by zastavily výměnu (`VymenaDb.overTmpBezPomocnych`): `-shm` vůbec, `-wal`/`-journal`
     * s obsahem. Systémová SQLite na iOS po zavření spojení v `locking_mode = EXCLUSIVE` ve WAL nechá **prázdný**
     * `-wal` (zkontrolovaný do souboru); ten úklid i výměna smažou.
     */
    private fun pomocne(a: String) = platforma.vypis(a).filter {
        val zurnal = it.endsWith("-wal") || it.endsWith("-journal")
        it.endsWith("-shm") || (zurnal && platforma.cti("$a/$it").isNotEmpty())
    }

    @Test
    fun neexistujiciSouborSeNezalozi() = vAdresari { a ->
        val e = assertFailsWith<SqliteKodException> { DriverObnovyIos.otevri(tmp(a)) }
        assertEquals(KodSqlite.CANTOPEN, e.kod and 0xFF)
        assertEquals(emptySet(), platforma.vypis(a))
        // přes továrnu se správou obnovy totéž, ani v neexistujícím podadresáři
        ocekavejVyjimku<SqliteKodException> { IosDriverFactory(a).otevriObnovu(s, spravaObnovy()) }
        assertFailsWith<SqliteKodException> { DriverObnovyIos.otevri("$a/neni/$tmpNazev") }
        assertEquals(emptySet(), platforma.vypis(a))
    }

    /**
     * Na zařízení je `/var` odkaz na `/private/var` (simulátor ho v cestě nemá): továrna otevře kopii přes kanonickou
     * cestu adresáře, přímé otevření přes cestu s odkazem `SQLITE_OPEN_NOFOLLOW` odmítne.
     */
    @Test
    fun odkazVCesteAdresareTovarnaKanonizuje() = vAdresari { a ->
        kopieObnovy(a)
        val odkaz = "$a-odkaz"
        assertEquals(0, platform.posix.symlink(a, odkaz))
        try {
            IosDriverFactory(odkaz).otevriObnovu(s, spravaObnovy()).close()
            val e = assertFailsWith<SqliteKodException> { DriverObnovyIos.otevri(tmp(odkaz)) }
            assertEquals(KodSqlite.CANTOPEN, e.kod and 0xFF)
        } finally {
            platform.posix.unlink(odkaz)
        }
    }

    /** Prázdný soubor (0 B) je pro SQLite prázdná DB: založení schématu je v obnově zakázané. */
    @Test
    fun prazdnySouborSeNezalozi() = vAdresari { a ->
        platforma.zapis(tmp(a), ByteArray(0))
        ocekavejVyjimku<ZalozeniZakazanoException> { IosDriverFactory(a).otevriObnovu(s, spravaObnovy()) }
        assertEquals(emptyList(), pomocne(a))
        // založení se vrátilo celé: v souboru není žádný objekt schématu
        val objektu = DriverObnovyIos.otevri(tmp(a)).pouzij { d -> d.dotazLong("SELECT count(*) FROM sqlite_master") }
        assertEquals(0L, objektu)
        assertEquals(emptyList(), pomocne(a))
        bezZamku(tmp(a))
    }

    @Test
    fun poskozenySouborSeOdmitneAZavre() = vAdresari { a ->
        // a) nesmyslné bajty (ne SQLite)
        platforma.zapis(tmp(a), deterministickeBajty(8192, 7))
        val e = ocekavejVyjimku<SqliteKodException> { IosDriverFactory(a).otevriObnovu(s, spravaObnovy()) }
        assertEquals(KodSqlite.NOTADB, e.kod and 0xFF)
        assertEquals(setOf(tmpNazev), platforma.vypis(a))
        // b) platná hlavička SQLite, zničené stránky (schéma i data)
        kopieObnovy(a)
        val b = platforma.cti(tmp(a))
        val zniceno = b.copyOf().also { deterministickeBajty(b.size - 100, 11).copyInto(it, 100) }
        platforma.zapis(tmp(a), zniceno)
        val e2 = ocekavejVyjimku<SqliteKodException> { IosDriverFactory(a).otevriObnovu(s, spravaObnovy()) }
        assertTrue(e2.kod and 0xFF in setOf(KodSqlite.CORRUPT, KodSqlite.NOTADB), "kód ${e2.kod}")
        assertEquals(emptyList(), pomocne(a))
    }

    @Test
    fun novejsiSchemaSeOdmitneBezZamkuAZbytku() = vAdresari { a ->
        kopieObnovy(a) { db -> check(exec(db, "PRAGMA user_version = $FALESNA_VERZE") == 0) }
        val e = ocekavejVyjimku<NovejsiSchemaException> { IosDriverFactory(a).otevriObnovu(s, spravaObnovy()) }
        assertEquals(FALESNA_VERZE, e.verzeVDb)
        assertEquals(emptyList(), pomocne(a))
        bezZamku(tmp(a))
    }

    @Test
    fun opakovaneZavreniAPouzitiPoZavreni() = vAdresari { a ->
        zalozSqlite(tmp(a), "CREATE TABLE t (a INTEGER)")
        val d = DriverObnovyIos.otevri(tmp(a))
        assertEquals(1L, d.execute(null, "INSERT INTO t VALUES (1)", 0).value)
        d.close()
        d.close()
        val e = assertFailsWith<IllegalStateException> { d.exec("INSERT INTO t VALUES (2)") }
        assertFalse(e is SqliteKodException, "po zavření chyba programu, ne volání SQLite: $e")
        assertFailsWith<IllegalStateException> { d.dotazLong("SELECT count(*) FROM t") }
        assertFailsWith<IllegalStateException> { d.newTransaction() }
        assertNull(d.currentTransaction())
        // poslední spojení zavřené: WAL zkontrolovaný do souboru (nejvýš prázdný `-wal`), zámek uvolněný
        assertEquals(emptyList(), pomocne(a))
        bezZamku(tmp(a))
        DriverObnovyIos.otevri(tmp(a)).pouzij { d2 -> assertEquals(1L, d2.dotazLong("SELECT count(*) FROM t")) }
    }

    @Test
    fun transakceVnoreneAChybaCommitu() = vAdresari { a ->
        zalozSqlite(
            tmp(a),
            "CREATE TABLE r (id INTEGER PRIMARY KEY)",
            "CREATE TABLE c (r_id INTEGER REFERENCES r (id) DEFERRABLE INITIALLY DEFERRED)",
        )
        DriverObnovyIos.otevri(tmp(a)).pouzij { d ->
            assertEquals(1L, d.dotazLong("PRAGMA foreign_keys"))
            // chyba ve vnořené transakci vrátí i vnější
            assertFailsWith<IllegalArgumentException> {
                vTransakci(d) {
                    d.exec("INSERT INTO r VALUES (1)")
                    vTransakci(d) {
                        d.exec("INSERT INTO r VALUES (2)")
                        throw IllegalArgumentException("vnitřní")
                    }
                }
            }
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM r"))
            assertNull(d.currentTransaction())
            // COMMIT selže na odloženém cizím klíči: transakce se vrátí, spojení v ní nezůstane
            val e = ocekavejVyjimku<SqliteKodException> { vTransakci(d) { d.exec("INSERT INTO c VALUES (5)") } }
            assertEquals(KodSqlite.CONSTRAINT, e.kod and 0xFF)
            assertNull(d.currentTransaction())
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM c"))
            // další transakce projde (BEGIN by uvnitř visící transakce selhal)
            vTransakci(d) {
                d.exec("INSERT INTO r VALUES (5)")
                d.exec("INSERT INTO c VALUES (5)")
            }
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM c"))
        }
    }

    @Test
    fun vazbyAKurzorBezZtraty() = vAdresari { a ->
        zalozSqlite(tmp(a), "CREATE TABLE v (s TEXT, b BLOB, l INTEGER, r REAL, z INTEGER)")
        val text = "Příliš žluťoučký kůň 🐎\u0000za NUL"
        DriverObnovyIos.otevri(tmp(a)).pouzij { d ->
            val sql = "INSERT INTO v VALUES (?, ?, ?, ?, ?)"
            d.execute(null, sql, 5) {
                bindString(0, text)
                bindBytes(1, byteArrayOf(0, -1, 127))
                bindLong(2, Long.MIN_VALUE)
                bindDouble(3, -0.5)
                bindBoolean(4, true)
            }
            d.execute(null, sql, 5) {
                bindString(0, "")
                bindBytes(1, ByteArray(0))
                bindLong(2, Long.MAX_VALUE)
                bindDouble(3, 0.0)
                bindBoolean(4, false)
            }
            d.execute(null, sql, 5) {
                bindString(0, null)
                bindBytes(1, null)
                bindLong(2, null)
                bindDouble(3, null)
                bindBoolean(4, null)
            }
            val radky = d.executeQuery(
                null,
                "SELECT s, b, l, r, z, typeof(b) || ',' || length(CAST(s AS BLOB)) FROM v ORDER BY rowid",
                { c ->
                    val v = mutableListOf<Radek>()
                    while (c.next().value) {
                        v += Radek(
                            c.getString(0),
                            c.getBytes(1),
                            c.getLong(2),
                            c.getDouble(3),
                            c.getBoolean(4),
                            c.getString(5),
                        )
                    }
                    QueryResult.Value(v)
                },
                0,
            ).value
            assertEquals(3, radky.size)
            val (r1, r2, r3) = radky
            assertEquals(text, r1.s, "UTF-8 i NUL uvnitř")
            assertEquals("blob,${text.encodeToByteArray().size}", r1.typ)
            assertContentEquals(byteArrayOf(0, -1, 127), r1.b)
            assertEquals(Long.MIN_VALUE, r1.l)
            assertEquals(-0.5, r1.r)
            assertEquals(true, r1.z)
            assertEquals("", r2.s)
            assertContentEquals(ByteArray(0), r2.b, "prázdný BLOB není NULL")
            assertEquals("blob,0", r2.typ)
            assertEquals(Long.MAX_VALUE, r2.l)
            assertEquals(false, r2.z)
            assertNull(r3.s)
            assertNull(r3.b)
            assertNull(r3.l)
            assertNull(r3.r)
            assertNull(r3.z)
            assertNull(r3.typ, "NULL || … = NULL")
        }
    }

    /**
     * Kopie obnovy ve WAL s indexem v paměti (`EXCLUSIVE`, bez `-shm`); po [DriverFactory.vratZurnalDoZakladu]
     * a zavření v adresáři zůstane jen soubor kopie v režimu `DELETE`, zápis je v něm a zámek je volný.
     */
    @Test
    fun poNavratuZWaluNezustaneWalAniShm() = vAdresari { a ->
        kopieObnovy(a)
        val f = IosDriverFactory(a)
        val d = f.otevriObnovu(s, spravaObnovy())
        try {
            assertEquals("wal", d.dotazString("PRAGMA journal_mode"))
            assertEquals("exclusive", d.dotazString("PRAGMA locking_mode"))
            assertEquals(2L, d.dotazLong("PRAGMA synchronous"))
            assertEquals(1L, d.dotazLong("PRAGMA recursive_triggers"))
            assertEquals(1L, d.dotazLong("PRAGMA fullfsync"))
            assertEquals(1L, d.dotazLong("PRAGMA checkpoint_fullfsync"))
            d.exec("CREATE TABLE test_po_obnove (a INTEGER)")
            d.exec("INSERT INTO test_po_obnove VALUES (42)")
            val soubory = platforma.vypis(a)
            assertTrue("$tmpNazev-wal" in soubory, "zápis jde do WAL: $soubory")
            assertFalse("$tmpNazev-shm" in soubory, "EXCLUSIVE: index WAL v paměti: $soubory")
            f.vratZurnalDoZakladu(d)
        } finally {
            d.close()
        }
        assertEquals(setOf(tmpNazev), platforma.vypis(a))
        val hlavicka = platforma.cti(tmp(a))
        assertEquals(listOf<Byte>(1, 1), listOf(hlavicka[18], hlavicka[19]), "režim žurnálu DELETE v hlavičce")
        bezZamku(tmp(a))
        assertEquals(setOf(tmpNazev), platforma.vypis(a))
        DriverObnovyIos.otevri(tmp(a)).pouzij { d2 ->
            assertEquals(42L, d2.dotazLong("SELECT a FROM test_po_obnove"))
        }
    }

    /**
     * Po návratu do `DELETE` (iOS: `locking_mode = NORMAL` a čtení uvolní zámek) nezůstane `-journal` už **před**
     * zavřením: v `EXCLUSIVE` se rollback žurnál chová jako `PERSIST` a výměna by kopii odmítla.
     */
    @Test
    fun poNavratuZurnaluNezustaneJournal() = vAdresari { a ->
        kopieObnovy(a)
        val f = IosDriverFactory(a)
        val d = f.otevriObnovu(s, spravaObnovy())
        try {
            d.exec("CREATE TABLE test_zurnal (a INTEGER)")
            f.vratZurnalDoZakladu(d)
            assertEquals("delete", d.dotazString("PRAGMA journal_mode"))
            assertEquals("normal", d.dotazString("PRAGMA locking_mode"))
            // hned po návratu (bez dalšího zápisu): zámek uvolnilo čtení v uvolniZamek, -journal je pryč
            assertEquals(emptyList(), platforma.vypis(a).filter { it != tmpNazev }, "pomocné soubory po návratu")
            // zápis v režimu DELETE po uvolnění zámku: žurnál se po transakci smaže
            d.exec("INSERT INTO test_zurnal VALUES (1)")
            assertEquals(emptyList(), platforma.vypis(a).filter { it != tmpNazev }, "pomocné soubory před zavřením")
        } finally {
            d.close()
        }
        assertEquals(setOf(tmpNazev), platforma.vypis(a))
    }

    /**
     * Drift `fullfsync`/`checkpoint_fullfsync = OFF` na kopii obnovy (jediné spojení [DriverObnovyIos]): zápisová
     * transakce s kontrolou továrny (jako `PripravaObnovy`) ho zjistí, `obnovPragmy` ho na kopii obnoví a blok
     * proběhne právě jednou; bez obnovy se nic nezapíše (`NeshodaPragmatZapisException`).
     */
    @Test
    fun driftFullfsyncNaKopiiObnovi() {
        for (pragma in PragmyDb.FULLFSYNC.keys) {
            vAdresari { a ->
                kopieObnovy(a)
                val f = IosDriverFactory(a)
                f.otevriObnovu(s, spravaObnovy()).pouzij { d ->
                    assertEquals(emptyList(), PragmyDb.over(d, f.ocekavanePragmy), "po otevření kopie: $pragma")
                    val pred = assertNotNull(d.dotazLong("SELECT count(*) FROM udalost"))
                    d.exec("PRAGMA $pragma = OFF")
                    assertEquals(listOf(NeshodaPragmy(pragma, "1", "0")), PragmyDb.over(d, f.ocekavanePragmy), pragma)
                    var obnoveno = 0
                    var bloku = 0
                    val z = ZapisDb(d, pokladnaDb(d), {
                        obnoveno++
                        f.obnovPragmy(it)
                    }, branaKopie(a), PragmyDb.kontrola(f))
                    z.zapisovaTransakce {
                        bloku++
                        udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                    }
                    assertEquals(1, obnoveno, pragma)
                    assertEquals(1, bloku, pragma)
                    assertEquals(1L, d.dotazLong("PRAGMA $pragma"), pragma)
                    assertEquals(emptyList(), PragmyDb.over(d, f.ocekavanePragmy), pragma)
                    assertEquals(pred + 1, d.dotazLong("SELECT count(*) FROM udalost"), pragma)
                    // obnova pragmat nezměnila režim kopie (WAL s indexem v paměti do vratZurnalDoZakladu)
                    assertEquals("wal", d.dotazString("PRAGMA journal_mode"), pragma)
                    assertEquals("exclusive", d.dotazString("PRAGMA locking_mode"), pragma)
                }
            }
        }
        vAdresari { a ->
            kopieObnovy(a)
            val f = IosDriverFactory(a)
            f.otevriObnovu(s, spravaObnovy()).pouzij { d ->
                val pred = d.dotazLong("SELECT count(*) FROM udalost")
                d.exec("PRAGMA fullfsync = OFF")
                var bloku = 0
                val z = ZapisDb(d, pokladnaDb(d), { /* obnova selže potichu */ }, branaKopie(a), PragmyDb.kontrola(f))
                val e = assertFailsWith<NeshodaPragmatZapisException> {
                    z.zapisovaTransakce {
                        bloku++
                        udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                    }
                }
                assertEquals(listOf("fullfsync"), e.neshody.map { it.pragma })
                assertEquals(0, bloku)
                assertEquals(pred, d.dotazLong("SELECT count(*) FROM udalost"))
                assertNull(d.currentTransaction())
            }
        }
    }

    private fun branaKopie(a: String) = BranaDb(Odkladani(platforma.uloziste(a).upravy, s, { 0 }))

    /** Zpevnění nedůvěryhodné kopie (`trusted_schema = 0`, `cell_size_check`, `mmap_size = 0`); triggery platí dál. */
    @Test
    fun pragmyNeduveryhodneATriggeryPlati() = vAdresari { a ->
        kopieObnovy(a)
        IosDriverFactory(a).otevriObnovu(s, spravaObnovy()).pouzij { d ->
            assertEquals(0L, d.dotazLong("PRAGMA trusted_schema"))
            assertEquals(1L, d.dotazLong("PRAGMA cell_size_check"))
            assertEquals(0L, d.dotazLong("PRAGMA mmap_size"))
            // trigger pokladna_z_audit_insert odmítne pokladnu bez auditu, s auditem (TestDb) projde
            val e = assertFailsWith<SqliteKodException> { d.exec(POKLADNA_BEZ_AUDITU) }
            assertEquals(KodSqlite.CONSTRAINT, e.kod and 0xFF)
            TestDb(d, pg).pokladna()
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM pokladna"))
        }
    }

    /** Víc příkazů v jednom SQL se odmítne a nic z nich se neprovede; bílé znaky za příkazem projdou. */
    @Test
    fun viceprikazovySqlSeOdmitne() = vAdresari { a ->
        kopieObnovy(a)
        DriverObnovyIos.otevri(tmp(a)).pouzij { d ->
            assertFailsWith<IllegalArgumentException> { d.exec("CREATE TABLE x1 (a); CREATE TABLE x2 (a)") }
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM sqlite_master WHERE name IN ('x1', 'x2')"))
            d.exec("CREATE TABLE x3 (a);  ")
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM sqlite_master WHERE name = 'x3'"))
        }
    }

    private companion object {
        const val POKLADNA_BEZ_AUDITU = "INSERT INTO pokladna (id, eic_popl, id_jednotky, id_pokl, cislo_zarizeni, " +
            "mezni_doba_ms, zmeneno) VALUES (1, 'CZ1212121218', 1, 'pokl-1', 0, 2000, 1800000000)"
    }
}
