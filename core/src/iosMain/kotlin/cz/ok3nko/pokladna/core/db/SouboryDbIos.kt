@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.value
import platform.Foundation.NSCocoaErrorDomain
import platform.Foundation.NSError
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeSymbolicLink
import platform.Foundation.NSNumber
import platform.Foundation.NSPOSIXErrorDomain
import platform.Foundation.NSURL
import platform.Foundation.NSUnderlyingErrorKey
import platform.Foundation.fileHandleForReadingFromURL

/**
 * [SouboryDb] nad Foundation (jen čtení). Chyba přístupu (např. ochrana dat) = [ChybaSouboruException]
 * s kódem `NSError`, ne `null`; varianty s `error:` – ObjC výjimku by Kotlin nezachytil.
 *
 * Oprava PR 1 (docs/22 kap. 1 nález 1): `fileExistsAtPath == false` platí i pro nepřístupnou cestu,
 * proto se existence zjišťuje jen z `attributesOfItemAtPath` (lstat: odkaz se nenásleduje).
 */
internal class SouboryDbIos(private val adresar: String) : SouboryDb {
    override fun velikost(nazev: String): Long? =
        atributy("$adresar/$nazev")?.let { (it[NSFileSize] as NSNumber).longLongValue }

    override fun ctiZacatek(nazev: String, n: Int): ByteArray = memScoped {
        val chyba = alloc<ObjCObjectVar<NSError?>>()
        val h = NSFileHandle.fileHandleForReadingFromURL(NSURL.fileURLWithPath("$adresar/$nazev"), chyba.ptr)
            ?: throw chyba.value.naChybuSouboru()
        try {
            val data = h.readDataUpToLength(n.toULong(), chyba.ptr) ?: throw chyba.value.naChybuSouboru()
            val delka = data.length.toInt()
            if (delka == 0) ByteArray(0) else data.bytes!!.readBytes(delka)
        } finally {
            h.closeAndReturnError(null)
        }
    }
}

/** lstat přes Foundation: `null` = neexistuje (jen ENOENT), odkaz = výjimka, jiná chyba = výjimka. */
internal fun atributy(cesta: String): Map<Any?, *>? = memScoped {
    val chyba = alloc<ObjCObjectVar<NSError?>>()
    val a = NSFileManager.defaultManager.attributesOfItemAtPath(cesta, chyba.ptr)
    if (a == null) {
        val e = chyba.value
        if (e.neexistuje()) return null
        throw e.naChybuSouboru()
    }
    if (a[NSFileType] == NSFileTypeSymbolicLink) throw ChybaSouboruException.symlink()
    a
}

private val COCOA_NEEXISTUJE = setOf(4L, 260L) // NSFileNoSuchFileError, NSFileReadNoSuchFileError
private val COCOA_PRISTUP = setOf(257L, 513L) // NSFileReadNoPermissionError, NSFileWriteNoPermissionError
private val POSIX_PRISTUP = setOf(ChybaSouboruException.EPERM.toLong(), ChybaSouboruException.EACCES.toLong())

private fun NSError.podrizena(): NSError? = userInfo[NSUnderlyingErrorKey] as? NSError

/** Neexistuje jen při ENOENT: Cocoa 4/260 bez podřízené chyby nebo s podřízeným POSIX ENOENT. */
internal fun NSError?.neexistuje(): Boolean {
    if (this == null) return false
    if (domain == NSPOSIXErrorDomain) return code == ChybaSouboruException.ENOENT.toLong()
    if (domain != NSCocoaErrorDomain || code !in COCOA_NEEXISTUJE) return false
    val p = podrizena() ?: return true
    return p.domain == NSPOSIXErrorDomain && p.code == ChybaSouboruException.ENOENT.toLong()
}

internal fun NSError?.naChybuSouboru(): ChybaSouboruException {
    if (this == null) return ChybaSouboruException(-1, "NSError", pristup = false)
    val p = podrizena()
    val pristup = (domain == NSCocoaErrorDomain && code in COCOA_PRISTUP) ||
        (domain == NSPOSIXErrorDomain && code in POSIX_PRISTUP) ||
        (p != null && p.domain == NSPOSIXErrorDomain && p.code in POSIX_PRISTUP)
    return ChybaSouboruException(code.toInt(), domain ?: "?", pristup)
}
