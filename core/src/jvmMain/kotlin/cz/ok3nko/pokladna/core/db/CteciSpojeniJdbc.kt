package cz.ok3nko.pokladna.core.db

import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Čtení jen pro čtení přes JDBC (xerial): `open_mode` = `SQLITE_OPEN_READONLY` (= `SQLiteConfig.setReadOnly`,
 * `SQLiteConfig` je jen v runtime scope), bez pragmat a správy schématu.
 */
internal class CteciSpojeniJdbc(cesta: String) : CteciSpojeni {
    private val c: Connection = DriverManager.getConnection(
        "jdbc:sqlite:$cesta",
        Properties().apply {
            put("open_mode", "1")
        },
    )

    override fun dotaz(sql: String): List<List<String?>> = c.createStatement().use { st ->
        st.executeQuery(sql).use { rs ->
            val n = rs.metaData.columnCount
            buildList { while (rs.next()) add((1..n).map { rs.getString(it) }) }
        }
    }

    override fun close() = c.close()
}

/** JVM: fsync adresáře přes `FileChannel.force` (Linux i macOS otevřou adresář `O_RDONLY`). */
internal fun fsyncAdresareJvm(adresar: File) {
    FileChannel.open(adresar.toPath(), StandardOpenOption.READ).use { it.force(true) }
}

/**
 * Zpevněné spojení pro nedůvěryhodný odložený soubor (docs/24 kap. 5.3): `open_mode` = READONLY | URI |
 * NOFOLLOW, při [immutable] URI `immutable=1`; pragmy [PRAGMY_NEDUVERYHODNE] se zpětným čtením
 * `trusted_schema = 0`. Rozpočet: po [rozpocetMs] od otevření dotaz přeruší `Statement.cancel()`
 * (xerial → `sqlite3_interrupt`), další dotaz rovnou [CasovyLimitCteniException].
 */
internal class CteciSpojeniJdbcNeduveryhodne(
    cesta: String,
    immutable: Boolean,
    rozpocetMs: Long,
    /** `true` = `READWRITE` (jen `integrity_check` kopie obnovy, `UlozisteDb.otevriNeduveryhodnouZapis`). */
    zapis: Boolean = false,
) : CteciSpojeni {
    private val termin = System.nanoTime() + rozpocetMs * 1_000_000
    private val c: Connection = DriverManager.getConnection(
        "jdbc:sqlite:" + if (immutable) uriImmutable(cesta) else cesta,
        Properties().apply {
            put("open_mode", ((if (zapis) OPEN_READWRITE else OPEN_READONLY) or OPEN_URI or OPEN_NOFOLLOW).toString())
            // bz 2: limity délky hodnoty a SQL (xerial je nastaví sqlite3_limit při otevření)
            put("limit_length", MAX_DELKA_HODNOTY.toString())
            put("limit_sql_length", MAX_DELKA_SQL.toString())
        },
    )

    init {
        try {
            c.createStatement().use { st -> PRAGMY_NEDUVERYHODNE.forEach { st.execute(it) } }
            check(dotazBezLimitu(PRAGMA_TRUSTED_SCHEMA) == listOf(listOf<String?>("0"))) { "trusted_schema není 0" }
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            // jakákoli chyba nastavení → zavřít spojení a předat dál
            runCatching { c.close() }
            throw t
        }
    }

    private fun dotazBezLimitu(sql: String): List<List<String?>> = c.createStatement().use { st -> cti(st, sql) }

    private fun cti(st: java.sql.Statement, sql: String): List<List<String?>> = st.executeQuery(sql).use { rs ->
        val n = rs.metaData.columnCount
        buildList { while (rs.next()) add((1..n).map { rs.getString(it) }) }
    }

    override fun dotaz(sql: String): List<List<String?>> = spust { st -> cti(st, sql) }

    override fun dotaz(sql: String, od: Long, doo: Long): List<List<String?>> {
        val zbyva = (termin - System.nanoTime()) / 1_000_000
        if (zbyva <= 0) throw CasovyLimitCteniException()
        return c.prepareStatement(sql).use { st ->
            st.setLong(1, od)
            st.setLong(2, doo)
            hlidej(st, zbyva) {
                st.executeQuery().use { rs ->
                    val n = rs.metaData.columnCount
                    buildList { while (rs.next()) add((1..n).map { rs.getString(it) }) }
                }
            }
        }
    }

    private fun <T> spust(blok: (java.sql.Statement) -> T): T {
        val zbyva = (termin - System.nanoTime()) / 1_000_000
        if (zbyva <= 0) throw CasovyLimitCteniException()
        return c.createStatement().use { st -> hlidej(st, zbyva) { blok(st) } }
    }

    /** Vykoná [blok] s přerušením příkazu po [zbyva] ms (rozpočet čtení). */
    private fun <T> hlidej(st: java.sql.Statement, zbyva: Long, blok: () -> T): T {
        val preruseno = AtomicBoolean(false)
        val ukol = CASOVAC.schedule({
            preruseno.set(true)
            runCatching { st.cancel() }
        }, zbyva, TimeUnit.MILLISECONDS)
        try {
            return blok()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // zrušení časovačem = vypršel rozpočet čtení, jinak dál
            if (preruseno.get()) throw CasovyLimitCteniException()
            throw e
        } finally {
            ukol.cancel(false)
        }
    }

    override fun close() = c.close()

    private companion object {
        const val OPEN_READONLY = 0x00000001
        const val OPEN_READWRITE = 0x00000002
        const val OPEN_URI = 0x00000040
        const val OPEN_NOFOLLOW = 0x01000000

        val CASOVAC: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "pokladna-casovac-cteni").apply { isDaemon = true }
        }
    }
}
