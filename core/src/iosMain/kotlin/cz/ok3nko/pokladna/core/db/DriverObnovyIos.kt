@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import co.touchlab.sqliter.sqlite3.SQLITE_DONE
import co.touchlab.sqliter.sqlite3.SQLITE_NULL
import co.touchlab.sqliter.sqlite3.SQLITE_OK
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_FULLMUTEX
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_READWRITE
import co.touchlab.sqliter.sqlite3.SQLITE_ROW
import co.touchlab.sqliter.sqlite3.sqlite3_bind_blob
import co.touchlab.sqliter.sqlite3.sqlite3_bind_double
import co.touchlab.sqliter.sqlite3.sqlite3_bind_int64
import co.touchlab.sqliter.sqlite3.sqlite3_bind_null
import co.touchlab.sqliter.sqlite3.sqlite3_bind_text
import co.touchlab.sqliter.sqlite3.sqlite3_bind_zeroblob
import co.touchlab.sqliter.sqlite3.sqlite3_busy_timeout
import co.touchlab.sqliter.sqlite3.sqlite3_changes
import co.touchlab.sqliter.sqlite3.sqlite3_close_v2
import co.touchlab.sqliter.sqlite3.sqlite3_column_blob
import co.touchlab.sqliter.sqlite3.sqlite3_column_bytes
import co.touchlab.sqliter.sqlite3.sqlite3_column_double
import co.touchlab.sqliter.sqlite3.sqlite3_column_int64
import co.touchlab.sqliter.sqlite3.sqlite3_column_text
import co.touchlab.sqliter.sqlite3.sqlite3_column_type
import co.touchlab.sqliter.sqlite3.sqlite3_extended_errcode
import co.touchlab.sqliter.sqlite3.sqlite3_finalize
import co.touchlab.sqliter.sqlite3.sqlite3_open_v2
import co.touchlab.sqliter.sqlite3.sqlite3_prepare_v2
import co.touchlab.sqliter.sqlite3.sqlite3_step
import co.touchlab.sqliter.sqlite3.sqlite3_system_errno
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value

/**
 * Driver dočasné kopie obnovy na iOS (docs/43 kap. 2.4 krok 5, docs/53 kap. 4.2): **jediné spojení** přes C API SQLite
 * (bez poolu SQLiteru). `NativeSqliteDriver` čte mimo transakci na vlastním čtecím spojení, které drží soubor
 * otevřený ve WAL, a přepnutí žurnálu zpět ([DriverFactory.vratZurnalDoZakladu]) pak končí `SQLITE_BUSY`.
 *
 * - Soubor se nezakládá (`SQLITE_OPEN_READWRITE` bez `CREATE`).
 * - Pragmy jako `IosDriverFactory.otevri` (SQLiter): `foreign_keys`, `recursive_triggers`, `synchronous = FULL`,
 *   `journal_mode = WAL` (hlídá brána zápisu, `PragmyDb`), čekání na zámek 5 s.
 * - Transakce `BEGIN IMMEDIATE` jen nejvnějšší (vnořené jako SQLDelight bez savepointů), odkaz na transakci se maže
 *   i po chybě `COMMIT`/`ROLLBACK`.
 * - Chyby = [SqliteKodException] s rozšířeným kódem a `errno` (mapuje `MapovaniVyjimek`); zpráva bez SQL.
 * - Jen pro jedno vlákno: `PripravaObnovy` běží synchronně (spojení je navíc `FULLMUTEX`). Posluchače dotazů nejsou.
 */
internal class DriverObnovyIos private constructor(private val db: CPointer<sqlite3>) : SqlDriver {
    private var transakce: Transakce? = null
    private var zavreno = false

    companion object {
        private const val CEKANI_MS = 5_000

        /** Otevře existující soubor [cesta] a nastaví pragmy; chyba = [SqliteKodException], spojení se zavře. */
        fun otevri(cesta: String): DriverObnovyIos {
            val d = memScoped {
                val pp = alloc<CPointerVar<sqlite3>>()
                val rc = sqlite3_open_v2(cesta, pp.ptr, SQLITE_OPEN_READWRITE or SQLITE_OPEN_FULLMUTEX, null)
                val h = pp.value
                if (rc != SQLITE_OK || h == null) {
                    val kod = if (h != null) sqlite3_extended_errcode(h) else rc
                    sqlite3_close_v2(h)
                    throw SqliteKodException(kod)
                }
                DriverObnovyIos(h)
            }
            try {
                sqlite3_busy_timeout(d.db, CEKANI_MS)
                // EXCLUSIVE před prvním přístupem ve WAL: index WAL je v paměti a `-shm` vůbec nevznikne (systémová
                // SQLite na iOS ho jinak po návratu do `DELETE` i po zavření nechá a výměna by se zastavila)
                val pragmy = listOf("locking_mode = EXCLUSIVE", "foreign_keys = ON", "recursive_triggers = ON")
                for (p in pragmy + "synchronous = FULL") {
                    d.execute(null, "PRAGMA $p", 0)
                }
                val rezim = d.executeQuery(
                    null,
                    "PRAGMA journal_mode = WAL",
                    { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) },
                    0,
                ).value
                check(rezim.equals("wal", ignoreCase = true)) { "Kopie obnovy: žurnál $rezim" }
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                d.close()
                throw e
            }
            return d
        }

