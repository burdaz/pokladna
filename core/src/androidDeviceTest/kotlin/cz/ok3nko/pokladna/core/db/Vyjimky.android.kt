package cz.ok3nko.pokladna.core.db

import android.database.sqlite.SQLiteAccessPermException
import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteReadOnlyDatabaseException

internal actual fun platformniSqliteVyjimka(kod: Int): Throwable = when (kod and 0xFF) {
    11, 26 -> SQLiteDatabaseCorruptException("test")
    10 -> SQLiteDiskIOException("test")
    14 -> SQLiteCantOpenDatabaseException("test")
    3 -> SQLiteAccessPermException("test")
    8 -> SQLiteReadOnlyDatabaseException("test")
    13 -> SQLiteFullException("test")
    else -> SQLiteException("test (code $kod SQLITE_X)")
}

/** Framework: „Failed to change locale for db …“ bez kódu, s příčinou (docs/22 kap. 4.1, op S1). */
internal actual fun holaPlatformniVyjimka(cause: Throwable): Throwable =
    SQLiteException("Failed to change locale for db", cause)
