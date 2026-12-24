@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import cnames.structs.sqlite3
import co.touchlab.sqliter.sqlite3.SQLITE_OK
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_READWRITE
import co.touchlab.sqliter.sqlite3.sqlite3_close_v2
import co.touchlab.sqliter.sqlite3.sqlite3_exec
import co.touchlab.sqliter.sqlite3.sqlite3_open_v2
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import kotlin.uuid.Uuid

internal actual fun testovaciPlatforma(): TestPlatforma = object : TestPlatforma {
    private val fm = NSFileManager.defaultManager

    override val nazev = "iOS"

    override val mereni = platform.posix.getenv("POKLADNA_MERENI")?.toKString() == "1"

    override fun novyAdresar(): String {
        val cesta = NSTemporaryDirectory().trimEnd('/') + "/core-test-" + Uuid.random()
        check(fm.createDirectoryAtPath(cesta, withIntermediateDirectories = true, attributes = null, error = null))
        return cesta
    }

    override fun tovarna(adresar: String): DriverFactory = IosDriverFactory(adresar)

    override fun uloziste(adresar: String, upravy: (UpravySouboruDb) -> UpravySouboruDb) =
        ulozisteDbVAdresari(adresar, upravy(UpravySouboruIos(adresar)))

    override fun jeSoubor(cesta: String) =
        atributy(cesta)?.get(platform.Foundation.NSFileType) == platform.Foundation.NSFileTypeRegular

    override fun existuje(cesta: String) = fm.fileExistsAtPath(cesta)

    override fun cti(cesta: String): ByteArray {
        val data = checkNotNull(NSData.dataWithContentsOfFile(cesta)) { "nelze číst $cesta" }
        val delka = data.length.toInt()
        return if (delka == 0) ByteArray(0) else data.bytes!!.readBytes(delka)
    }

    override fun zapis(cesta: String, data: ByteArray) {
        val ns = if (data.isEmpty()) {
            NSData()
        } else {
            data.usePinned { NSData.create(bytes = it.addressOf(0), length = data.size.toULong()) }
        }
        check(ns.writeToFile(cesta, atomically = false)) { "nelze zapsat $cesta" }
    }

    override fun vypis(adresar: String): Set<String> =
        fm.contentsOfDirectoryAtPath(adresar, error = null)!!.map { it as String }.toSet()

    override fun smaz(adresar: String) {
        fm.subpathsOfDirectoryAtPath(adresar, error = null)?.forEach {
            platform.posix.chmod("$adresar/$it", 0x1C0.toUShort())
        }
        fm.removeItemAtPath(adresar, error = null)
    }

    override fun mkdir(cesta: String) {
        check(fm.createDirectoryAtPath(cesta, withIntermediateDirectories = true, attributes = null, error = null))
    }

    override fun symlink(cesta: String, cil: String) {
        check(fm.createSymbolicLinkAtPath(cesta, withDestinationPath = cil, error = null)) { "symlink $cesta" }
    }

    override fun chmod(cesta: String, prava: Int) {
        check(platform.posix.chmod(cesta, prava.toUShort()) == 0) { "chmod $cesta" }
    }

    /** Jako výstup `VACUUM INTO`: `journal_mode = DELETE` přes C API SQLite (zavřená DB, bez SQLiteru). */
    override fun naNeWal(cestaDb: String) = memScoped {
        val pp = alloc<CPointerVar<sqlite3>>()
        check(sqlite3_open_v2(cestaDb, pp.ptr, SQLITE_OPEN_READWRITE, null) == SQLITE_OK) { "open $cestaDb" }
        val db = pp.value
        try {
            check(sqlite3_exec(db, "PRAGMA journal_mode = DELETE", null, null, null) == SQLITE_OK) { "journal_mode" }
        } finally {
            sqlite3_close_v2(db)
        }
    }
}
