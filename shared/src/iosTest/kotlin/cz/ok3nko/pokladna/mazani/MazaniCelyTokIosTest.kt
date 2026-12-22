@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDb
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.posix.setenv
import platform.posix.unsetenv

/** [MazaniCelyTok] na simulátoru; `ulozisteDb()` bere Application Support, domov je proto v adresáři testu. */
class MazaniCelyTokIosTest : MazaniCelyTok() {
    private val domov = NSTemporaryDirectory().trimEnd('/') + "/mazani-" + NSUUID().UUIDString

    init {
        check(NSFileManager.defaultManager.createDirectoryAtPath(domov, true, null, null))
        setenv("CFFIXED_USER_HOME", domov, 1)
    }

    override fun uloziste(): UlozisteDb = ulozisteDb()

    override fun sqlDoZavreneDb(prikazy: List<String>) {
        val db = "$domov/Library/Application Support/pokladna/pokladna-playground.db"
        check(NSFileManager.defaultManager.fileExistsAtPath(db)) { "DB není v adresáři testu" }
        sqlDoZavreneDb(db, prikazy)
    }

    override fun poZavreni() {
        unsetenv("CFFIXED_USER_HOME")
        NSFileManager.defaultManager.removeItemAtPath(domov, null)
    }
}
