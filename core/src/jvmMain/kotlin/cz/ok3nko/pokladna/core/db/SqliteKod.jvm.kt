package cz.ok3nko.pokladna.core.db

import java.sql.SQLException

/** xerial `SQLiteException` dává v `errorCode` primární kód (`code & 0xFF`, ověřeno javap 3.53); 0 = bez kódu. */
internal actual fun sqliteKodPlatformy(t: Throwable): Int? =
    (t as? SQLException)?.errorCode?.takeIf { it != 0 } ?: kodZeZpravy(t.message)
