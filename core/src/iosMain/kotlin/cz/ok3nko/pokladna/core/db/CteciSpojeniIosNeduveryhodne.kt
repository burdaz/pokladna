@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cnames.structs.sqlite3
import co.touchlab.sqliter.sqlite3.SQLITE_DBCONFIG_DEFENSIVE
import co.touchlab.sqliter.sqlite3.SQLITE_DBCONFIG_TRUSTED_SCHEMA
import co.touchlab.sqliter.sqlite3.SQLITE_LIMIT_LENGTH
import co.touchlab.sqliter.sqlite3.SQLITE_LIMIT_SQL_LENGTH
import co.touchlab.sqliter.sqlite3.SQLITE_OK
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_NOFOLLOW
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_READONLY
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_READWRITE
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_URI
import co.touchlab.sqliter.sqlite3.sqlite3_close_v2
import co.touchlab.sqliter.sqlite3.sqlite3_db_config
import co.touchlab.sqliter.sqlite3.sqlite3_extended_errcode
import co.touchlab.sqliter.sqlite3.sqlite3_limit
import co.touchlab.sqliter.sqlite3.sqlite3_open_v2
import co.touchlab.sqliter.sqlite3.sqlite3_progress_handler
import co.touchlab.sqliter.sqlite3.sqlite3_system_errno
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.alloc
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.value
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Zpevněné spojení pro nedůvěryhodný odložený soubor (docs/24 kap. 5.3): `sqlite3_open_v2(READONLY |
 * NOFOLLOW)`, při [immutable] URI `file:…?immutable=1` + `SQLITE_OPEN_URI`; `DEFENSIVE = 1`,
 * `TRUSTED_SCHEMA = 0` a pragmy [PRAGMY_NEDUVERYHODNE] se zpětným čtením před prvním dotazem na schéma.
 * Rozpočet: `sqlite3_progress_handler` s termínem [rozpocetMs] od otevření → [CasovyLimitCteniException].
 */
internal class CteciSpojeniIosNeduveryhodne(
    cesta: String,
    immutable: Boolean,
    rozpocetMs: Long,
    /** `true` = `READWRITE` (jen `integrity_check` privátní kopie obnovy, `UlozisteDb.otevriNeduveryhodnouZapis`). */
    zapis: Boolean = false,
) : CteciSpojeni {
    private class Termin(rozpocetMs: Long) {
        private val konec = TimeSource.Monotonic.markNow() + rozpocetMs.milliseconds
        var preruseno = false
        fun vyprsel(): Boolean = konec.hasPassedNow()
    }

    private val termin = Termin(rozpocetMs)
    private val ref = StableRef.create(termin)
    private val db: CPointer<sqlite3>
    private val spojeni: CteciSpojeniIos

    init {
        val rezim = if (zapis) SQLITE_OPEN_READWRITE else SQLITE_OPEN_READONLY
        val flags = rezim or SQLITE_OPEN_NOFOLLOW or (if (immutable) SQLITE_OPEN_URI else 0)
        db = memScoped {
            val pp = alloc<CPointerVar<sqlite3>>()
            val rc = sqlite3_open_v2(if (immutable) uriImmutable(cesta) else cesta, pp.ptr, flags, null)
            val d = pp.value
            if (rc != SQLITE_OK || d == null) {
                val kod = if (d != null) sqlite3_extended_errcode(d) else rc
                val chyba = if (d != null) sqlite3_system_errno(d) else null
                sqlite3_close_v2(d)
                ref.dispose()
                throw SqliteKodException(kod, errno = chyba)
            }
            d
        }
        spojeni = CteciSpojeniIos(db)
        try {
            // bz 2: podvržený soubor nesmí načíst obří hodnotu ani SQL do paměti (→ SQLITE_TOOBIG = chyba čtení)
            sqlite3_limit(db, SQLITE_LIMIT_LENGTH, MAX_DELKA_HODNOTY)
            sqlite3_limit(db, SQLITE_LIMIT_SQL_LENGTH, MAX_DELKA_SQL)
            check(sqlite3_db_config(db, SQLITE_DBCONFIG_DEFENSIVE, 1, null) == SQLITE_OK) { "DEFENSIVE" }
            check(sqlite3_db_config(db, SQLITE_DBCONFIG_TRUSTED_SCHEMA, 0, null) == SQLITE_OK) { "TRUSTED_SCHEMA" }
            check(konfigurace() == (1 to 0)) { "DEFENSIVE/TRUSTED_SCHEMA se nenastavily" } // bz 3: zpětné čtení
            PRAGMY_NEDUVERYHODNE.forEach { spojeni.dotaz(it) }
            check(spojeni.dotaz(PRAGMA_TRUSTED_SCHEMA) == listOf(listOf<String?>("0"))) { "trusted_schema není 0" }
            sqlite3_progress_handler(db, KROKU, PRERUSENI, ref.asCPointer())
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            // jakákoli chyba nastavení → zavřít spojení a předat dál
            close()
            throw t
        }
    }

    /** Zpětné čtení `(DEFENSIVE, TRUSTED_SCHEMA)` přes `sqlite3_db_config(db, op, -1, &v)`; očekává se `(1, 0)`. */
    internal fun konfigurace(): Pair<Int, Int> = memScoped {
        val d = alloc<IntVar>()
        val t = alloc<IntVar>()
        d.value = -1
        t.value = -1
        sqlite3_db_config(db, SQLITE_DBCONFIG_DEFENSIVE, -1, d.ptr)
        sqlite3_db_config(db, SQLITE_DBCONFIG_TRUSTED_SCHEMA, -1, t.ptr)
        d.value to t.value
    }

    /** Aktuální limity `(LENGTH, SQL_LENGTH)` (`sqlite3_limit(…, -1)` jen čte). */
    internal fun limity(): Pair<Int, Int> =
        sqlite3_limit(db, SQLITE_LIMIT_LENGTH, -1) to sqlite3_limit(db, SQLITE_LIMIT_SQL_LENGTH, -1)

    override fun dotaz(sql: String): List<List<String?>> {
        if (termin.vyprsel()) throw CasovyLimitCteniException()
        return try {
            spojeni.dotaz(sql)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // přerušení progress handlerem = vypršel rozpočet, jinak dál
            if (termin.preruseno) throw CasovyLimitCteniException()
            throw e
        }
    }

    override fun dotaz(sql: String, od: Long, doo: Long): List<List<String?>> {
        if (termin.vyprsel()) throw CasovyLimitCteniException()
        return try {
            spojeni.dotaz(sql, od, doo)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // přerušení progress handlerem = vypršel rozpočet, jinak dál
            if (termin.preruseno) throw CasovyLimitCteniException()
            throw e
        }
    }

    override fun close() {
        sqlite3_progress_handler(db, 0, null, null)
        spojeni.close()
        ref.dispose()
    }

    private companion object {
        /** Handler po každých N instrukcích VM. */
        const val KROKU = 1000

        val PRERUSENI = staticCFunction { arg: COpaquePointer? ->
            val t = arg?.asStableRef<Termin>()?.get()
            if (t != null && t.vyprsel()) {
                t.preruseno = true
                1
            } else {
                0
            }
        }
    }
}
