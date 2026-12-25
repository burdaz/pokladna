@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.export.NazvyExportu
import cz.ok3nko.pokladna.pozadi.SystemovePozadi
import cz.ok3nko.pokladna.pozadi.UIKitSystemovePozadi
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingFileProtectionComplete
import platform.Foundation.NSDataWritingWithoutOverwriting
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeRegular
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.URLByAppendingPathComponent
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.Foundation.writeToURL
import platform.posix.rename
import kotlin.coroutines.cancellation.CancellationException

/**
 * Soubory exportu a zálohy na iOS (docs/53 kap. 4.1; jediný soubor s výjimkou Z12/Z12b mimo PDF účtenky).
 *
 * - Cíl a zdroj jsou jen `file://` **mimo** [kontejner] aplikace (`PristupUrlIos.povolena`, `realpath` obou stran);
 *   jinak [VysledekSouboru.NeplatnyCil] bez I/O. Přístup přes security-scoped URL a `NSFileCoordinator`.
 * - Zápis, čtení a kopie běží pod systémovou úlohou na pozadí ([podUlohouNaPozadi]); vypršení času = chyba, nic se
 *   nezapíše do DB.
 * - Zápis do výběru **není atomický** (u File Provideru by vznikl dočasný soubor vedle cíle): zkrácení a zápis
 *   v koordinaci; neúplný zápis odhalí povinné zpětné ověření (`TokUlozeni`).
 * - Kopie pro sdílení jen v [adresar] (`tmp/export-csv`, `NSFileProtectionComplete`): `.tmp` → `rename(2)`.
 * - Úklid jen regulárních souborů s platným názvem starších 24 h, bez rekurze; navíc **prázdné** zástupné soubory
 *   s platným názvem v kořeni `tmp/` ([tmpKoren]), které po zrušení výběru nechává saver FileKitu (docs/53 R1).
 * - Do logu jen typ chyby (`domain:code` nebo `simpleName`), nikdy cesta ani název.
 */
