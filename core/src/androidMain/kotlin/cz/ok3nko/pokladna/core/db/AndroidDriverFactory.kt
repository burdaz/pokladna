package cz.ok3nko.pokladna.core.db

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import java.io.File

/**
 * Android: `AndroidSqliteDriver` nad androidx `FrameworkSQLiteOpenHelper`. Helper verzi vynucuje
 * sám, proto správa verze jde přes [SupportSQLiteOpenHelper.Callback] (D1 A).
 *
 * - **Předkontrola** ([predkontrola]) existujícího souboru jen pro čtení, ještě před helperem.
 * - `setWriteAheadLoggingEnabled(true)` **před** prvním otevřením: framework jinak otevře spojení
 *   s výchozím `journal_mode` (TRUNCATE), tím DB přepne z WAL a v `onConfigure` zpět – dva zápisy
 *   hlavičky při každém otevření, i u poškozené nebo novější DB (zjištěno při S7 na API 31 a 35).
 * - `onConfigure`: FK a WAL (konfigurace frameworku pro všechna spojení), hned potom
 *   `synchronous=FULL` a `recursive_triggers=ON` na primárním spojení (B4 – `onCreate`/`onUpgrade`
 *   běží před `onOpen`), a háček [SpravaSchematu.predMigraci] mimo transakci (O2).
 * - `onOpen`: pragmy znovu.
 * - `onCorruption`: **nikdy nemazat** (D5; výchozí implementace maže `.db`, `-wal` i `-shm`).
 * - Po selhání otevření helper za 500 ms zkusí otevřít znovu, callbacky tedy můžou proběhnout 2× (O5).
 *
 * **Zbytkové riziko (`android_metadata`):** framework při otevření zapisovatelného spojení založí
 * tabulku `android_metadata` a při **změně jazyka systému** do ní zapíše nové locale a provede
 * `REINDEX LOCALIZED` (v transakci). androidx helper `NO_LOCALIZED_COLLATORS` nastavit neumožňuje.
 * U zdravé DB je to neškodné; DB s poškozením, které předkontrola (hlavička, `user_version`)
 * neodhalí, ale tak může dostat zápis ještě před `quick_check` (PR 2b).
 *
 * `AndroidSqliteDriver(db)` v callbacku je jen obal a nezavírá se (zavřel by `db` helperu).
 * DB se helperem skutečně otevře až při prvním přístupu k driveru.
 *
 * @param adresar adresář DB (povinný, B3; v aplikaci `noBackupFilesDir`, PR 7)
 */
internal class AndroidDriverFactory(private val context: Context, private val adresar: File) : DriverFactory {
    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver {
        val cesta = File(adresar, soubor.nazev)
        predkontrola(cesta, sprava)
        val cb = object : SupportSQLiteOpenHelper.Callback(sprava.verze.toInt()) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                db.setForeignKeyConstraintsEnabled(true)
                db.enableWriteAheadLogging()
                nastavPragmy(db)
                val z = db.version.toLong()
                if (z in 1 until sprava.verze) sprava.predMigraci(AndroidSqliteDriver(db), z, sprava.verze)
            }

            override fun onCreate(db: SupportSQLiteDatabase) = sprava.zaloz(AndroidSqliteDriver(db))

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                sprava.migruj(AndroidSqliteDriver(db), oldVersion.toLong(), newVersion.toLong())

            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                sprava.novejsi(oldVersion.toLong(), newVersion.toLong())

            override fun onOpen(db: SupportSQLiteDatabase) = nastavPragmy(db)

            override fun onCorruption(db: SupportSQLiteDatabase) {
                // NIKDY nemazat (D5, docs/16 3.5 krok 2); příznak a zavření přijdou s PR 2b
            }
        }
        val cfg = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(cesta.absolutePath)
            .callback(cb)
            .allowDataLossOnRecovery(false) // výslovně (O4)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(cfg)
        helper.setWriteAheadLoggingEnabled(true) // otevřít rovnou ve WAL, bez přepínání žurnálu
        return AndroidSqliteDriver(helper)
    }

    private fun nastavPragmy(db: SupportSQLiteDatabase) {
        db.execSQL("PRAGMA synchronous=FULL")
        db.execSQL("PRAGMA recursive_triggers=ON")
    }

    internal companion object {
        private val HLAVICKA_SQLITE = "SQLite format 3\u0000".encodeToByteArray()

        /** Chybu poškození jen předá dál; výchozí handler frameworku by soubor smazal (D5). */
        private val NEMAZAT = DatabaseErrorHandler { }

        /**
         * Předkontrola existujícího souboru **bez zápisu** (rozhodnutí autora po S7), před helperem:
         * 1. hlavička `SQLite format 3\0` přímo ze souboru – jinak [SQLiteDatabaseCorruptException]
         *    bez otevření přes SQLite (SQLite by při zavření smazal neplatný `-wal` a přepsal `-shm`);
         * 2. `user_version` přes spojení `OPEN_READONLY | NO_LOCALIZED_COLLATORS` (bez přepnutí
         *    žurnálu a bez `android_metadata`; čte i WAL) – vyšší než kód → [SpravaSchematu.novejsi].
         *
         * PR 2b sem přidá `quick_check` po příznaku poškození nebo po migraci.
         * Neexistující nebo prázdný soubor se nekontroluje (založí ho helper; kontrola `Chybi`
         * proběhne v PR 2b ještě před továrnou).
         */
        fun predkontrola(soubor: File, sprava: SpravaSchematu) {
            val delka = soubor.length()
            if (!soubor.isFile || delka == 0L) return
            val hlavicka = ByteArray(HLAVICKA_SQLITE.size)
            val precteno = soubor.inputStream().use { it.readNBytesCompat(hlavicka) }
            if (delka < 100 || precteno < hlavicka.size || !hlavicka.contentEquals(HLAVICKA_SQLITE)) {
                throw SQLiteDatabaseCorruptException("file is not a database (předkontrola hlavičky)")
            }
            val db = SQLiteDatabase.openDatabase(
                soubor.path,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                NEMAZAT,
            )
            try {
                val z = db.version.toLong()
                if (z > sprava.verze) sprava.novejsi(z, sprava.verze)
                // PR 2b: quick_check (po příznaku poškození nebo po migraci)
            } finally {
                db.close()
            }
        }

        private fun java.io.InputStream.readNBytesCompat(cil: ByteArray): Int {
            var n = 0
            while (n < cil.size) {
                val r = read(cil, n, cil.size - n)
                if (r < 0) break
                n += r
            }
            return n
        }
    }
}
