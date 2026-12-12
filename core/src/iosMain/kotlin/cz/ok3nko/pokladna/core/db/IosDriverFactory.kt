@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.JournalMode
import co.touchlab.sqliter.NO_VERSION_CHECK
import co.touchlab.sqliter.SynchronousFlag
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.value
import platform.Foundation.NSError
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.fileHandleForReadingFromURL

/**
 * iOS: `NativeSqliteDriver` nad SQLiter. SQLiter nastaví z [DatabaseConfiguration.Extended]
 * `foreign_keys`, `recursive_triggers` a `synchronous` na **každém** novém spojení.
 * Verzi neřídí SQLiter (`NO_VERSION_CHECK`; nemá `downgrade` a create/upgrade spouští sám, O1),
 * ale společná [SpravaVerze]. `fullfsync` (O4 v docs/16) se v PR 1 nenastavuje.
 *
 * @param adresar absolutní cesta k adresáři DB (povinná, B3)
 */
internal class IosDriverFactory(private val adresar: String) : DriverFactory {
    override val soubory: SouboryDb = SouboryDbIos(adresar)

    override fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver = NativeSqliteDriver(
        DatabaseConfiguration(
            name = soubor.nazev,
            version = NO_VERSION_CHECK,
            create = {},
            journalMode = JournalMode.WAL,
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
        d
    }
}

/**
 * [SouboryDb] nad Foundation (jen čtení). Chyba přístupu (např. ochrana dat) = Kotlin výjimka
 * s kódem `NSError`, ne `null`; varianty s `error:` – ObjC výjimku by Kotlin nezachytil.
 */
internal class SouboryDbIos(private val adresar: String) : SouboryDb {
    private val fm = NSFileManager.defaultManager

    override fun velikost(nazev: String): Long? = memScoped {
        val cesta = "$adresar/$nazev"
        if (!fm.fileExistsAtPath(cesta)) return null
        val chyba = alloc<ObjCObjectVar<NSError?>>()
        val atributy = fm.attributesOfItemAtPath(cesta, chyba.ptr)
            ?: throw IllegalStateException("Nelze zjistit velikost souboru DB (NSError ${chyba.value?.code})")
        (atributy[NSFileSize] as NSNumber).longLongValue
    }

    override fun ctiZacatek(nazev: String, n: Int): ByteArray = memScoped {
        val chyba = alloc<ObjCObjectVar<NSError?>>()
        val h = NSFileHandle.fileHandleForReadingFromURL(NSURL.fileURLWithPath("$adresar/$nazev"), chyba.ptr)
            ?: throw IllegalStateException("Nelze otevřít soubor DB (NSError ${chyba.value?.code})")
        try {
            val data = h.readDataUpToLength(n.toULong(), chyba.ptr)
                ?: throw IllegalStateException("Nelze číst soubor DB (NSError ${chyba.value?.code})")
            val delka = data.length.toInt()
            if (delka == 0) ByteArray(0) else data.bytes!!.readBytes(delka)
        } finally {
            h.closeAndReturnError(null)
        }
    }
}
