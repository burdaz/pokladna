@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSDataWritingWithoutOverwriting
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile
import kotlin.coroutines.cancellation.CancellationException

/**
 * Sonda dostupnosti chráněných dat (docs/52 kap. 3.4, Q5 A) přes soubor `Application Support/sonda-ochrany`
 * (1 B, třída `CompleteUntilFirstUserAuthentication` jako DB, vyloučený ze zálohy, mimo adresář DB):
 * - `true` = sonda je čitelná (chráněná data jsou dostupná: po prvním odemčení);
 * - `false` = přístup odepřen (`EPERM`/`EACCES`: před prvním odemčením);
 * - `null` = jiná chyba, nebo ochrana souborů DB v tomto běhu hlásí neopravitelnou třídu (`SOUBOR_TRIDA`, B5) –
 *   sonda by jinak vrátila `true` u nečitelné DB a I/O chyba by se mohla vyhodnotit jako trvalá.
 *
 * Pro otevření DB je `null` bezpečné (I/O chyba → `NedostupnaDoOdemceni`, nic se neodkládá). Nikdy nehází
 * (kromě zrušení korutiny). Bez logu (volá se často); cestu nikdy nevrací ani nezapisuje.
 */
fun chranenaDataDostupnaIos(): Boolean? = try {
    if (OchranaSouboruIos.tridaNeopravitelna) {
        null
    } else {
        val podpora = NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask)
            .firstOrNull() as? NSURL
        podpora?.path?.let { sonda("$it/$NAZEV_SONDY") }
    }
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
    null
}

private const val NAZEV_SONDY = "sonda-ochrany"

/** Sonda nad souborem [cesta] (testy: libovolná cesta). Chybějící soubor se založí (i nadřazený adresář). */
internal fun sonda(cesta: String): Boolean? {
    try {
        if (atributy(cesta) == null) zaloz(cesta)
        ctiRegularni(cesta, 1) ?: return null
        return true
    } catch (e: ChybaSouboruException) {
        return if (e.pristup) false else null
    }
}

private fun zaloz(cesta: String) = memScoped {
    val fm = NSFileManager.defaultManager
    val adresar = cesta.substringBeforeLast('/')
    val ochrana = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication)
    val e = alloc<ObjCObjectVar<NSError?>>()
    if (!fm.createDirectoryAtPath(adresar, withIntermediateDirectories = true, attributes = ochrana, error = e.ptr)) {
        throw e.value.naChybuSouboru()
    }
    val b = byteArrayOf(1)
    val data = b.usePinned { NSData.create(bytes = it.addressOf(0), length = b.size.toULong()) }
    val zapsano = data.writeToFile(
        cesta,
        options = NSDataWritingWithoutOverwriting or NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication,
        error = e.ptr,
    )
    // souběžné založení (soubor už existuje) nevadí: rozhodne čtení
    if (!zapsano && atributy(cesta) == null) throw e.value.naChybuSouboru()
    NSURL.fileURLWithPath(cesta)
        .setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
}
