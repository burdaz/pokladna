@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import co.touchlab.kermit.Logger
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.JournalMode
import co.touchlab.sqliter.NO_VERSION_CHECK
import co.touchlab.sqliter.SynchronousFlag
import co.touchlab.sqliter.sqlite3.SQLITE_DONE
import co.touchlab.sqliter.sqlite3.SQLITE_NULL
import co.touchlab.sqliter.sqlite3.SQLITE_OK
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_FULLMUTEX
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_NOFOLLOW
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
import co.touchlab.sqliter.sqlite3.sqlite3_get_autocommit
import co.touchlab.sqliter.sqlite3.sqlite3_open_v2
import co.touchlab.sqliter.sqlite3.sqlite3_prepare_v2
import co.touchlab.sqliter.sqlite3.sqlite3_step
import co.touchlab.sqliter.sqlite3.sqlite3_system_errno
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.cinterop.BetaInteropApi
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
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlin.coroutines.cancellation.CancellationException

/**
 * iOS: `NativeSqliteDriver` nad SQLiter. SQLiter nastaví z [DatabaseConfiguration.Extended]
 * `foreign_keys`, `recursive_triggers` a `synchronous` na **každém** novém spojení.
 * Verzi neřídí SQLiter (`NO_VERSION_CHECK`; nemá `downgrade` a create/upgrade spouští sám, O1),
 * ale společná [SpravaVerze].
 *
 * **`fullfsync` (docs/16 O4, R15; docs/52 Q21 B, rozhodnutí autora 26. 12. 2026):** `fsync` na iOS nemusí vyprázdnit
 * cache disku, výpadek napájení pak může vrátit potvrzenou tržbu. `PRAGMA fullfsync` a `checkpoint_fullfsync`
 * (`F_FULLFSYNC` při commitu i kontrolním bodu WAL) SQLiter neumí, nastavují se proto v háku
 * [DatabaseConfiguration.Lifecycle.onCreateConnection] na **každém** spojení (zápis i čtení: kontrolní bod může
 * provést i čtecí spojení při zavření), v [obnovPragmy] a v [DriverObnovyIos]. Zpětné čtení na zapisujícím spojení
 * přes [ocekavanePragmy] (`PragmyDb`, při otevření i v každé zápisové transakci).
 *
 * **Logger SQLiteru je tichý ([TichyLoggerSqliteru]).** Výchozí logger SQLiteru vypisuje každou
 * chybu (i očekávané `SQLITE_CONSTRAINT`, např. `UzBezi`) s plným symbolizovaným stack trace:
 * je to pomalé (diferenciální test O11 na iOS simulátoru trval přes 1000 s), zahlcuje log
 * zařízení a stack trace do něj zbytečně nese vnitřnosti.
 * Výjimka se i tak vyhodí volajícímu; skrývá se jen výpis. Výjimka jde volajícímu (mapuje ji
 * `MapovaniVyjimek`); kde ji core zachytí, zapíše Kermit jen typ a kód SQLite, nikdy zprávu
 * (nese SQL a texty RAISE).
 *
 * @param adresar absolutní cesta k adresáři DB (povinná, B3)
 */
internal class IosDriverFactory(private val adresar: String) : DriverFactory {
    override val soubory: SouboryDb = SouboryDbIos(adresar)

    override val ocekavanePragmy: Map<String, String> = PragmyDb.OCEKAVANE + PragmyDb.FULLFSYNC

    /** Pragmy mimo transakci = zapisovací spojení SQLiteru (D2 = B1, docs/22 kap. 10). */
    override fun obnovPragmy(driver: SqlDriver) {
        val sql = listOf("PRAGMA foreign_keys = ON", "PRAGMA recursive_triggers = ON", "PRAGMA synchronous = FULL")
        for (s in sql + PRAGMY_FULLFSYNC) driver.execute(null, s, 0)
    }

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        NativeSqliteDriver(
            DatabaseConfiguration(
                name = soubor.nazev,
                version = NO_VERSION_CHECK,
                create = {},
                journalMode = JournalMode.WAL,
                loggingConfig = DatabaseConfiguration.Logging(logger = TichyLoggerSqliteru),
                lifecycleConfig = DatabaseConfiguration.Lifecycle(
                    onCreateConnection = { spojeni -> PRAGMY_FULLFSYNC.forEach(spojeni::rawExecSql) },
                ),
                extendedConfig = DatabaseConfiguration.Extended(
                    foreignKeyConstraints = true,
                    recursiveTriggers = true,
                    synchronousFlag = SynchronousFlag.FULL,
                    basePath = adresar,
                ),
            ),
            maxReaderConnections = 1,
        ).zavritPriChybe { d ->
            SpravaVerze.proved(d, sprava)
            ochran()
            d
        }

