package cz.ok3nko.pokladna.core.db

import co.touchlab.sqliter.interop.SQLiteExceptionErrorCode

/** SQLiter: `SQLiteExceptionErrorCode.errorType.code` (veřejné API 1.3.x); jinak kód ze zprávy. */
internal actual fun sqliteKodPlatformy(t: Throwable): Int? =
    (t as? SQLiteExceptionErrorCode)?.errorType?.code ?: kodZeZpravy(t.message)
