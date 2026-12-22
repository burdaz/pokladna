package cz.ok3nko.pokladna.core.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import java.io.File

/**
 * Android: `AndroidSqliteDriver` nad androidx `FrameworkSQLiteOpenHelper`. Helper verzi vynucuje
 * sám, proto správa verze jde přes [SupportSQLiteOpenHelper.Callback] (D1 A). Soubory před
 * otevřením kontroluje společná [PredkontrolaDb] (v [otevriDb]).
 *
 * - `setWriteAheadLoggingEnabled(true)` **před** prvním otevřením: framework jinak otevře spojení
 *   s výchozím `journal_mode` (TRUNCATE), tím DB přepne z WAL a v `onConfigure` zpět – dva zápisy
 *   hlavičky při každém otevření, i u poškozené nebo novější DB (zjištěno při S7 na API 31 a 35).
 * - `onConfigure`: FK a WAL (konfigurace frameworku pro všechna spojení), hned potom
 *   `synchronous=FULL` a `recursive_triggers=ON` přes `execPerConnectionSQL` (všechna spojení i po
 *   přenastavení, docs/22 kap. 10; B4 – `onCreate`/`onUpgrade` běží před `onOpen`); záporná
 *   `user_version` → [PoskozenaDbException]; novější → [SpravaSchematu.novejsi]; identita
 *   ([SpravaSchematu.overIdentitu]) pro `z ≥ 1`; háček [SpravaSchematu.predMigraci] mimo transakci
 *   jen pro `0 < z < na` (O2).
 * - `onCreate`: nejdřív [overPrazdneSchema], pak založení (helper ho volá v `BEGIN EXCLUSIVE`).
 * - `onOpen`: pragmy znovu.
 * - `onCorruption`: **nikdy nemazat** (D5; výchozí implementace maže `.db`, `-wal` i `-shm`), jen háček
 *   `priPoskozeni` (docs/22 kap. 6.4).
 * - Po selhání otevření helper za 500 ms zkusí otevřít znovu, callbacky tedy můžou proběhnout 2× (O5).
 *   Přijaté důsledky (tester 2, docs/22 kap. 13 R15): jednorázová chyba v háčku snímku (např. fsync
 *   adresáře) se při druhém pokusu nemusí opakovat a migrace proběhne; druhý pokus najde vyhovující
 *   snímek (přejmenovaný, ale po selhaném fsync adresáře) a použije ho **bez nového fsync** – trvalost
 *   přejmenování tak není zaručená, data snímku ano (fsync `.tmp` proběhl).
 *
 * **Přijaté riziko [Q3 A] (`android_metadata`):** framework při otevření zapisovatelného spojení
 * (`SQLiteConnection.open` → `setLocaleFromConfiguration`, ještě před `onConfigure`) založí tabulku
 * `android_metadata` (chybí-li) a při **změně jazyka systému** do ní zapíše nové locale a provede
 * `REINDEX LOCALIZED` (v transakci) – i do souboru, který pak odmítneme. androidx helper
 * `NO_LOCALIZED_COLLATORS` nastavit neumožňuje. U zdravé DB neškodné (ověřuje `AndroidLocaleTest`);
 * DB s poškozením, které předkontrola neodhalí, tak může dostat zápis před `quick_check`.
 * Čtení jen pro čtení (`CteciSpojeniAndroid`) locale nezapisuje.
 *
 * `AndroidSqliteDriver(db)` v callbacku je jen obal a nezavírá se (zavřel by `db` helperu).
 * DB se helperem skutečně otevře až při prvním přístupu k driveru.
 *
 * @param adresar adresář DB (povinný, B3; v aplikaci `noBackupFilesDir`, PR 7)
 */
internal class AndroidDriverFactory(private val context: Context, private val adresar: File) : DriverFactory {
    override val soubory: SouboryDb = SouboryDbFile(adresar)

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        otevriNazev(soubor.nazev, sprava, priPoskozeni)

