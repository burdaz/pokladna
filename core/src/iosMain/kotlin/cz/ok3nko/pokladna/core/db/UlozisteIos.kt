@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.posix.errno
import platform.posix.free
import platform.posix.realpath

/** Úložiště DB aplikace: `Application Support/pokladna` (ochrana a vyloučení ze zálohy: PR 7). */
fun ulozisteDb(): UlozisteDb {
    val podpora = NSFileManager.defaultManager.URLsForDirectory(
        NSApplicationSupportDirectory,
        NSUserDomainMask,
    ).first() as NSURL
    return ulozisteDbVAdresari(checkNotNull(podpora.path) + "/pokladna")
}

/** Testy: libovolný adresář. */
internal fun ulozisteDbVAdresari(adresar: String, upravy: UpravySouboruDb = UpravySouboruIos(adresar)): UlozisteDb =
    UlozisteDbImpl(
        klic = adresar,
        tovarna = IosDriverFactory(adresar),
        upravy = upravy,
        cteni = { n -> CteciSpojeniIos("$adresar/${n.nazev}") },
        jeIos = true,
        // NOFOLLOW odmítá odkaz v kterékoli části cesty (iOS /var → /private/var): adresář přes realpath
        neduveryhodne = { n, immutable, rozpocet ->
            CteciSpojeniIosNeduveryhodne("${kanonicky(adresar)}/${n.nazev}", immutable, rozpocet)
        },
        neduveryhodneZapis = { n, rozpocet ->
            CteciSpojeniIosNeduveryhodne("${kanonicky(adresar)}/${n.nazev}", false, rozpocet, zapis = true)
        },
    )

/** `realpath(3)` adresáře (odkazy v cestě k adresáři DB, ne v názvu souboru); chyba = [ChybaSouboruException]. */
private fun kanonicky(adresar: String): String {
    val p = realpath(adresar, null) ?: throw ChybaSouboruException(errno, ChybaSouboruException.POSIX, false)
    try {
        return p.toKString()
    } finally {
        free(p)
    }
}
