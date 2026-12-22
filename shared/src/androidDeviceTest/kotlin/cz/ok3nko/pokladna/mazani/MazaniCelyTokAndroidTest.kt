@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.mazani

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.ulozisteDbProTesty
import java.io.File
import java.util.UUID

/** [MazaniCelyTok] se skutečným driverem Androidu v izolovaném adresáři; dat aplikace se nedotkne. */
class MazaniCelyTokAndroidTest : MazaniCelyTok() {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val adresar = File(ctx.noBackupFilesDir, "mazani-test-" + UUID.randomUUID()).also { check(it.mkdirs()) }

    override fun uloziste(): UlozisteDb = ulozisteDbProTesty(ctx, adresar)

    override fun sqlDoZavreneDb(prikazy: List<String>) {
        val soubor = File(adresar, "pokladna-playground.db")
        SQLiteDatabase.openDatabase(soubor.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            prikazy.forEach(db::execSQL)
        }
    }

    // předek zavře pokladnu jako první krok úklidu
    override fun poZavreni() {
        adresar.deleteRecursively()
    }
}
