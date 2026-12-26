@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.export.NazvyExportu
import cz.ok3nko.pokladna.pozadi.SystemovePozadi
import cz.ok3nko.pokladna.pozadi.UIKitSystemovePozadi
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingFileProtectionComplete
import platform.Foundation.NSDataWritingWithoutOverwriting
import platform.Foundation.NSDate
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
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.posix.ENOENT
import platform.posix.errno
import platform.posix.rename
import platform.posix.unlink
import kotlin.coroutines.cancellation.CancellationException

/**
 * Soubory exportu a zálohy na iOS (docs/53 kap. 4.1, Q14 B; jediný soubor s výjimkou Z12/Z12b mimo PDF účtenky).
 *
 * - **Uložení** (rozhodnutí autora 26. 12. 2026): [pripravUlozeni] zapíše hotovou kopii do [adresarUlozeni]
 *   (`tmp/export-ulozeni`), systémový výběr ji zkopíruje do cíle (`asCopy`) cestou poskytovatele. Aplikace mimo
 *   kontejner **nezapisuje**; [zapis] jen ověří `file://`. Kopie se smaže po výběru ([uvolniUlozeni]) a před
 *   ověřením, které čte cíl.
 * - **Čtení** (ověření, obnova, logo): jen `file://`, koordinovaně, přes deskriptor; kontrola „mimo [kontejner]“
 *   nad skutečnou cestou otevřeného souboru (`PristupUrlIos`). Jinak [VysledekSouboru.NeplatnyCil] / `NeplatnyCil`.
 * - Čtení a kopie běží pod systémovou úlohou na pozadí ([podUlohouNaPozadi]); vypršení času = chyba, nic se
 *   nezapíše do DB.
 * - Kopie pro sdílení v [adresar] (`tmp/export-csv`), kopie pro uložení v [adresarUlozeni]; obě `.tmp` →
 *   `rename(2)`, `NSFileProtectionComplete`.
 * - Úklid jen regulárních souborů s platným názvem starších 24 h, bez rekurze; navíc **prázdné** zástupné soubory
 *   s platným názvem v kořeni `tmp/` ([tmpKoren]) po dřívějších verzích (docs/53 R1).
 * - Do logu jen typ chyby (`domain:code`, `POSIX:errno`, `simpleName`) nebo pevný důvod, nikdy cesta ani název.
 */
