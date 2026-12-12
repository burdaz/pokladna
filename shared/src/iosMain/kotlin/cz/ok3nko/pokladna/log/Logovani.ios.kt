@file:OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package cz.ok3nko.pokladna.log

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.HlavickaExportu
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.log.NastaveniLogu
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSLock
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSTimeZone
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.localTimeZone
import platform.UIKit.UIDevice
import platform.posix.uname
import platform.posix.utsname
import kotlin.experimental.ExperimentalNativeApi

private object DrzakLogovani {
    val zamek = NSLock()
    var logovani: Logovani? = null
    var platforma: PlatformaExportu? = null
}

/**
 * Inicializuje logování procesu a vrátí jedinou instanci (idempotentní, vláknově bezpečné).
 * Logy: `Application Support/logs` – při KAŽDÉM startu vyloučené ze zálohy (`NSURLIsExcludedFromBackupKey`)
 * a s ochranou `CompleteUntilFirstUserAuthentication` (adresář i existující soubory; nové ji zdědí),
 * aby šlo zapisovat i na pozadí při zamčeném zařízení. Exporty: `NSTemporaryDirectory()/export-logu`.
 * Debug podle `Platform.isDebugBinary`: od Verbose + OSLog; release: od Info, jen soubor.
 * Globální Kermit dostane stejné writery jen jako pojistku – kód má používat [Logovani.logger].
 *
 * @throws IllegalStateException při opakovaném volání s jinými parametry
 */
fun inicializujLogovani(): Logovani {
    val (adresar, problemy) = pripravAdresarLogu()
    val nastaveni = NastaveniLogu(adresar = adresar, ladiciBuild = Platform.isDebugBinary)
    DrzakLogovani.zamek.lock()
    try {
        DrzakLogovani.logovani?.let { existujici ->
            check(existujici.nastaveni == nastaveni) { "Logování už je inicializované s jinými parametry" }
            return existujici
        }
        val logovani = Logovani.vytvor(nastaveni)
        Logger.setLogWriters(logovani.writery)
        Logger.setMinSeverity(logovani.minUroven)
        problemy.forEach { logovani.logger.w(tag = Tagy.LOG) { it } }
        val platforma = PlatformaExportu(
            adresar = NSTemporaryDirectory().trimEnd('/') + "/export-logu",
            hlavicka = { hlavicka(nastaveni.ladiciBuild) },
        )
        logovani.uklidExporty(platforma.adresar)
        DrzakLogovani.platforma = platforma
        DrzakLogovani.logovani = logovani
        return logovani
    } finally {
        DrzakLogovani.zamek.unlock()
    }
}

internal actual fun platformaExportu(): PlatformaExportu {
    DrzakLogovani.zamek.lock()
    try {
        return checkNotNull(DrzakLogovani.platforma) { "Nejdřív zavolej inicializujLogovani()" }
    } finally {
        DrzakLogovani.zamek.unlock()
    }
}

/**
 * Vytvoří `Application Support/logs` (vč. nadřazených adresářů) a nastaví ochranu a vyloučení ze zálohy.
 * Selhání nebrání logování; vrátí se jako texty, které se zapíšou do logu hned po vytvoření writeru.
 */
private fun pripravAdresarLogu(): Pair<String, List<String>> {
    val problemy = mutableListOf<String>()
    val fm = NSFileManager.defaultManager
    val podpora = fm.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
    val logy = checkNotNull(podpora.URLByAppendingPathComponent("logs", isDirectory = true))
    val cesta = checkNotNull(logy.path)
    val ochrana = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication)
    if (!fm.createDirectoryAtURL(logy, withIntermediateDirectories = true, attributes = ochrana, error = null)) {
        problemy += "adresář logů nelze vytvořit"
    }
    if (!fm.setAttributes(ochrana, ofItemAtPath = cesta, error = null)) {
        problemy += "ochranu adresáře logů nelze nastavit"
    }
    if (!logy.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)) {
        problemy += "adresář logů nelze vyloučit ze zálohy"
    }
    fm.contentsOfDirectoryAtPath(cesta, error = null)?.forEach { nazev ->
        if (nazev is String && nazev.endsWith(".log") && !fm.setAttributes(ochrana, ofItemAtPath = "$cesta/$nazev", error = null)) {
            problemy += "ochranu souboru $nazev nelze nastavit"
        }
    }
    return cesta to problemy
}

private fun hlavicka(ladici: Boolean): HlavickaExportu {
    val info = NSBundle.mainBundle.infoDictionary
    val verze = info?.get("CFBundleShortVersionString") as? String ?: "?"
    val sestaveni = info?.get("CFBundleVersion") as? String ?: "?"
    val zarizeni = UIDevice.currentDevice
    return HlavickaExportu(
        verzeAplikace = "$verze ($sestaveni)",
        os = "${zarizeni.systemName} ${zarizeni.systemVersion}",
        model = identifikatorModelu(),
        typBuildu = if (ladici) "debug" else "release",
        pasmo = NSTimeZone.localTimeZone.name,
    )
}

/** Přesný model (`iPhone15,2`) z `uname`; `UIDevice.model` vrací jen „iPhone“. */
private fun identifikatorModelu(): String = memScoped {
    val u = alloc<utsname>()
    if (uname(u.ptr) == 0) u.machine.toKString() else UIDevice.currentDevice.model
}
