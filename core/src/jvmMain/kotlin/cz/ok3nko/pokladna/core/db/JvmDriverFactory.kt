package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

/**
 * JVM (testy, nástroje): `JdbcSqliteDriver` (xerial) má na každé vlákno vlastní spojení, které se
 * mimo transakci po příkazu zavře. Pragmy proto jdou jen přes [Properties] – xerial je aplikuje
 * při každém otevření spojení (klíče = názvy pragmat; `SQLiteConfig` je jen v runtime scope).
 * URL vzniká jen z adresáře a názvu z enumu (B5).
 */
internal class JvmDriverFactory(
    private val adresar: File,
    private val pragmy: Map<String, String> = VYCHOZI,
    private val vytvorDriver: (String, Properties) -> SqlDriver = { url, props -> JdbcSqliteDriver(url, props) },
) : DriverFactory {
    override val soubory: SouboryDb = SouboryDbFile(adresar)

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        otevriNazev(soubor.nazev, sprava)

    override fun otevriObnovu(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        otevriNazev(soubor.obnovaTmp.nazev, sprava)

    private fun otevriNazev(nazev: String, sprava: SpravaSchematu): SqlDriver =
        vytvorDriver("jdbc:sqlite:" + File(adresar, nazev).absolutePath, Properties().apply { putAll(pragmy) })
            .zavritPriChybe { d ->
                SpravaVerze.proved(d, sprava)
                d
            }

    /** Spojení vznikají z [Properties]; pragmy se provedou na aktuálním spojení vlákna (D2 = B1). */
    override fun obnovPragmy(driver: SqlDriver) {
        for (sql in listOf("PRAGMA foreign_keys = ON", "PRAGMA recursive_triggers = ON", "PRAGMA synchronous = FULL")) {
            driver.execute(null, sql, 0)
        }
    }

    companion object {
        val VYCHOZI: Map<String, String> = mapOf(
            "foreign_keys" to "true",
            "recursive_triggers" to "true",
            "synchronous" to "FULL",
            "journal_mode" to "WAL",
            "busy_timeout" to "5000",
        )
    }
}