        /** `SQLITE_TRANSIENT`: SQLite si hodnotu zkopíruje (pole je připnuté jen po dobu volání). */
        private val TRANSIENT = (-1L).toCPointer<CFunction<(COpaquePointer?) -> Unit>>()
    }

    private fun chyba(): Nothing =
        throw SqliteKodException(sqlite3_extended_errcode(db), errno = sqlite3_system_errno(db))

    private fun priprav(sql: String): CPointer<sqlite3_stmt> = memScoped {
        check(!zavreno) { "Driver kopie obnovy je zavřený" }
        val st = alloc<CPointerVar<sqlite3_stmt>>()
        if (sqlite3_prepare_v2(db, sql.cstr.ptr, -1, st.ptr, null) != SQLITE_OK) chyba()
        st.value ?: chyba()
    }

    private inline fun <T> sPrikazem(
        sql: String,
        noinline binders: (SqlPreparedStatement.() -> Unit)?,
        blok: (CPointer<sqlite3_stmt>) -> T,
    ): T {
        val st = priprav(sql)
        try {
            binders?.invoke(Vazby(st))
            return blok(st)
        } finally {
            sqlite3_finalize(st)
        }
    }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> = sPrikazem(sql, binders) { st -> QueryResult.Value(mapper(Kurzor(st)).value) }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> = sPrikazem(sql, binders) { st ->
        while (true) {
            val rc = sqlite3_step(st)
            if (rc == SQLITE_DONE) break
            if (rc != SQLITE_ROW) chyba()
        }
        QueryResult.Value(sqlite3_changes(db).toLong())
    }

    override fun newTransaction(): QueryResult<Transacter.Transaction> {
        val vnejsi = transakce
        if (vnejsi == null) execute(null, "BEGIN IMMEDIATE", 0) // chyba BEGIN nenechá odkaz na transakci
        return QueryResult.Value(Transakce(vnejsi).also { transakce = it })
    }

    override fun currentTransaction(): Transacter.Transaction? = transakce

    private inner class Transakce(override val enclosingTransaction: Transacter.Transaction?) :
        Transacter.Transaction() {
        override fun endTransaction(successful: Boolean): QueryResult<Unit> {
            try {
                if (enclosingTransaction == null) ukonci(successful)
            } finally {
                transakce = enclosingTransaction as Transakce?
            }
            return QueryResult.Unit
        }

        /** Po chybě `COMMIT` se transakce vrátí (spojení nesmí zůstat v transakci); ven jde první výjimka. */
        private fun ukonci(successful: Boolean) {
            if (!successful) {
                execute(null, "ROLLBACK", 0)
                return
            }
            try {
                execute(null, "COMMIT", 0)
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                runCatching { execute(null, "ROLLBACK", 0) }.exceptionOrNull()?.let { e.addSuppressed(it) }
                throw e
            }
        }
    }

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) = Unit

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) = Unit

    override fun notifyListeners(vararg queryKeys: String) = Unit

    override fun close() {
        if (zavreno) return
        zavreno = true
        sqlite3_close_v2(db)
    }

    /** Vazby parametrů (SQLDelight indexuje od 0, SQLite od 1). */
    private inner class Vazby(private val st: CPointer<sqlite3_stmt>) : SqlPreparedStatement {
        private fun over(rc: Int) {
            if (rc != SQLITE_OK) chyba()
        }

        override fun bindBytes(index: Int, bytes: ByteArray?) = over(
            when {
                bytes == null -> sqlite3_bind_null(st, index + 1)
                bytes.isEmpty() -> sqlite3_bind_zeroblob(st, index + 1, 0)
                else -> bytes.usePinned { sqlite3_bind_blob(st, index + 1, it.addressOf(0), bytes.size, TRANSIENT) }
            },
        )

        override fun bindLong(index: Int, long: Long?) =
            over(if (long == null) sqlite3_bind_null(st, index + 1) else sqlite3_bind_int64(st, index + 1, long))

        override fun bindDouble(index: Int, double: Double?) =
            over(if (double == null) sqlite3_bind_null(st, index + 1) else sqlite3_bind_double(st, index + 1, double))

        override fun bindString(index: Int, string: String?) {
            if (string == null) return over(sqlite3_bind_null(st, index + 1))
            // délka v bajtech UTF-8 (K/N předá řetězec jako UTF-8 s ukončovací nulou, NUL uvnitř se zachová)
            over(sqlite3_bind_text(st, index + 1, string, string.encodeToByteArray().size, TRANSIENT))
        }

        override fun bindBoolean(index: Int, boolean: Boolean?) = bindLong(index, boolean?.let { if (it) 1L else 0L })
    }

    private inner class Kurzor(private val st: CPointer<sqlite3_stmt>) : SqlCursor {
        override fun next(): QueryResult<Boolean> = when (sqlite3_step(st)) {
            SQLITE_ROW -> QueryResult.Value(true)
            SQLITE_DONE -> QueryResult.Value(false)
            else -> chyba()
        }

        private fun jeNull(i: Int) = sqlite3_column_type(st, i) == SQLITE_NULL

        override fun getString(index: Int): String? {
            if (jeNull(index)) return null
            val p = sqlite3_column_text(st, index)
            val n = sqlite3_column_bytes(st, index)
            return if (p == null || n == 0) "" else p.reinterpret<ByteVar>().readBytes(n).decodeToString()
        }

        override fun getLong(index: Int): Long? = if (jeNull(index)) null else sqlite3_column_int64(st, index)

        override fun getBytes(index: Int): ByteArray? {
            if (jeNull(index)) return null
            val p = sqlite3_column_blob(st, index)
            val n = sqlite3_column_bytes(st, index)
            return if (p == null || n == 0) ByteArray(0) else p.reinterpret<ByteVar>().readBytes(n)
        }

        override fun getDouble(index: Int): Double? = if (jeNull(index)) null else sqlite3_column_double(st, index)

        override fun getBoolean(index: Int): Boolean? = getLong(index)?.let { it == 1L }
    }
}