@Suppress("TooManyFunctions") // zápis, čtení, kopie a úklid jednoho adresáře na jednom místě
internal class SouboryExportuIos(
    private val adresar: String = NSTemporaryDirectory().trimEnd('/') + "/" + ADRESAR,
    private val tmpKoren: String = NSTemporaryDirectory().trimEnd('/'),
    private val logger: Logger? = null,
    private val kontejner: String = PristupUrlIos.kontejnerAplikace() ?: "/",
    private val ted: () -> Long = { NSDate().timeIntervalSince1970.toLong() },
    private val pozadi: SystemovePozadi = UIKitSystemovePozadi(UIKitSystemovePozadi.NAZEV_SOUBORY),
    private val koordinace: () -> Koordinator = ::SystemovyKoordinator,
) : SouboryExportu {
    companion object {
        const val ADRESAR = "export-csv"
        const val MAX_STARI_S = 24L * 3600
        private const val PRIPONA_TMP = ".tmp"
        private const val TYP_VYPRSELO = "VyprselCasNaPozadi"

        /** Jeden zámek na proces: chrání i při více instancích. */
        private val kopieMutex = Mutex()
    }

    private fun cil(umisteni: VybraneUmisteni) =
        PristupUrlIos.povolena((umisteni as? UmisteniFileKit)?.soubor?.nsUrl, kontejner)

    override suspend fun zapis(cil: VybraneUmisteni, bajty: ByteArray): VysledekSouboru {
        val url = cil(cil) ?: return VysledekSouboru.NeplatnyCil
        return try {
            podUlohouNaPozadi(pozadi, { VysledekSouboru.Chyba(TYP_VYPRSELO) }) {
                PristupUrlIos.sPristupem(url) {
                    PristupUrlIos.zapisKoordinovane(url, koordinace) { nova -> zapisDoUrl(nova, bajty) }
                }
            }.also { if (it is VysledekSouboru.Chyba) logger?.w { "export zapis chyba=${it.typ}" } }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export zapis vyjimka=${typ(e)}" }
            VysledekSouboru.Chyba(typ(e))
        }
    }

    /** Neatomický zápis (zkrácení) do `newURL` z koordinace; nesmí vyhodit výjimku (běží v bloku Objective-C). */
    private fun zapisDoUrl(url: NSURL, bajty: ByteArray): VysledekSouboru = sDaty(bajty) { data ->
        memScoped {
            val nsChyba = alloc<ObjCObjectVar<NSError?>>()
            val ok = data.writeToURL(url, 0u, nsChyba.ptr)
            if (ok) VysledekSouboru.Ok() else VysledekSouboru.Chyba(PristupUrlIos.typ(nsChyba.value))
        }
    }

    /** `NSData` nad polem **bez kopie** (špička paměti = jedno pole, R11); jen po dobu [blok] uvnitř `usePinned`. */
    private fun <T> sDaty(bajty: ByteArray, blok: (NSData) -> T): T = if (bajty.isEmpty()) {
        blok(NSData())
    } else {
        bajty.usePinned { p ->
            blok(NSData.create(bytesNoCopy = p.addressOf(0), length = bajty.size.toULong(), freeWhenDone = false))
        }
    }

    override suspend fun precti(zdroj: VybraneUmisteni, limit: Int): CteniSouboru {
        val url = cil(zdroj) ?: return CteniSouboru.NeplatnyCil
        return try {
            podUlohouNaPozadi(pozadi, { CteniSouboru.Chyba(TYP_VYPRSELO) }) {
                PristupUrlIos.sPristupem(url) { PristupUrlIos.ctiKoordinovane(url, limit, koordinace) }
            }.also { if (it is CteniSouboru.Chyba) logger?.w { "export cteni chyba=${it.typ}" } }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export cteni vyjimka=${typ(e)}" }
            CteniSouboru.Chyba(typ(e))
        }
    }

    override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru {
        if (!NazvyExportu.jePlatny(nazev)) return VysledekSouboru.NeplatnyNazev
        return try {
            podUlohouNaPozadi(pozadi, { VysledekSouboru.Chyba(TYP_VYPRSELO) }) {
                withContext(Dispatchers.IO) { kopieMutex.withLock { zapisKopii(nazev, bajty) } }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export kopie vyjimka=${typ(e)}" }
            VysledekSouboru.Chyba(typ(e))
        }
    }

    private fun zapisKopii(nazev: String, bajty: ByteArray): VysledekSouboru {
        val fm = NSFileManager.defaultManager
        uklidSync()
        if (!pripravAdresar(fm)) return VysledekSouboru.Chyba("Adresar")
        val cil = "$adresar/$nazev"
        val tmp = cil + PRIPONA_TMP
        return try {
            // zbytek po pádu: zápis s WithoutOverwriting by jinak selhal
            fm.removeItemAtPath(tmp, error = null)
            val volby = NSDataWritingFileProtectionComplete or NSDataWritingWithoutOverwriting
            val zapsano = sDaty(bajty) { data -> data.writeToFile(tmp, volby, null) }
            when {
                !zapsano -> VysledekSouboru.Chyba("Zapis")
                rename(tmp, cil) != 0 -> VysledekSouboru.Chyba("Rename")
                else -> VysledekSouboru.Ok(cil)
            }
        } finally {
            // po úspěšném přesunu `.tmp` neexistuje; po chybě nebo zrušení nezůstane rozepsaný soubor
            fm.removeItemAtPath(tmp, error = null)
        }
    }

    /** Adresář s ochranou `Complete` (u existujícího ji nastaví znovu). */
    private fun pripravAdresar(fm: NSFileManager): Boolean {
        val ochrana = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete)
        return fm.createDirectoryAtPath(adresar, true, ochrana, null) &&
            fm.setAttributes(ochrana, ofItemAtPath = adresar, error = null)
    }

    override suspend fun uklid() {
        withContext(Dispatchers.IO) { uklidSync() }
    }

    private fun uklidSync() {
        val hranice = ted() - MAX_STARI_S
        uklidAdresare(hranice)
        uklidKorene(hranice)
    }

    /** `export-csv`: regulární soubory s platným názvem (i `.tmp`) starší 24 h. */
    private fun uklidAdresare(hranice: Long) {
        val fm = NSFileManager.defaultManager
        val nazvy = fm.contentsOfDirectoryAtPath(adresar, error = null) ?: return
        for (nazev in nazvy.filterIsInstance<String>()) {
            val platny = NazvyExportu.jePlatny(nazev) || NazvyExportu.jePlatny(nazev.removeSuffix(PRIPONA_TMP))
            if (platny) smazStarsi(fm, "$adresar/$nazev", hranice, jenPrazdny = false)
        }
    }

    /** Kořen `tmp/`: jen prázdné (0 B) zástupné soubory saveru s platným názvem exportu, starší 24 h. */
    private fun uklidKorene(hranice: Long) {
        val fm = NSFileManager.defaultManager
        val nazvy = fm.contentsOfDirectoryAtPath(tmpKoren, error = null) ?: return
        for (nazev in nazvy.filterIsInstance<String>()) {
            if (NazvyExportu.jePlatny(nazev)) smazStarsi(fm, "$tmpKoren/$nazev", hranice, jenPrazdny = true)
        }
    }

    /**
     * Smaže regulární soubor starší než [hranice]; adresáře a symbolické odkazy ne (`attributesOfItemAtPath` odkaz
     * nenásleduje). Best-effort.
     */
    private fun smazStarsi(fm: NSFileManager, cesta: String, hranice: Long, jenPrazdny: Boolean) {
        val atributy = fm.attributesOfItemAtPath(cesta, error = null) ?: return
        val vyhovujeTyp = atributy[NSFileType] == NSFileTypeRegular &&
            (!jenPrazdny || (atributy[NSFileSize] as? NSNumber)?.longLongValue == 0L)
        val zmeneno = (atributy[NSFileModificationDate] as? NSDate)?.timeIntervalSince1970
        if (vyhovujeTyp && zmeneno != null && zmeneno < hranice) fm.removeItemAtPath(cesta, error = null)
    }

    private fun typ(e: Throwable): String = e::class.simpleName ?: "Throwable"
}

