package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/**
 * Správa verze schématu nezávislá na platformě (D1 A). iOS a JVM ji volají přes [SpravaVerze],
 * Android přes `SupportSQLiteOpenHelper.Callback` (helper verzi vynucuje sám).
 */
internal interface SpravaSchematu {
    /** Verze schématu v kódu (`PokladnaDb.Schema.version`). */
    val verze: Long

    /**
     * Háček před migrací (snímek `VACUUM INTO`), **mimo transakci**, jen pro `0 < z < na`.
     * MUSÍ být idempotentní: Android ho při opakovaném otevření může volat 2× (O5).
     */
    fun predMigraci(driver: SqlDriver, z: Long, na: Long)

    /** Založení prázdné DB; volá se uvnitř transakce volajícího. */
    fun zaloz(driver: SqlDriver)

    /** Migrace; volá se uvnitř transakce volajícího. */
    fun migruj(driver: SqlDriver, z: Long, na: Long)

    /** DB má novější schéma, než zná kód. */
    fun novejsi(z: Long, na: Long): Nothing
}

/** Založení DB z [ParametryDb]: `db_info` vzniká ze stejného prostředí jako název souboru (O3). */
internal class ZalozeniDb(private val p: ParametryDb) : SpravaSchematu {
    override val verze: Long get() = PokladnaDb.Schema.version

    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) = Unit // PR 1: v1 je jediná verze

    override fun zaloz(driver: SqlDriver) {
        PokladnaDb.Schema.create(driver)
        PokladnaDb(driver).dbInfoQueries.vlozit(p.prostredi.name, p.rezim.name, p.instalace, p.vytvoreno)
    }

    override fun migruj(driver: SqlDriver, z: Long, na: Long) = throw MigraceNepodporovanaException(z, na)

    override fun novejsi(z: Long, na: Long): Nothing = throw NovejsiSchemaException(z, na)
}

/** Společná správa `user_version` pro iOS (`NO_VERSION_CHECK`) a JVM. */
internal object SpravaVerze {
    fun proved(driver: SqlDriver, s: SpravaSchematu) {
        val z = userVersion(driver)
        when {
            z > s.verze -> s.novejsi(z, s.verze)
            z == 0L -> vTransakci(driver) {
                s.zaloz(driver)
                nastavUserVersion(driver, s.verze)
            }
            z < s.verze -> {
                s.predMigraci(driver, z, s.verze) // mimo transakci (VACUUM INTO)
                vTransakci(driver) {
                    s.migruj(driver, z, s.verze)
                    nastavUserVersion(driver, s.verze)
                }
            }
        }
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

/** Blok v transakci driveru (výjimka = ROLLBACK a předání dál). */
internal fun <T> vTransakci(driver: SqlDriver, blok: () -> T): T =
    object : TransacterImpl(driver) {}.transactionWithResult { blok() }
