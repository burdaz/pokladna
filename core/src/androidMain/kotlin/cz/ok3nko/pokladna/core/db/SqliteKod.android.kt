package cz.ok3nko.pokladna.core.db

import android.database.sqlite.SQLiteAccessPermException
import android.database.sqlite.SQLiteBindOrColumnIndexOutOfRangeException
import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteMisuseException
import android.database.sqlite.SQLiteOutOfMemoryException
import android.database.sqlite.SQLiteReadOnlyDatabaseException
import android.database.sqlite.SQLiteTableLockedException

/**
 * Android kód nenese v typu, jen ve třídě výjimky (docs/22 kap. 4.2); `SQLiteDatabaseCorruptException`
 * zahrnuje i NOTADB. Jiná `SQLiteException` → kód ze zprávy `(code N …)`, jinak `null` (přeskočit).
 */
internal actual fun sqliteKodPlatformy(t: Throwable): Int? = when (t) {
    is SQLiteDatabaseCorruptException -> KodSqlite.CORRUPT
    is SQLiteDiskIOException -> KodSqlite.IOERR
    is SQLiteCantOpenDatabaseException -> KodSqlite.CANTOPEN
    is SQLiteAccessPermException -> KodSqlite.PERM
    is SQLiteReadOnlyDatabaseException -> KodSqlite.READONLY
    is SQLiteFullException -> KodSqlite.FULL
    is SQLiteDatabaseLockedException -> KodSqlite.BUSY
    is SQLiteTableLockedException -> 6
    is SQLiteOutOfMemoryException -> 7
    is SQLiteConstraintException -> KodSqlite.CONSTRAINT
    is SQLiteMisuseException -> KodSqlite.MISUSE
    is SQLiteBindOrColumnIndexOutOfRangeException -> KodSqlite.RANGE
    is SQLiteException -> kodZeZpravy(t.message)
    else -> null
}