    /**
     * Dočasná kopie obnovy `soubor.obnovaTmp` (docs/43 kap. 2.4 krok 5, docs/53 kap. 4.2): stejné pragmy, správa verze
     * a ochrana souborů jako [otevri], ale [DriverObnovyIos] s jediným spojením, aby výchozí
     * [DriverFactory.vratZurnalDoZakladu] mohl přepnout WAL zpět (čtecí spojení SQLiteru by to zablokovalo). Soubor
     * musí existovat (zapsal ho `UpravySouboruIos.zapisProudove`). [priPoskozeni] se jako v [otevri] nepoužívá.
     * Adresář přes `realpath` (`/var` → `/private/var`), driver otevírá s `NOFOLLOW`.
     */
    override fun otevriObnovu(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        DriverObnovyIos.otevri("${kanonicky(adresar)}/${soubor.obnovaTmp.nazev}").zavritPriChybe { d ->
            SpravaVerze.proved(d, sprava)
            ochran()
            d
        }

    /** Výchozí návrat do `DELETE`, u kopie obnovy navíc uvolnění výhradního zámku, aby nezůstal `-journal`. */
    override fun vratZurnalDoZakladu(driver: SqlDriver) {
        super.vratZurnalDoZakladu(driver)
        (driver as? DriverObnovyIos)?.uvolniZamek()
    }

    /**
     * Po každém otevření driveru (i hned po prvním založení adresáře): CUFUA na adresář a soubory DB, vyloučení
     * ze zálohy (docs/52 kap. 5.2, Q11 A). Selhání otevření nezastaví (log a příznak pro sondu dělá ochrana).
     */
    private fun ochran() {
        try {
            OchranaSouboruIos.zajistiSoubory(adresar)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Logger.withTag(Tagy.DB).w { "Ochrana souborů DB: výjimka ${e::class.simpleName}" }
        }
    }
}

/**
 * `F_FULLFSYNC` při commitu i kontrolním bodu WAL (docs/16 O4), na každém spojení iOS; čte zpět `PragmyDb.FULLFSYNC`.
 */
internal val PRAGMY_FULLFSYNC = listOf("PRAGMA fullfsync = ON", "PRAGMA checkpoint_fullfsync = ON")

/**
 * Driver dočasné kopie obnovy na iOS (docs/43 kap. 2.4 krok 5, docs/53 kap. 4.2): **jediné spojení** přes C API SQLite
 * (bez poolu SQLiteru). `NativeSqliteDriver` čte mimo transakci na vlastním čtecím spojení, které drží soubor
 * otevřený ve WAL, a přepnutí žurnálu zpět ([DriverFactory.vratZurnalDoZakladu]) pak končí `SQLITE_BUSY`.
 *
 * - Soubor se nezakládá (`SQLITE_OPEN_READWRITE` bez `CREATE`), `NOFOLLOW` nad kanonickou cestou.
 * - Pragmy: [PRAGMY_NEDUVERYHODNE] (kopie je nedůvěryhodný vstup), pak jako `IosDriverFactory.otevri` (SQLiter):
 *   `foreign_keys`, `recursive_triggers`, `synchronous = FULL`, [PRAGMY_FULLFSYNC], `journal_mode = WAL` (hlídá brána
 *   zápisu, `PragmyDb`),
 *   čekání na zámek 5 s; `locking_mode = EXCLUSIVE` do [uvolniZamek].
 * - Jen jeden příkaz na volání (zbytek za příkazem se odmítne).
 * - Transakce `BEGIN IMMEDIATE` jen nejvnějšší (vnořené jako SQLDelight bez savepointů), odkaz na transakci se maže
 *   i po chybě `COMMIT`/`ROLLBACK`; `ROLLBACK` jen v otevřené transakci.
 * - Chyby = [SqliteKodException] s rozšířeným kódem a `errno` (mapuje `MapovaniVyjimek`); zpráva bez SQL.
 * - Jen pro jedno vlákno: `PripravaObnovy` běží synchronně (spojení je navíc `FULLMUTEX`). Posluchače dotazů nejsou.
 */
@Suppress("TooManyFunctions") // rozhraní SqlDriver (7 metod) a malé kroky nastavení spojení
internal class DriverObnovyIos private constructor(private val db: CPointer<sqlite3>) : SqlDriver {
    private var transakce: Transakce? = null
    private var zavreno = false

