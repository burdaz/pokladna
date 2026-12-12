package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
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

/**
 * [SouboryDb] nad `java.nio.file` (jen čtení). Chyba přístupu je výjimka, ne „neexistuje“ / 0 B.
 * Stejná třída je v `jvmMain` i `androidMain` (vlastní sdílená zdrojová sada JVM + Android by
 * vypnula výchozí hierarchii KMP; při změně upravit obě kopie).
 */
internal class SouboryDbFile(private val adresar: File) : SouboryDb {
    override fun velikost(nazev: String): Long? = try {
        Files.readAttributes(File(adresar, nazev).toPath(), BasicFileAttributes::class.java).size()
    } catch (_: NoSuchFileException) {
        null
    }

    override fun ctiZacatek(nazev: String, n: Int): ByteArray =
        Files.newInputStream(File(adresar, nazev).toPath()).use { vstup ->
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
