@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSCocoaErrorDomain
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeSymbolicLink
import platform.Foundation.NSNumber
import platform.Foundation.NSPOSIXErrorDomain
import platform.Foundation.NSUnderlyingErrorKey
import platform.posix.EINTR
import platform.posix.O_NONBLOCK
import platform.posix.O_NOFOLLOW
import platform.posix.O_RDONLY
import platform.posix.close
import platform.posix.errno
import platform.posix.fstat
import platform.posix.open
import platform.posix.read
import platform.posix.stat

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

    /** `open(O_NOFOLLOW)` + `fstat` jen regulární soubor (bz 4); neexistující = výjimka (volající ověřil velikost). */
    override fun ctiZacatek(nazev: String, n: Int): ByteArray =
        ctiRegularni("$adresar/$nazev", n) ?: throw ChybaSouboruException(
            ChybaSouboruException.ENOENT,
            ChybaSouboruException.POSIX,
            pristup = false,
        )
}

internal const val S_IFMT_ = 0xF000
internal const val S_IFREG_ = 0x8000
internal const val S_IFDIR_ = 0x4000
private const val ELOOP = 62
private val POSIX_PRISTUP_INT = setOf(ChybaSouboruException.EPERM, ChybaSouboruException.EACCES)

/**
 * `open(O_RDONLY | O_NOFOLLOW)` a `fstat` na otevřeném popisovači (bez TOCTOU po lstat, bz 4): odkaz
 * (`ELOOP`) = [ChybaSouboruException.symlink], jiný typ než [ocekavanyTyp] = [ChybaSouboruException.neniSoubor].
 * Vrací popisovač; `null` jen při `ENOENT` a [povolitNeexistujici].
 */
internal fun otevriBezOdkazu(cesta: String, ocekavanyTyp: Int, povolitNeexistujici: Boolean = false): Int? {
    // O_NONBLOCK: FIFO podstrčený místo souboru neblokuje `open` (typ ověří `fstat` níže); regulární soubor beze změny
    val fd = open(cesta, O_RDONLY or O_NOFOLLOW or O_NONBLOCK)
    if (fd < 0) {
        val e = errno
        if (e == ChybaSouboruException.ENOENT && povolitNeexistujici) return null
        if (e == ELOOP) throw ChybaSouboruException.symlink()
        throw ChybaSouboruException(e, ChybaSouboruException.POSIX, e in POSIX_PRISTUP_INT)
    }
    val typ = memScoped {
        val st = alloc<stat>()
        if (fstat(fd, st.ptr) != 0) {
            val e = errno
            close(fd)
            throw ChybaSouboruException(e, ChybaSouboruException.POSIX, e in POSIX_PRISTUP_INT)
        }
        st.st_mode.toInt() and S_IFMT_
    }
    if (typ != ocekavanyTyp) {
        close(fd)
        throw ChybaSouboruException.neniSoubor()
    }
    return fd
}

/** Nejvýš [max] bajtů regulárního souboru; `null` = neexistuje (ENOENT). */
internal fun ctiRegularni(cesta: String, max: Int): ByteArray? {
    val fd = otevriBezOdkazu(cesta, S_IFREG_, povolitNeexistujici = true) ?: return null
    try {
        val buf = ByteArray(max)
        var precteno = 0
        buf.usePinned { pin ->
            while (precteno < max) {
                val r = read(fd, pin.addressOf(precteno), (max - precteno).convert()).toInt()
                if (r < 0) {
                    val e = errno
                    if (e == EINTR) continue
                    throw ChybaSouboruException(e, ChybaSouboruException.POSIX, e in POSIX_PRISTUP_INT)
                }
                if (r == 0) break
                precteno += r
            }
        }
        return buf.copyOf(precteno)
    } finally {
        close(fd)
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
