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

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver =
        vytvorDriver("jdbc:sqlite:" + File(adresar, soubor.nazev).absolutePath, Properties().apply { putAll(pragmy) })
            .zavritPriChybe { d ->
                SpravaVerze.proved(d, sprava)
                d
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

/** [SouboryDb] nad `java.io.File` (jen čtení). */
internal class SouboryDbFile(private val adresar: File) : SouboryDb {
    override fun velikost(nazev: String): Long? = File(adresar, nazev).let { if (it.exists()) it.length() else null }

    override fun ctiZacatek(nazev: String, n: Int): ByteArray = File(adresar, nazev).inputStream().use { vstup ->
        val b = ByteArray(n)
        var precteno = 0
        while (precteno < n) {
            val r = vstup.read(b, precteno, n - precteno)
            if (r < 0) break
            precteno += r
        }
        b.copyOf(precteno)
    }
}
