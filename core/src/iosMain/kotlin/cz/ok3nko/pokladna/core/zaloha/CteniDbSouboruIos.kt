@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.ChybaSouboruException
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.S_IFREG_
import cz.ok3nko.pokladna.core.db.otevriBezOdkazu
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.EINTR
import platform.posix.close
import platform.posix.errno
import platform.posix.read

/**
 * Proudové čtení souboru v adresáři DB pro zálohu (snímek, kopie obnovy): `open(O_RDONLY | O_NOFOLLOW)` a `fstat`
 * jen regulární soubor ([otevriBezOdkazu], bez TOCTOU po lstat), pak `read` po blocích s opakováním po `EINTR`.
 */
internal class CteniDbSouboruIos(private val adresar: String) : CteniDbSouboru {
    override fun <T> proudove(n: NazevSouboru, blok: (ctiBlok: (ByteArray) -> Int) -> T): T {
        val fd = checkNotNull(otevriBezOdkazu("$adresar/${n.nazev}", S_IFREG_))
        try {
            return blok { buf -> cti(fd, buf) }
        } finally {
            close(fd)
        }
    }

    /** Naplní [buf] od začátku (nejvýš jedno úspěšné `read`); konec souboru = −1. */
    private fun cti(fd: Int, buf: ByteArray): Int {
        require(buf.isNotEmpty())
        while (true) {
            val r = buf.usePinned { pin -> read(fd, pin.addressOf(0), buf.size.convert()).toInt() }
            if (r > 0) return r
            if (r == 0) return KONEC
            val e = errno
            if (e != EINTR) {
                throw ChybaSouboruException(e, ChybaSouboruException.POSIX, e == EPERM || e == EACCES)
            }
        }
    }

    private companion object {
        const val KONEC = -1
        const val EPERM = ChybaSouboruException.EPERM
        const val EACCES = ChybaSouboruException.EACCES
    }
}