    companion object {
        private const val CEKANI_MS = 5_000

        /**
         * Otevře existující soubor [cesta] (kanonická cesta adresáře: `NOFOLLOW` odmítá odkaz v kterékoli části cesty)
         * a nastaví pragmy; chyba = [SqliteKodException], spojení se zavře.
         */
        fun otevri(cesta: String): DriverObnovyIos {
            val d = memScoped {
                val pp = alloc<CPointerVar<sqlite3>>()
                val priznaky = SQLITE_OPEN_READWRITE or SQLITE_OPEN_FULLMUTEX or SQLITE_OPEN_NOFOLLOW
                val rc = sqlite3_open_v2(cesta, pp.ptr, priznaky, null)
                val h = pp.value
                if (rc != SQLITE_OK || h == null) {
                    val kod = if (h != null) sqlite3_extended_errcode(h) else rc
                    val errno = h?.let { sqlite3_system_errno(it) }
                    sqlite3_close_v2(h)
                    throw SqliteKodException(kod, errno = errno)
                }
                DriverObnovyIos(h)
            }
            try {
                d.nastav()
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                d.close()
                throw e
            }
            return d
        }

        /** `SQLITE_TRANSIENT`: SQLite si hodnotu zkopíruje (pole je připnuté jen po dobu volání). */
        private val TRANSIENT = (-1L).toCPointer<CFunction<(COpaquePointer?) -> Unit>>()
    }

    /**
     * Pragmy kopie: zpevnění nedůvěryhodného souboru ([PRAGMY_NEDUVERYHODNE], `trusted_schema` ověřené zpětným
     * čtením; triggery schématu volají jen vestavěné neškodné funkce), pak jako SQLiter v `IosDriverFactory.otevri`.
     * `locking_mode = EXCLUSIVE` před prvním přístupem ve WAL: index WAL je v paměti a `-shm` vůbec nevznikne
     * (systémová SQLite na iOS ho jinak po návratu do `DELETE` i po zavření nechá a výměna by se zastavila).
     */
    private fun nastav() {
        sqlite3_busy_timeout(db, CEKANI_MS)
        PRAGMY_NEDUVERYHODNE.forEach { execute(null, it, 0) }
        check(dotaz("PRAGMA trusted_schema") == "0") { "Kopie obnovy: trusted_schema není 0" }
        val pragmy = listOf("locking_mode = EXCLUSIVE", "foreign_keys = ON", "recursive_triggers = ON")
        for (p in pragmy + "synchronous = FULL") execute(null, "PRAGMA $p", 0)
        PRAGMY_FULLFSYNC.forEach { execute(null, it, 0) }
        val rezim = dotaz("PRAGMA journal_mode = WAL")
        check(rezim.equals("wal", ignoreCase = true)) { "Kopie obnovy: žurnál $rezim" }
    }

    /**
     * Po návratu žurnálu do `DELETE` ([IosDriverFactory.vratZurnalDoZakladu]): `locking_mode = NORMAL` a jedno čtení
     * výhradní zámek uvolní, takže rollback žurnál se maže jako v režimu `DELETE` (v `EXCLUSIVE` se chová jako
     * `PERSIST` a `-journal` by zůstal).
     */
    fun uvolniZamek() {
        check(dotaz("PRAGMA locking_mode = NORMAL").equals("normal", ignoreCase = true)) { "Kopie obnovy: zámek" }
        dotaz("SELECT count(*) FROM sqlite_master")
    }

    private fun dotaz(sql: String): String? =
        executeQuery(null, sql, { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) }, 0).value

    private fun chyba(): Nothing =
        throw SqliteKodException(sqlite3_extended_errcode(db), errno = sqlite3_system_errno(db))

    /** Jediný příkaz: neprázdný zbytek za ním (`pzTail`) se odmítne, nic z něj se neprovede. */
    private fun priprav(sql: String): CPointer<sqlite3_stmt> = memScoped {
        check(!zavreno) { "Driver kopie obnovy je zavřený" }
        val st = alloc<CPointerVar<sqlite3_stmt>>()
        val zbytek = alloc<CPointerVar<ByteVar>>()
        if (sqlite3_prepare_v2(db, sql.cstr.ptr, -1, st.ptr, zbytek.ptr) != SQLITE_OK) chyba()
        val s = st.value ?: chyba()
        if (!zbytek.value?.toKString().isNullOrBlank()) {
            sqlite3_finalize(s)
            throw IllegalArgumentException("Kopie obnovy: SQL s více příkazy")
        }
        s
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
                vrat()
                return
            }
            try {
                execute(null, "COMMIT", 0)
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                runCatching { vrat() }.exceptionOrNull()?.let { e.addSuppressed(it) }
                throw e
            }
        }

        /** `ROLLBACK` jen v otevřené transakci (po `SQLITE_FULL` vrací SQLite sám; druhá chyba by překryla první). */
        private fun vrat() {
            if (sqlite3_get_autocommit(db) == 0) execute(null, "ROLLBACK", 0)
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