    override fun otevriObnovu(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
        otevriNazev(soubor.obnovaTmp.nazev, sprava, priPoskozeni)

    private fun otevriNazev(nazev: String, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver {
        val cb = object : SupportSQLiteOpenHelper.Callback(sprava.verze.toInt()) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                db.setForeignKeyConstraintsEnabled(true)
                db.enableWriteAheadLogging()
                nastavPragmy(db, vsechnaSpojeni = true)
                val z = db.version.toLong()
                if (z < 0L) throw PoskozenaDbException(DuvodPoskozeni.ZAPORNA_VERZE)
                // novější verze výslovně před identitou (helper by onDowngrade volal až po onConfigure, op N1 2. kola)
                if (z > sprava.verze) sprava.novejsi(z, sprava.verze)
                if (z >= 1L) sprava.overIdentitu(AndroidSqliteDriver(db)) // před snímkem a migrací (docs/22 kap. 3.3)
                if (z in 1 until sprava.verze) sprava.predMigraci(AndroidSqliteDriver(db), z, sprava.verze)
            }

            override fun onCreate(db: SupportSQLiteDatabase) {
                val d = AndroidSqliteDriver(db)
                overPrazdneSchema(d)
                sprava.zaloz(d)
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                sprava.migruj(AndroidSqliteDriver(db), oldVersion.toLong(), newVersion.toLong())

            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                sprava.novejsi(oldVersion.toLong(), newVersion.toLong())

            override fun onOpen(db: SupportSQLiteDatabase) = nastavPragmy(db, vsechnaSpojeni = false)

            override fun onCorruption(db: SupportSQLiteDatabase) {
                // NIKDY nemazat ani nezavírat (D5): jen háček – při otevírání nastaví příznak v BranaDb,
                // za běhu zapíše příznak ZJISTENO a zavře instanci ve scope registru (docs/22 kap. 6.4)
                priPoskozeni()
            }
        }
        val cfg = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(File(adresar, nazev).absolutePath)
            .callback(cb)
            .allowDataLossOnRecovery(false) // výslovně (O4)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(cfg)
        helper.setWriteAheadLoggingEnabled(true) // otevřít rovnou ve WAL, bez přepínání žurnálu
        return AndroidDriverSHelperem(helper)
    }

    /**
     * D2 = B1 (docs/22 kap. 10): `execPerConnectionSQL` provede příkaz na všech existujících spojeních
     * a uloží ho pro všechna budoucí – i po přenastavení spojení frameworkem (`reconfigure` vrací
     * `synchronous` na výchozí NORMAL). Každé volání příkaz přidá, proto nejvýš 1× za život instance.
     * `setForeignKeyConstraintsEnabled(true)` při driftu nepomůže (konfigurace už `true` má).
     */
    override fun obnovPragmy(driver: SqlDriver) {
        val db = (driver as AndroidDriverSHelperem).helper.writableDatabase
        for (sql in listOf("PRAGMA foreign_keys=ON", "PRAGMA synchronous=FULL", "PRAGMA recursive_triggers=ON")) {
            db.execPerConnectionSQL(sql, null)
        }
    }

    /**
     * Dočasná kopie obnovy běží ve WAL s poolem spojení, takže `PRAGMA journal_mode` přes dotaz skončí
     * `SQLiteDatabaseLockedException` (ověřeno na API 31). Kontrolní bod se čte na primárním spojení a žurnál přepne
     * framework (`disableWriteAheadLogging` zavře ostatní spojení a vrátí výchozí režim); výsledný režim se ověří.
     * Pragmy z [obnovPragmy] (`synchronous`, `recursive_triggers`, `foreign_keys`) zůstávají v platnosti: jsou uložené
     * pro všechna spojení (`execPerConnectionSQL`, `onConfigure`) a po přenastavení spojení se znovu provedou.
     */
    override fun vratZurnalDoZakladu(driver: SqlDriver) {
        val db = (driver as AndroidDriverSHelperem).helper.writableDatabase
        db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
            check(c.moveToFirst() && c.getLong(0) == 0L) { "Příprava obnovy: kontrolní bod nedoběhl" }
        }
        db.disableWriteAheadLogging()
        // výchozí režim frameworku se liší podle API a výrobce (truncate, persist): `persist` by nechal neprázdný
        // `-journal` a výměna by se pokaždé zastavila, proto výslovně `delete` (zbylo jediné spojení, nic ho nedrží)
        val rezim = db.query("PRAGMA journal_mode=DELETE").use { c ->
            if (c.moveToFirst()) c.getString(0).lowercase() else ""
        }
        check(rezim == "delete") { "Příprava obnovy: žurnál $rezim" }
    }