@Suppress("TooManyFunctions", "LongParameterList") // zápis kopií, čtení a úklid adresářů na jednom místě
internal class SouboryExportuIos(
    private val adresar: String = NSTemporaryDirectory().trimEnd('/') + "/" + ADRESAR,
    private val tmpKoren: String = NSTemporaryDirectory().trimEnd('/'),
    private val logger: Logger? = null,
    private val kontejner: String = PristupUrlIos.kontejnerAplikace() ?: "/",
    private val ted: () -> Long = { NSDate().timeIntervalSince1970.toLong() },
    private val pozadi: SystemovePozadi = UIKitSystemovePozadi(UIKitSystemovePozadi.NAZEV_SOUBORY),
    private val koordinace: () -> Koordinator = ::SystemovyKoordinator,
    private val adresarUlozeni: String = adresarKopieUlozeni(),
) : SouboryExportu {
    companion object {
        const val ADRESAR = "export-csv"
        const val ADRESAR_ULOZENI = "export-ulozeni"
        const val MAX_STARI_S = 24L * 3600
        private const val PRIPONA_TMP = ".tmp"
        private const val TYP_VYPRSELO = "VyprselCasNaPozadi"

        /** Jeden zámek na proces: chrání i při více instancích. */
        private val kopieMutex = Mutex()
    }

    /** `file://` URL vybraného umístění, jinak `null` (zaloguje důvod). */
    private fun souborova(umisteni: VybraneUmisteni, op: String): NSURL? =
        PristupUrlIos.souborova((umisteni as? UmisteniFileKit)?.soubor?.nsUrl)
            ?: null.also { zalogujOdmitnuti(op, PristupUrlIos.DUVOD_NENI_FILE) }

    private fun zalogujOdmitnuti(op: String, duvod: String) {
        logger?.w { "export cil neplatny op=$op duvod=$duvod" }
    }

    /** Soubor do cíle zkopíroval systémový výběr z [pripravUlozeni]; tady se nic nezapisuje. */
    override suspend fun zapis(cil: VybraneUmisteni, bajty: ByteArray): VysledekSouboru =
        if (souborova(cil, "zapis") == null) VysledekSouboru.NeplatnyCil else VysledekSouboru.Ok()

    /** `NSData` nad polem **bez kopie** (špička paměti = jedno pole, R11); jen po dobu [blok] uvnitř `usePinned`. */
    private fun <T> sDaty(bajty: ByteArray, blok: (NSData) -> T): T = if (bajty.isEmpty()) {
        blok(NSData())
    } else {
        bajty.usePinned { p ->
            blok(NSData.create(bytesNoCopy = p.addressOf(0), length = bajty.size.toULong(), freeWhenDone = false))
        }
    }

    override suspend fun precti(zdroj: VybraneUmisteni, limit: Int): CteniSouboru {
        val url = souborova(zdroj, "cteni") ?: return CteniSouboru.NeplatnyCil
        return try {
            var duvod: String? = null
            podUlohouNaPozadi(pozadi, { CteniSouboru.Chyba(TYP_VYPRSELO) }) {
                PristupUrlIos.sPristupem(url) {
                    PristupUrlIos.ctiKoordinovane(url, limit, kontejner, koordinace) { duvod = it }
                }
            }.also {
                duvod?.let { d -> zalogujOdmitnuti("cteni", d) }
                if (it is CteniSouboru.Chyba) logger?.w { "export cteni chyba=${it.typ}" }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export cteni vyjimka=${typ(e)}" }
            CteniSouboru.Chyba(typ(e))
        }
    }

    override suspend fun pripravUlozeni(nazev: String, bajty: ByteArray): VysledekSouboru =
        zapisKopiiBezpecne(adresarUlozeni, nazev, bajty, "ulozeni")

    override suspend fun uvolniUlozeni(nazev: String): Boolean {
        if (!NazvyExportu.jePlatny(nazev)) return true
        return withContext(Dispatchers.IO) {
            kopieMutex.withLock {
                // podle známé cesty, nikdy podle URL z výběru; „neexistuje“ = hotovo
                val chyba = if (unlink("$adresarUlozeni/$nazev") == 0) 0 else errno
                val ok = chyba == 0 || chyba == ENOENT
                if (!ok) logger?.w { "export uvolneni kopie chyba=POSIX:$chyba" }
                ok
            }
        }
    }

    override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru =
        zapisKopiiBezpecne(adresar, nazev, bajty, "kopie")

    private suspend fun zapisKopiiBezpecne(cilAdresar: String, nazev: String, bajty: ByteArray, op: String) =
        if (!NazvyExportu.jePlatny(nazev)) {
            VysledekSouboru.NeplatnyNazev
        } else {
            try {
                podUlohouNaPozadi(pozadi, { VysledekSouboru.Chyba(TYP_VYPRSELO) }) {
                    withContext(Dispatchers.IO) { kopieMutex.withLock { zapisKopii(cilAdresar, nazev, bajty) } }
                }.also { if (it is VysledekSouboru.Chyba) logger?.w { "export $op chyba=${it.typ}" } }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "export $op vyjimka=${typ(e)}" }
                VysledekSouboru.Chyba(typ(e))
            }
        }

    private fun zapisKopii(cilAdresar: String, nazev: String, bajty: ByteArray): VysledekSouboru {
        val fm = NSFileManager.defaultManager
        uklidSync()
        if (!pripravAdresar(fm, cilAdresar)) return VysledekSouboru.Chyba("Adresar")
        val cil = "$cilAdresar/$nazev"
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
    private fun pripravAdresar(fm: NSFileManager, cesta: String): Boolean {
        val ochrana = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete)
        return fm.createDirectoryAtPath(cesta, true, ochrana, null) &&
            fm.setAttributes(ochrana, ofItemAtPath = cesta, error = null)
    }

    override suspend fun uklid() {
        withContext(Dispatchers.IO) { uklidSync() }
    }

    private fun uklidSync() {
        val hranice = ted() - MAX_STARI_S
        uklidAdresare(adresar, hranice)
        uklidAdresare(adresarUlozeni, hranice)
        uklidKorene(hranice)
    }

    /** `export-csv` a `export-ulozeni`: regulární soubory s platným názvem (i `.tmp`) starší 24 h. */
    private fun uklidAdresare(cesta: String, hranice: Long) {
        val fm = NSFileManager.defaultManager
        val nazvy = fm.contentsOfDirectoryAtPath(cesta, error = null) ?: return
        for (nazev in nazvy.filterIsInstance<String>()) {
            val platny = NazvyExportu.jePlatny(nazev) || NazvyExportu.jePlatny(nazev.removeSuffix(PRIPONA_TMP))
            if (platny) smazStarsi(fm, "$cesta/$nazev", hranice, jenPrazdny = false)
        }
    }

    /** Kořen `tmp/`: jen prázdné (0 B) zástupné soubory dřívějšího saveru s platným názvem exportu, starší 24 h. */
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

/** Adresář kopií pro systémové uložení (`tmp/export-ulozeni`). */
internal fun adresarKopieUlozeni(): String =
    NSTemporaryDirectory().trimEnd('/') + "/" + SouboryExportuIos.ADRESAR_ULOZENI

/**
 * Hotová kopie z `pripravUlozeni` pro systémový výběr (`asCopy`): jen platný název exportu, jen regulární soubor
 * v pevném [adresar]. `null` = kopie není (výběr se neotevře). Souborové operace výběru jsou záměrně tady (Z12/Z12b).
 */
internal fun kopieProVyber(nazev: String, adresar: String = adresarKopieUlozeni()): NSURL? {
    val cesta = "$adresar/$nazev"
    // attributesOfItemAtPath odkaz nenásleduje: symbolický odkaz není regulární soubor
    val regularni = NazvyExportu.jePlatny(nazev) &&
        NSFileManager.defaultManager.attributesOfItemAtPath(cesta, error = null)?.get(NSFileType) == NSFileTypeRegular
    return if (regularni) NSURL.fileURLWithPath(cesta) else null
}
