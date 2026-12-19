package cz.ok3nko.pokladna.core.db

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Čtení jen pro čtení přes framework (docs/22 kap. 2.1): `OPEN_READONLY | NO_LOCALIZED_COLLATORS`
 * (bez zápisu `android_metadata`, [Q3]) a **prázdný `DatabaseErrorHandler`**: výchozí
 * `DefaultDatabaseErrorHandler` by poškozený soubor smazal (D5).
 */
internal class CteciSpojeniAndroid(cesta: String) : CteciSpojeni {
    private val db: SQLiteDatabase = SQLiteDatabase.openDatabase(
        cesta,
        null,
        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        NIKDY_NEMAZAT,
    )

    override fun dotaz(sql: String): List<List<String?>> = db.rawQuery(sql, null).use { c ->
        buildList {
            while (c.moveToNext()) add((0 until c.columnCount).map { if (c.isNull(it)) null else c.getString(it) })
        }
    }

    override fun close() = db.close()

    private companion object {
        val NIKDY_NEMAZAT = DatabaseErrorHandler { }
    }
}

/**
 * Zpevněné spojení pro nedůvěryhodný odložený soubor (docs/24 kap. 5.3): `OPEN_READONLY |
 * NO_LOCALIZED_COLLATORS`, prázdný `DatabaseErrorHandler`, pragmy [PRAGMY_NEDUVERYHODNE] se zpětným čtením
 * `trusted_schema = 0` (Android `DEFENSIVE` ani URI `immutable=1` nevystavuje). Rozpočet: `CancellationSignal`
 * zrušený časovačem po [rozpocetMs] od otevření → [CasovyLimitCteniException]. Bez `-wal` založí `T-wal`
 * a `T-shm` (0 B), přijato (docs/24 kap. 5.3).
 */
internal class CteciSpojeniAndroidNeduveryhodne(
    cesta: String,
    rozpocetMs: Long,
    /** `true` = `OPEN_READWRITE` (jen `integrity_check` kopie obnovy, `UlozisteDb.otevriNeduveryhodnouZapis`). */
    zapis: Boolean = false,
) : CteciSpojeni {
    private val termin = System.nanoTime() + rozpocetMs * 1_000_000
    private val db: SQLiteDatabase = if (zapis) {
        // žurnál mimo WAL výslovně (`TRUNCATE` = výchozí režim frameworku bez WAL): výchozí WAL by přepsal hlavičku
        // (bajty 18, 19) a změnil SHA-256; režim bez WAL hlavičku nemění
        SQLiteDatabase.openDatabase(
            File(cesta),
            SQLiteDatabase.OpenParams.Builder()
                .setOpenFlags(SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
                .setErrorHandler(DatabaseErrorHandler { })
                .setJournalMode("TRUNCATE")
                .build(),
        )
    } else {
        SQLiteDatabase.openDatabase(
            cesta,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            DatabaseErrorHandler { },
        )
    }

    init {
        try {
            PRAGMY_NEDUVERYHODNE.forEach { p -> db.rawQuery(p, null).use { it.moveToFirst() } }
            check(cti(PRAGMA_TRUSTED_SCHEMA, null) == listOf(listOf<String?>("0"))) { "trusted_schema není 0" }
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            // jakákoli chyba nastavení → zavřít spojení a předat dál
            runCatching { db.close() }
            throw t
        }
    }

    override fun dotaz(sql: String, od: Long, doo: Long): List<List<String?>> {
        val zbyva = (termin - System.nanoTime()) / 1_000_000
        if (zbyva <= 0) throw CasovyLimitCteniException()
        val signal = CancellationSignal()
        val ukol = CASOVAC.schedule({ signal.cancel() }, zbyva, TimeUnit.MILLISECONDS)
        return try {
            cti(sql, signal, arrayOf(od.toString(), doo.toString()))
        } catch (@Suppress("SwallowedException") e: OperationCanceledException) {
            // zrušení časovačem = vypršel rozpočet čtení
            throw CasovyLimitCteniException()
        } finally {
            ukol.cancel(false)
        }
    }

    private fun cti(sql: String, signal: CancellationSignal?, args: Array<String>? = null): List<List<String?>> =
        db.rawQuery(sql, args, signal).use { c ->
            buildList {
                while (c.moveToNext()) add((0 until c.columnCount).map { if (c.isNull(it)) null else c.getString(it) })
            }
        }

    override fun dotaz(sql: String): List<List<String?>> {
        val zbyva = (termin - System.nanoTime()) / 1_000_000
        if (zbyva <= 0) throw CasovyLimitCteniException()
        val signal = CancellationSignal()
        val ukol = CASOVAC.schedule({ signal.cancel() }, zbyva, TimeUnit.MILLISECONDS)
        return try {
            cti(sql, signal)
        } catch (@Suppress("SwallowedException") e: OperationCanceledException) {
            // zrušení časovačem = vypršel rozpočet čtení
            throw CasovyLimitCteniException()
        } finally {
            ukol.cancel(false)
        }
    }

    override fun close() = db.close()

    private companion object {
        val CASOVAC: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "pokladna-casovac-cteni").apply { isDaemon = true }
        }
    }
}

/** Android: fsync adresáře přes `Os.open(O_RDONLY)` + `Os.fsync` (op S9). */
internal fun fsyncAdresareAndroid(adresar: File) {
    val fd = try {
        Os.open(adresar.absolutePath, OsConstants.O_RDONLY, 0)
    } catch (@Suppress("SwallowedException") e: ErrnoException) {
        // errno se předá v ChybaSouboruException
        throw ChybaSouboruException(
            e.errno,
            ChybaSouboruException.POSIX,
            e.errno == OsConstants.EACCES || e.errno == OsConstants.EPERM,
        )
    }
    try {
        Os.fsync(fd)
    } catch (@Suppress("SwallowedException") e: ErrnoException) {
        // errno se předá v ChybaSouboruException
        throw ChybaSouboruException(e.errno, ChybaSouboruException.POSIX, false)
    } finally {
        Os.close(fd)
    }
}