    // onConfigure: na všech spojeních (execPerConnectionSQL), onOpen: ještě na primárním (S7, API 31 a 35)
    private fun nastavPragmy(db: SupportSQLiteDatabase, vsechnaSpojeni: Boolean) {
        for (sql in listOf("PRAGMA synchronous=FULL", "PRAGMA recursive_triggers=ON")) {
            if (vsechnaSpojeni) db.execPerConnectionSQL(sql, null) else db.execSQL(sql)
        }
    }
}

/**
 * Driver nad helperem; helper je potřeba pro [AndroidDriverFactory.obnovPragmy].
 *
 * **Vlastní správa aktuální transakce:** `AndroidSqliteDriver` 2.4.1 nastaví odkaz na transakci ještě před `BEGIN`
 * a maže ho až po úspěšném `endTransaction()`. Po plném disku (SQLite transakci vrátí sám a `ROLLBACK` selže) i po
 * chybě `BEGIN` nebo `COMMIT` tak odkaz na vlákně zůstane a každý další zápis na něm odmítne kontrola vnořené
 * transakce v [ZapisDb]. Odpovídá opravám https://github.com/sqldelight/sqldelight/pull/6387
 * a https://github.com/sqldelight/sqldelight/pull/6406. Odstranit po vydání verze SQLDelight, která je obsahuje.
 *
 * `execute` a `executeQuery` ovladače jeho vlastní odkaz na transakci nečtou (ověřeno ve zdroji 2.4.1), transakci
 * drží spojení vlákna ve frameworku.
 */
internal class AndroidDriverSHelperem(val helper: SupportSQLiteOpenHelper) : SqlDriver by AndroidSqliteDriver(helper) {
    private val transakce = ThreadLocal<Transacter.Transaction?>()

    /**
     * DB získaná první transakcí se drží jako v ovladači, takže po zavření ji další transakce znovu neotevře. Zavře-li
     * se driver ještě před první transakcí, helper by ji otevřel; tomu brání brána DB ([ZapisDb]).
     */
    private val database by lazy { helper.writableDatabase }

    override fun currentTransaction(): Transacter.Transaction? = transakce.get()

    override fun newTransaction(): QueryResult<Transacter.Transaction> {
        val vnejsi = transakce.get()
        if (vnejsi == null) database.beginTransactionNonExclusive() // chyba BEGIN nesmí nechat odkaz (#6406)
        return QueryResult.Value(Transakce(vnejsi).also { transakce.set(it) })
    }

    private inner class Transakce(override val enclosingTransaction: Transacter.Transaction?) :
        Transacter.Transaction() {
        override fun endTransaction(successful: Boolean): QueryResult<Unit> {
            try {
                if (enclosingTransaction == null) ukonci(successful)
            } finally {
                transakce.set(enclosingTransaction) // i po chybě COMMIT nebo ROLLBACK (#6387)
            }
            return QueryResult.Unit
        }

        /**
         * Odchylka od #6387: `endTransaction()` se volá i po selhání `setTransactionSuccessful()` (jinak by transakce
         * a spojení vlákna zůstaly otevřené a neuložila by se žádná další tržba); bez označení úspěchu se vrátí.
         * Ven jde vždy první výjimka, druhá je potlačená.
         */
        private fun ukonci(successful: Boolean) {
            val chyba = if (successful) runCatching { database.setTransactionSuccessful() }.exceptionOrNull() else null
            try {
                database.endTransaction()
            } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
                if (chyba == null) throw t
                chyba.addSuppressed(t)
            }
            chyba?.let { throw it }
        }
    }
}
