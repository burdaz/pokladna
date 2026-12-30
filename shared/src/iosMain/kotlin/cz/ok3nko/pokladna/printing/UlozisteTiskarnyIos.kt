@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeRegular
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy
import platform.posix.rename

/**
 * Profil tiskárny na iPhonu (docs/47 U-A, docs/53 kap. 6.2; výjimka Z12/Z12b, Q5): `Application Support/tiskarna.cfg`
 * ve [FormatProfilu], mimo zálohy iCloudu i Finderu, čitelný po prvním odemčení. Zápis je atomický (`.tmp` →
 * `rename(2)`), poškozený nebo cizí obsah = `null`. Jeden proces, proto stačí zámek v paměti;
 * je společný všem instancím, protože soubor sdílí ostrý a zkušební graf (docs/56 kap. 3.2).
 */
internal class UlozisteTiskarnyIos(private val adresar: String = adresarAplikace(), logger: Logger? = null) :
    UlozisteTiskarny {
    private val log = logger?.withTag(Tagy.TISK)
    private val soubor = "$adresar/$SOUBOR"
    private val tmp = "$soubor.tmp"
    private val zamek = zamekProfiluProcesu

    override suspend fun nacti(): ProfilTiskarny? = withContext(Dispatchers.IO) { cti() }

    override suspend fun uloz(p: ProfilTiskarny): Boolean = withContext(Dispatchers.IO) { zamek.withLock { zapis(p) } }

    override suspend fun uprav(zmena: (ProfilTiskarny) -> ProfilTiskarny?): Boolean = withContext(Dispatchers.IO) {
        zamek.withLock {
            val novy = cti()?.let(zmena)
            novy == null || zapis(novy)
        }
    }

    override suspend fun zapomen() {
        withContext(Dispatchers.IO) {
            zamek.withLock {
                val fm = NSFileManager.defaultManager
                fm.removeItemAtPath(tmp, error = null)
                if (!fm.removeItemAtPath(soubor, error = null) && fm.fileExistsAtPath(soubor)) {
                    log?.w { "Tisk: profil se nesmazal" }
                }
            }
        }
    }

    /** Nikdy nehází: chybějící, příliš velký, poškozený nebo nečitelný soubor = `null`. */
    private fun cti(): ProfilTiskarny? {
        val atributy = NSFileManager.defaultManager.attributesOfItemAtPath(soubor, error = null)
        val data = atributy?.takeIf(::jeCitelny)?.let { NSData.dataWithContentsOfFile(soubor) }
        if (atributy != null && data == null) log?.w { "Tisk: profil se nenačetl" }
        return data?.let { FormatProfilu.dekoduj(it.bajty()) }
    }

    /** Jen běžný soubor do limitu formátu (víc se ani nenačte do paměti). */
    private fun jeCitelny(atributy: Map<Any?, *>): Boolean {
        val velikost = (atributy[NSFileSize] as? NSNumber)?.longLongValue
        return atributy[NSFileType] == NSFileTypeRegular && velikost != null && velikost <= FormatProfilu.MAX_BAJTU
    }

    private fun NSData.bajty(): ByteArray {
        val delka = length.toInt()
        if (delka == 0) return ByteArray(0)
        return ByteArray(delka).also { cil -> cil.usePinned { memcpy(it.addressOf(0), bytes, length) } }
    }

    private fun zapis(p: ProfilTiskarny): Boolean {
        if (!FormatProfilu.jePlatny(p)) return false
        val fm = NSFileManager.defaultManager
        // vyloučení ze zálohy se nastaví ještě na `.tmp` (přejmenování ho zachová), nikdy nevznikne zálohovaný profil
        val ok = fm.createDirectoryAtPath(adresar, true, null, null) &&
            zapisTmp(FormatProfilu.zakoduj(p)) &&
            vyluc(tmp) &&
            rename(tmp, soubor) == 0
        if (!ok) {
            fm.removeItemAtPath(tmp, error = null)
            log?.w { "Tisk: profil se nezapsal" }
        }
        return ok
    }

    private fun zapisTmp(bajty: ByteArray): Boolean = bajty.usePinned { pin ->
        val data = NSData.create(bytes = pin.addressOf(0), length = bajty.size.toULong())
        data.writeToFile(tmp, NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication, null)
    }

    private fun vyluc(cesta: String): Boolean =
        NSURL.fileURLWithPath(cesta).setResourceValue(NSNumber(bool = true), NSURLIsExcludedFromBackupKey, null)

    private companion object {
        const val SOUBOR = "tiskarna.cfg"

        fun adresarAplikace(): String = NSSearchPathForDirectoriesInDomains(
            NSApplicationSupportDirectory,
            NSUserDomainMask,
            true,
        ).first() as String
    }
}
