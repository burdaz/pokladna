package cz.ok3nko.pokladna.core.db

import android.content.Context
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
 * - `onConfigure`: FK a WAL (konfigurace frameworku pro všechna spojení), hned potom
 *   `synchronous=FULL` a `recursive_triggers=ON` na primárním spojení (B4 – `onCreate`/`onUpgrade`
 *   běží před `onOpen`), a háček [SpravaSchematu.predMigraci] mimo transakci (O2).
 * - `onOpen`: pragmy znovu.
 * - `onCorruption`: **nikdy nemazat** (D5; výchozí implementace maže `.db`, `-wal` i `-shm`).
 * - Po selhání otevření helper za 500 ms zkusí otevřít znovu, callbacky tedy můžou proběhnout 2× (O5).
 *
 * `AndroidSqliteDriver(db)` v callbacku je jen obal a nezavírá se (zavřel by `db` helperu).
 * DB se skutečně otevře až při prvním přístupu k driveru.
 *
 * @param adresar adresář DB (povinný, B3; v aplikaci `noBackupFilesDir`, PR 7)
 */
internal class AndroidDriverFactory(private val context: Context, private val adresar: File) : DriverFactory {
    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver {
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
            .name(File(adresar, soubor.nazev).absolutePath)
            .callback(cb)
            .allowDataLossOnRecovery(false) // výslovně (O4)
            .build()
        return AndroidSqliteDriver(FrameworkSQLiteOpenHelperFactory().create(cfg))
    }

    private fun nastavPragmy(db: SupportSQLiteDatabase) {
        db.execSQL("PRAGMA synchronous=FULL")
        db.execSQL("PRAGMA recursive_triggers=ON")
    }
}
