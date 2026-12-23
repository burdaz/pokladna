package cz.ok3nko.pokladna.core.uctenka

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.Odkladani
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SqliteKodException
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pokladnaDb
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import kotlinx.coroutines.test.runTest
import kotlin.concurrent.Volatile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Chyba SQLite při čtení klíče vzhledu (docs/51 kap. 4.3 × docs/16 fail-closed): „vzhled nikdy nezpůsobí chybu
 * vydání“ smí znamenat jen neplatnou hodnotu, ne spolknutou chybu databáze. Poškození (`SQLITE_CORRUPT`) musí
 * dojít k [BranaDb.hlidej], a chyba, po které SQLite sám vrátí transakci (`SQLITE_IOERR`), nesmí rozbít atomicitu
 * zápisu vydání.
 */
class VzhledChybaCteniDbTest {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    /** Driver, který na čtení klíče z `nastaveni` hodí chybu s kódem [kod] (po zapnutí [selze]). */
    private class ChybaNastaveni(val d: SqlDriver) : SqlDriver by d {
        @Volatile
        var selze: Int? = null

        @Volatile
        var vraceniTransakce = false

        var cteni = 0

        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<R> {
            val kod = selze
            if (kod != null && "FROM nastaveni WHERE klic" in sql) {
                cteni++
                // SQLite po SQLITE_IOERR (FULL, NOMEM, BUSY) vrátí transakci sám (ZapisDb.transakceSPuvodniVyjimkou)
                if (vraceniTransakce) d.execute(null, "ROLLBACK", 0)
                throw SqliteKodException(kod)
            }
            return d.executeQuery(identifier, sql, mapper, parameters, binders)
        }
    }

    private class Sestava(
        val p: DbPripravaUctenek,
        val w: ChybaNastaveni,
        val brana: BranaDb,
        val evidence: EvidenceUctenekDb,
        val vzhled: VzhledUctenkyDb,
    )

    private fun sestava(cistVzhled: Boolean = true): Sestava {
        val prostredi = EetEnvironment.PLAYGROUND
        val adresar = platforma.novyAdresar()
        val d = otevriDb(platforma.tovarna(adresar), parametry(prostredi))
        uklid += {
            d.close()
            platforma.smaz(adresar)
        }
        val w = ChybaNastaveni(d)
        val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry(prostredi).soubor, { 0 }))
        // jako po otevření core: v režimu otevírání by brána poškození jen poznamenala a zdraví zůstalo OK
        brana.spust { }
        val db = pokladnaDb(w)
        val zapis = ZapisDb(w, db, { }, brana)
        // fixtury jdou přímo na skutečný driver (TestDb), služby přes obal
        val p = DbPripravaUctenek(TestDb(d, prostredi), zapis, brana, prostredi)
        return Sestava(
            p,
            w,
            brana,
            EvidenceUctenekDb(zapis, db, brana, cistVzhled = cistVzhled),
            VzhledUctenkyDb(zapis, db, brana, RezimDb.PLNY, { CAS }),
        )
    }

    @Test
    fun kontrolaVydaniCteNastaveniJenKvuliVzhledu() = runTest {
        // bez čtení vzhledu (zkouška) vydání `nastaveni` nečte vůbec: chyba v testech níže je opravdu čtení vzhledu
        val s = sestava(cistVzhled = false)
        val t = s.p.trzba()
        s.w.selze = KodSqlite.CORRUPT
        assertIs<VysledekUctenky.Ok<Vydani>>(s.evidence.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null))
        assertEquals(0, s.w.cteni)
        assertEquals(ZdraviDb.OK, s.brana.zdravi.value)
    }

    /**
     * PADÁ (nález): `nactiVzhled` (VzhledUctenkyDb.kt) chytá každou `Exception`, takže `SQLITE_CORRUPT` při čtení
     * klíče se nedostane k `BranaDb.hlidej`; poškození DB se nenahlásí a vydání pokračuje jako u neplatné hodnoty.
     */
    @Test
    fun korupcePriCteniVzhleduSeNahlasiJakoPoskozeniDb() = runTest {
        val s = sestava()
        val t = s.p.trzba()
        s.w.selze = KodSqlite.CORRUPT
        val v = s.evidence.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null)
        assertEquals(1, s.w.cteni)
        assertEquals(ZdraviDb.POSKOZENA, s.brana.zdravi.value, "poškození DB nesmí zůstat skryté (výsledek $v)")
        assertIs<VysledekUctenky.DbNedostupna>(v)
    }

    /** PADÁ (nález): totéž pro `VzhledUctenkyService.nacti`. */
    @Test
    fun korupcePriNacteniVzhleduVeSluzbeSeNahlasi() = runTest {
        val s = sestava()
        s.w.selze = KodSqlite.CORRUPT
        val v = s.vzhled.nacti()
        assertEquals(ZdraviDb.POSKOZENA, s.brana.zdravi.value, "poškození DB nesmí zůstat skryté (výsledek $v)")
        assertIs<VysledekVzhledu.DbNedostupna>(v)
    }

    /**
     * PADÁ (nález): po `SQLITE_IOERR`, po kterém SQLite transakci sám vrátí, `nactiVzhled` chybu spolkne a zápis
     * vydání proběhne mimo transakci (autocommit). Vydání musí být atomické: buď `Ok` a záznam, nebo chyba a žádný
     * záznam.
     */
    @Test
    fun ioChybaSVracenimTransakceNerozbijeAtomicituVydani() = runTest {
        val s = sestava()
        val t = s.p.trzba()
        s.w.selze = KodSqlite.IOERR
        s.w.vraceniTransakce = true
        val v = s.evidence.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null)
        s.w.selze = null
        val zaznamu = s.p.t.pocet("vydana_uctenka")
        val atomicke = (v is VysledekUctenky.Ok && zaznamu == 1L) || (v !is VysledekUctenky.Ok && zaznamu == 0L)
        assertTrue(atomicke, "výsledek $v, záznamů vydání $zaznamu")
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
