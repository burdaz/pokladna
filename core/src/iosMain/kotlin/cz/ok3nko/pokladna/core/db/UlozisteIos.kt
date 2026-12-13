@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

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
    )