/**
 * Zástupný prázdný soubor pro saver (`UIDocumentPickerViewController(forExportingURLs)`) v [adresar] (výchozí kořen
 * `NSTemporaryDirectory()`; uklízí ho [SouboryExportuIos]). Souborové operace výběru souboru jsou záměrně tady
 * (kontrola SQL Z12/Z12b).
 */
internal fun vytvorZastupce(
    nazev: String,
    pripona: String?,
    adresar: NSURL = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true),
): NSURL? = adresar.URLByAppendingPathComponent(cz.ok3nko.pokladna.soubory.nazevZastupce(nazev, pripona))
    ?.takeIf { NSData().writeToURL(it, true) }

/**
 * UIDocumentPicker pro export vytvoří na vybraném místě prázdný soubor; mažeme ho (jako FileKit), ale jen když je
 * to **regulární soubor** (`removeItemAtURL` maže i adresáře rekurzivně). Kontrolu „mimo kontejner aplikace“
 * (`PristupUrlIos.povolena`) tady nedělá, takže se maže **před** ní. Bezpečné je to jen proto, že kontejner aplikace
 * není v Souborech přístupný (`UIFileSharingEnabled` ani `LSSupportsOpeningDocumentsInPlace` nejsou nastavené);
 * zápis do cíle uvnitř kontejneru [SouboryExportuIos] stejně odmítne.
 * `stop…` jen po úspěšném `start…`. Vrací `true`, když se smazalo.
 */
internal fun smazCil(url: NSURL): Boolean = PristupUrlIos.sPristupem(url) {
    if (jeRegularniSoubor(url)) NSFileManager.defaultManager.removeItemAtURL(url, null) else false
}

private fun jeRegularniSoubor(url: NSURL): Boolean = memScoped {
    val v = alloc<ObjCObjectVar<Any?>>()
    url.getResourceValue(v.ptr, forKey = platform.Foundation.NSURLIsRegularFileKey, error = null) &&
        (v.value as? NSNumber)?.boolValue == true
}
