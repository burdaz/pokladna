@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.zaloha.BaleniZipKontejner
import cz.ok3nko.pokladna.core.zaloha.CteniDbSouboruIos
import cz.ok3nko.pokladna.core.zaloha.KompreseZlibIos
import cz.ok3nko.pokladna.core.zaloha.Sha256CommonCrypto
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.posix.errno
import platform.posix.free
import platform.posix.realpath
import kotlin.coroutines.cancellation.CancellationException

/**
 * Úložiště DB aplikace: `Application Support/pokladna`. Existující adresář dostane hned třídu ochrany CUFUA
 * a vyloučení ze zálohy ([OchranaSouboruIos], docs/52 kap. 5.2); nový adresář po prvním otevření driveru.
 */
fun ulozisteDb(): UlozisteDb {
    val podpora = NSFileManager.defaultManager.URLsForDirectory(
        NSApplicationSupportDirectory,
        NSUserDomainMask,
    ).first() as NSURL
    val adresar = checkNotNull(podpora.path) + "/pokladna"
    OchranaSouboruIos.zajistiAdresar(adresar).let { p ->
        if (p.isNotEmpty()) Logger.withTag(Tagy.DB).w { "Ochrana adresáře DB: ${p.joinToString()}" }
    }
    return ulozisteDbVAdresari(adresar)
}

/** Testy: libovolný adresář. */
internal fun ulozisteDbVAdresari(
    adresar: String,
    upravy: UpravySouboruDb = UpravySouboruIos(adresar),
    ochrana: OperaceOchrany = OchranaSouboruIos.SystemoveOperace,
): UlozisteDb = UlozisteDbImpl(
    klic = adresar,
    tovarna = IosDriverFactory(adresar),
    upravy = upravy,
    cteni = { n -> CteciSpojeniIos("$adresar/${n.nazev}") },
    jeIos = true,
    // ZIP zálohy v čistém Kotlinu nad systémovou zlib a CommonCrypto (docs/53 kap. 4.2)
    baleni = BaleniZipKontejner(KompreseZlibIos, ::Sha256CommonCrypto, CteniDbSouboruIos(adresar)),
    // oprava i zpětné čtení vyloučení při každém `otevri` (docs/54 kap. 7.3, R-Z2)
    vZalozeTelefonu = { dbVZaloze(adresar, ochrana) },
    // NOFOLLOW odmítá odkaz v kterékoli části cesty (iOS /var → /private/var): adresář přes realpath
    neduveryhodne = { n, immutable, rozpocet ->
        CteciSpojeniIosNeduveryhodne("${kanonicky(adresar)}/${n.nazev}", immutable, rozpocet)
    },
    neduveryhodneZapis = { n, rozpocet ->
        CteciSpojeniIosNeduveryhodne("${kanonicky(adresar)}/${n.nazev}", false, rozpocet, zapis = true)
    },
)

/** Vyloučení ze zálohy ani po opravě neplatí; výjimka = `true` (jen upozornění, otevření DB nesmí shodit). */
private fun dbVZaloze(adresar: String, ochrana: OperaceOchrany): Boolean = try {
    Problem.ADRESAR_ZALOHA in OchranaSouboruIos.zajistiAdresar(adresar, ochrana)
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    Logger.withTag(Tagy.DB).w { "Vyloučení DB ze zálohy: výjimka ${e::class.simpleName}" }
    true
}

/** `realpath(3)` adresáře (odkazy v cestě k adresáři DB, ne v názvu souboru); chyba = [ChybaSouboruException]. */
internal fun kanonicky(adresar: String): String {
    val p = realpath(adresar, null) ?: throw ChybaSouboruException(errno, ChybaSouboruException.POSIX, false)
    try {
        return p.toKString()
    } finally {
        free(p)
    }
}
