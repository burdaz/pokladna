package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment

/**
 * Správa verze schématu nezávislá na platformě (D1 A). iOS a JVM ji volají přes [SpravaVerze],
 * Android přes `SupportSQLiteOpenHelper.Callback` (helper verzi vynucuje sám).
 */
internal interface SpravaSchematu {
    /** Verze schématu v kódu (`PokladnaDb.Schema.version`). */
    val verze: Long

    /** Prostředí, pro které správa zakládá `db_info`; `null` = správa bez `db_info` (jen testy). */
    val prostredi: EetEnvironment?

    /**
     * Háček před migrací (snímek `VACUUM INTO`), **mimo transakci**, jen pro `0 < z < na`.
     * MUSÍ být idempotentní: Android ho při opakovaném otevření může volat 2× (O5).
     */
    fun predMigraci(driver: SqlDriver, z: Long, na: Long)

    /** Založení prázdné DB; volá se uvnitř transakce volajícího po [overPrazdneSchema]. */
    fun zaloz(driver: SqlDriver)

    /** Migrace; volá se uvnitř transakce volajícího. */
    fun migruj(driver: SqlDriver, z: Long, na: Long)

    /** DB má novější schéma, než zná kód. */
    fun novejsi(z: Long, na: Long): Nothing
}

/** Založení DB z [ParametryDb]: `db_info` vzniká ze stejného prostředí jako název souboru (O3). */
internal class ZalozeniDb(private val p: ParametryDb) : SpravaSchematu {
    override val verze: Long get() = PokladnaDb.Schema.version

    override val prostredi: EetEnvironment get() = p.prostredi

    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) = Unit // PR 1: v1 je jediná verze

    override fun zaloz(driver: SqlDriver) {
        PokladnaDb.Schema.create(driver)
        pokladnaDb(driver).dbInfoQueries.vlozit(p.prostredi.kodDb, p.rezim.kod, p.instalace, p.vytvoreno)
    }

    override fun migruj(driver: SqlDriver, z: Long, na: Long) = throw MigraceException(z, na, IllegalStateException("migrace bez snímku"))

    override fun novejsi(z: Long, na: Long): Nothing = throw NovejsiSchemaException(z, na)
}

/**
 * Společná správa `user_version` pro iOS (`NO_VERSION_CHECK`) a JVM.
 *
 * `user_version` se čte mimo transakci (rozhodnutí o snímku před migrací) a **znovu uvnitř
 * transakce**, kde se zakládá nebo migruje. Transakce driverů jsou `BEGIN` (DEFERRED; SQLiter ani
 * `JdbcSqliteDriver` jiný režim pro jednu transakci nenabízí). Ve WAL to stačí: čtení uvnitř
 * transakce určí snímek a pokud mezitím jiné spojení zapsalo, první zápis skončí
 * `SQLITE_BUSY_SNAPSHOT` – souběžné otevření tedy DB nezaloží dvakrát, nanejvýš selže.
 */
internal object SpravaVerze {
    fun proved(driver: SqlDriver, s: SpravaSchematu) {
        val z = userVersion(driver)
        over(z, s)
        if (z == s.verze) return
        if (z > 0L) s.predMigraci(driver, z, s.verze) // mimo transakci (VACUUM INTO), jen 0 < z < na
        vTransakci(driver) {
            val zt = userVersion(driver)
            over(zt, s)
            when {
                zt == s.verze -> Unit // mezitím založilo nebo migrovalo jiné spojení
                zt == 0L -> {
                    overPrazdneSchema(driver)
                    s.zaloz(driver)
                    nastavUserVersion(driver, s.verze)
                }
                else -> {
                    s.migruj(driver, zt, s.verze)
                    nastavUserVersion(driver, s.verze)
                }
            }
        }
    }

    private fun over(z: Long, s: SpravaSchematu) {
        if (z < 0L) throw PoskozenaDbException(DuvodPoskozeni.ZAPORNA_VERZE)
        if (z > s.verze) s.novejsi(z, s.verze)
    }

    fun userVersion(driver: SqlDriver): Long = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA user_version",
        mapper = { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
        parameters = 0,
    ).value ?: error("PRAGMA user_version nevrátila hodnotu")

    private fun nastavUserVersion(driver: SqlDriver, verze: Long) {
        driver.execute(identifier = null, sql = "PRAGMA user_version = $verze", parameters = 0)
    }
}

/**
 * Před založením (`user_version = 0`) musí být `sqlite_master` prázdné, kromě `android_metadata`
 * (zakládá ji Android framework při otevření). Jinak jde o cizí soubor nebo vynulovanou verzi.
 */
internal fun overPrazdneSchema(driver: SqlDriver) {
    val objektu = driver.executeQuery(
        identifier = null,
        sql = "SELECT count(*) FROM sqlite_master WHERE NOT (type = 'table' AND name = 'android_metadata')",
        mapper = { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
        parameters = 0,
    ).value ?: 0L
    if (objektu > 0L) throw PoskozenaDbException(DuvodPoskozeni.NEPRAZDNE_SCHEMA)
}

/** Blok v transakci driveru (výjimka = ROLLBACK a předání dál). */
internal fun <T> vTransakci(driver: SqlDriver, blok: () -> T): T =
    object : TransacterImpl(driver) {}.transactionWithResult { blok() }
