@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.kermit.Logger
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.JournalMode
import co.touchlab.sqliter.NO_VERSION_CHECK
import co.touchlab.sqliter.SynchronousFlag
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.coroutines.cancellation.CancellationException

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
            ochran()
            d
        }

    /**
     * Dočasná kopie obnovy `soubor.obnovaTmp` (docs/43 kap. 2.4 krok 5, docs/53 kap. 4.2): stejné pragmy, správa verze
     * a ochrana souborů jako [otevri], ale [DriverObnovyIos] s jediným spojením, aby výchozí
     * [DriverFactory.vratZurnalDoZakladu] mohl přepnout WAL zpět (čtecí spojení SQLiteru by to zablokovalo). Soubor
     * musí existovat (zapsal ho `UpravySouboruIos.zapisProudove`). [priPoskozeni] se jako v [otevri] nepoužívá.
     * Adresář přes `realpath` (`/var` → `/private/var`), driver otevírá s `NOFOLLOW`.
     */
    override fun otevriObnovu(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        DriverObnovyIos.otevri("${kanonicky(adresar)}/${soubor.obnovaTmp.nazev}").zavritPriChybe { d ->
            SpravaVerze.proved(d, sprava)
            ochran()
            d
        }

    /** Výchozí návrat do `DELETE`, u kopie obnovy navíc uvolnění výhradního zámku, aby nezůstal `-journal`. */
    override fun vratZurnalDoZakladu(driver: SqlDriver) {
        super.vratZurnalDoZakladu(driver)
        (driver as? DriverObnovyIos)?.uvolniZamek()
    }

    /**
     * Po každém otevření driveru (i hned po prvním založení adresáře): CUFUA na adresář a soubory DB, vyloučení
     * ze zálohy (docs/52 kap. 5.2, Q11 A). Selhání otevření nezastaví (log a příznak pro sondu dělá ochrana).
     */
    private fun ochran() {
        try {
            OchranaSouboruIos.zajistiSoubory(adresar)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Logger.withTag(Tagy.DB).w { "Ochrana souborů DB: výjimka ${e::class.simpleName}" }
        }
    }
}
