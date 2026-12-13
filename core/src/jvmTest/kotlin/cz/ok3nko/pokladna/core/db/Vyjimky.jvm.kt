package cz.ok3nko.pokladna.core.db

import java.sql.SQLException

/** xerial `SQLiteException` je `SQLException` s primárním kódem v `errorCode` (sqlite-jdbc jen v runtime scope). */
internal actual fun platformniSqliteVyjimka(kod: Int): Throwable = SQLException("[SQLITE] test", null, kod and 0xFF)

internal actual fun holaPlatformniVyjimka(cause: Throwable): Throwable = SQLException("bez kódu", cause)
