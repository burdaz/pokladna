@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.JournalMode
import co.touchlab.sqliter.NO_VERSION_CHECK
import co.touchlab.sqliter.SynchronousFlag
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * iOS: `NativeSqliteDriver` nad SQLiter. SQLiter nastaví z [DatabaseConfiguration.Extended]
 * `foreign_keys`, `recursive_triggers` a `synchronous` na **každém** novém spojení.
 * Verzi neřídí SQLiter (`NO_VERSION_CHECK`; nemá `downgrade` a create/upgrade spouští sám, O1),
 * ale společná [SpravaVerze]. `fullfsync` (O4 v docs/16) se v PR 1 nenastavuje.
 *
 * **Logger SQLiteru je tichý ([TichyLoggerSqliteru]).** Výchozí logger SQLiteru vypisuje každou
 * chybu (i očekávané `SQLITE_CONSTRAINT`, např. `UzBezi`) s plným symbolizovaným stack trace:
 * je to pomalé (diferenciální test O11 na iOS simulátoru trval přes 1000 s), zahlcuje log
 * zařízení a stack trace do něj zbytečně nese vnitřnosti.
 * Výjimka se i tak vyhodí volajícímu; skrývá se jen výpis. Výjimka jde volajícímu (mapuje ji
 * `MapovaniVyjimek`); kde ji core zachytí, zapíše Kermit jen typ a kód SQLite, nikdy zprávu
 * (nese SQL a texty RAISE).
 *
 * @param adresar absolutní cesta k adresáři DB (povinná, B3)
 */
internal class IosDriverFactory(private val adresar: String) : DriverFactory {
    override val soubory: SouboryDb = SouboryDbIos(adresar)

    /** Pragmy mimo transakci = zapisovací spojení SQLiteru (D2 = B1, docs/22 kap. 10). */
    override fun obnovPragmy(driver: SqlDriver) {
        for (sql in listOf("PRAGMA foreign_keys = ON", "PRAGMA recursive_triggers = ON", "PRAGMA synchronous = FULL")) {
            driver.execute(null, sql, 0)
        }
    }

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        NativeSqliteDriver(
            DatabaseConfiguration(
                name = soubor.nazev,
                version = NO_VERSION_CHECK,
                create = {},
                journalMode = JournalMode.WAL,
                loggingConfig = DatabaseConfiguration.Logging(logger = TichyLoggerSqliteru),
                extendedConfig = DatabaseConfiguration.Extended(
                    foreignKeyConstraints = true,
                    recursiveTriggers = true,
                    synchronousFlag = SynchronousFlag.FULL,
                    basePath = adresar,
                ),
            ),
            maxReaderConnections = 1,
        ).zavritPriChybe { d ->
            SpravaVerze.proved(d, sprava)
            d
        }
}
