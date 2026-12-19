package cz.ok3nko.pokladna.core.db

import android.database.sqlite.SQLiteDatabase
import android.system.Os
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID

/**
 * S7 (docs/09): společné testy na zařízení / emulátoru přes `:core:connectedAndroidDeviceTest`.
 * Adresáře v `noBackupFilesDir` testovací aplikace – stejný typ úložiště jako v aplikaci (B3, PR 7).
 */
internal actual fun testovaciPlatforma(): TestPlatforma = object : TestPlatforma {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    override val nazev = "Android API ${android.os.Build.VERSION.SDK_INT} (${android.os.Build.MODEL})"

    override val frameworkoveTabulky = setOf("android_metadata")

    override val mereni = InstrumentationRegistry.getArguments().getString("mereni") == "1"
    override fun novyAdresar(): String {
        val dir = File(context.noBackupFilesDir, "core-test-" + UUID.randomUUID())
        check(dir.mkdirs())
        return dir.absolutePath
    }

    override fun tovarna(adresar: String): DriverFactory = AndroidDriverFactory(context, File(adresar))
    override fun uloziste(adresar: String, upravy: (UpravySouboruDb) -> UpravySouboruDb) =
        ulozisteDbVAdresari(context, File(adresar), upravy(UpravySouboruFile(File(adresar), ::fsyncAdresareAndroid)))
    override fun jeSoubor(cesta: String) = File(cesta).isFile
    override fun existuje(cesta: String) = File(cesta).exists()
    override fun cti(cesta: String): ByteArray = File(cesta).readBytes()
    override fun zapis(cesta: String, data: ByteArray) = File(cesta).writeBytes(data)
    override fun vypis(adresar: String): Set<String> = File(adresar).list()!!.toSet()
    override fun smaz(adresar: String) {
        File(adresar).walkTopDown().forEach { runCatching { Os.chmod(it.absolutePath, 0x1C0) } }
        File(adresar).deleteRecursively()
    }
    override fun mkdir(cesta: String) {
        check(File(cesta).mkdirs())
    }
    override fun symlink(cesta: String, cil: String) = Os.symlink(cil, cesta)
    override fun chmod(cesta: String, prava: Int) = Os.chmod(cesta, prava)

    // framework SQLiteDatabase: cizí klíče jsou bez `setForeignKeyConstraintsEnabled` vypnuté
    override fun porusCiziKlic(cestaDb: String): Boolean {
        val d = SQLiteDatabase.openDatabase(cestaDb, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            d.execSQL(
                "INSERT INTO polozka (trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) " +
                    "VALUES (9999, 1, 'Sirotek', 1000, 1, 1)",
            )
            // jako VACUUM INTO: výstup není ve WAL (jen pro čtení otevřitelný bez -wal a -shm)
            d.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
        } finally {
            d.close()
        }
        return true
    }

    override fun naNeWal(cestaDb: String) {
        val d = SQLiteDatabase.openDatabase(cestaDb, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            d.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
        } finally {
            d.close()
        }
    }

    override fun porusCheck(cestaDb: String): Boolean {
        val d = SQLiteDatabase.openDatabase(cestaDb, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            d.rawQuery("PRAGMA ignore_check_constraints = ON", null).use { it.moveToFirst() }
            d.execSQL("UPDATE prodejce SET iban = 'CZ' || '1234567890123456789012345'")
            d.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
        } finally {
            d.close()
        }
        return true
    }
}
