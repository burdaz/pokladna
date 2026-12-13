package cz.ok3nko.pokladna.core.db

/**
 * Konstruktor `SQLiteExceptionErrorCode` je v SQLiteru `internal`: tabulkový test používá vlastní
 * [SqliteKodException] (tu hází i čtení jen pro čtení přes C API); skutečné výjimky SQLiteru
 * pokrývá `PlatformniKodyTest`.
 */
internal actual fun platformniSqliteVyjimka(kod: Int): Throwable = SqliteKodException(kod)

internal actual fun holaPlatformniVyjimka(cause: Throwable): Throwable = IllegalStateException("bez kódu", cause)
