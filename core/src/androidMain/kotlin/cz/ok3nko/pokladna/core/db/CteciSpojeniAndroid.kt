package cz.ok3nko.pokladna.core.db

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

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

/** Android: fsync adresáře přes `Os.open(O_RDONLY)` + `Os.fsync` (op S9). */
internal fun fsyncAdresareAndroid(adresar: File) {
    val fd = try {
        Os.open(adresar.absolutePath, OsConstants.O_RDONLY, 0)
    } catch (e: ErrnoException) {
        throw ChybaSouboruException(
            e.errno,
            ChybaSouboruException.POSIX,
            e.errno == OsConstants.EACCES || e.errno == OsConstants.EPERM,
        )
    }
    try {
        Os.fsync(fd)
    } catch (e: ErrnoException) {
        throw ChybaSouboruException(e.errno, ChybaSouboruException.POSIX, false)
    } finally {
        Os.close(fd)
    }
}
