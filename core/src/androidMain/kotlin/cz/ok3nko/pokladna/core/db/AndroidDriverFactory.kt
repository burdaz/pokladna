package cz.ok3nko.pokladna.core.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes

/**
 * Android: `AndroidSqliteDriver` nad androidx `FrameworkSQLiteOpenHelper`. Helper verzi vynucuje
 * sám, proto správa verze jde přes [SupportSQLiteOpenHelper.Callback] (D1 A). Soubory před
 * otevřením kontroluje společná [PredkontrolaDb] (v [otevriDb]).
 *
 * - `setWriteAheadLoggingEnabled(true)` **před** prvním otevřením: framework jinak otevře spojení
 *   s výchozím `journal_mode` (TRUNCATE), tím DB přepne z WAL a v `onConfigure` zpět – dva zápisy
 *   hlavičky při každém otevření, i u poškozené nebo novější DB (zjištěno při S7 na API 31 a 35).
 * - `onConfigure`: FK a WAL (konfigurace frameworku pro všechna spojení), hned potom
 *   `synchronous=FULL` a `recursive_triggers=ON` na primárním spojení (B4 – `onCreate`/`onUpgrade`
 *   běží před `onOpen`); záporná `user_version` → [PoskozenaDbException]; háček
 *   [SpravaSchematu.predMigraci] mimo transakci jen pro `0 < z < na` (O2).
 * - `onCreate`: nejdřív [overPrazdneSchema], pak založení (helper ho volá v `BEGIN EXCLUSIVE`).
 * - `onOpen`: pragmy znovu.
 * - `onCorruption`: **nikdy nemazat** (D5; výchozí implementace maže `.db`, `-wal` i `-shm`).
 * - Po selhání otevření helper za 500 ms zkusí otevřít znovu, callbacky tedy můžou proběhnout 2× (O5).
 *
 * **Zbytkové riziko (`android_metadata`):** framework při otevření zapisovatelného spojení založí
 * tabulku `android_metadata` (chybí-li) a při **změně jazyka systému** do ní zapíše nové locale
 * a provede `REINDEX LOCALIZED` (v transakci). androidx helper `NO_LOCALIZED_COLLATORS` nastavit
 * neumožňuje. U zdravé DB je to neškodné; DB s poškozením, které předkontrola (hlavička,
 * `user_version`) neodhalí, ale tak může dostat zápis ještě před `quick_check` (PR 2b).
 *
 * `AndroidSqliteDriver(db)` v callbacku je jen obal a nezavírá se (zavřel by `db` helperu).
 * DB se helperem skutečně otevře až při prvním přístupu k driveru.
 *
 * @param adresar adresář DB (povinný, B3; v aplikaci `noBackupFilesDir`, PR 7)
 */
internal class AndroidDriverFactory(private val context: Context, private val adresar: File) : DriverFactory {
    override val soubory: SouboryDb = SouboryDbFile(adresar)

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver {
        val cb = object : SupportSQLiteOpenHelper.Callback(sprava.verze.toInt()) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                db.setForeignKeyConstraintsEnabled(true)
                db.enableWriteAheadLogging()
                nastavPragmy(db)
                val z = db.version.toLong()
                if (z < 0L) throw PoskozenaDbException(DuvodPoskozeni.ZAPORNA_VERZE)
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
        val helper = FrameworkSQLiteOpenHelperFactory().create(cfg)
        helper.setWriteAheadLoggingEnabled(true) // otevřít rovnou ve WAL, bez přepínání žurnálu
        return AndroidSqliteDriver(helper)
    }

    private fun nastavPragmy(db: SupportSQLiteDatabase) {
        db.execSQL("PRAGMA synchronous=FULL")
        db.execSQL("PRAGMA recursive_triggers=ON")
    }
}

/**
 * [SouboryDb] nad `java.nio.file` (jen čtení). Chyba přístupu je výjimka, ne „neexistuje“ / 0 B.
 * Stejná třída je v `jvmMain` i `androidMain` (vlastní sdílená zdrojová sada JVM + Android by
 * vypnula výchozí hierarchii KMP; při změně upravit obě kopie).
 */
internal class SouboryDbFile(private val adresar: File) : SouboryDb {
    override fun velikost(nazev: String): Long? = try {
        Files.readAttributes(File(adresar, nazev).toPath(), BasicFileAttributes::class.java).size()
    } catch (_: NoSuchFileException) {
        null
    }

    override fun ctiZacatek(nazev: String, n: Int): ByteArray =
        Files.newInputStream(File(adresar, nazev).toPath()).use { vstup ->
            val b = ByteArray(n)
            var precteno = 0
            while (precteno < n) {
                val r = vstup.read(b, precteno, n - precteno)
                if (r < 0) break
                precteno += r
            }
            b.copyOf(precteno)
        }
}
