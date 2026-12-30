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
fun ulozisteDb(): UlozisteDb = ulozisteDbVAdresari(adresarVPodpore("pokladna"))

/**
 * Úložiště DB zkoušky (docs/56 kap. 3.2): `Application Support/zkouska`, nikdy ne adresář ostré evidence. Stejná
 * ochrana a vyloučení ze zálohy; adresář je dostane hned při založení.
 */
fun ulozisteDbZkousky(): UlozisteDb = ulozisteZkousky(NAZEV_ADRESARE_ZKOUSKY)

/** Úložiště značky „zkouška proběhla“: `Application Support/zkouska-znacka`, mimo zkoušku i ostrou evidenci. */
fun ulozisteZnackyZkousky(): UlozisteDb = ulozisteZkousky(NAZEV_ADRESARE_ZNACKY)

private fun ulozisteZkousky(nazev: String): UlozisteDb = adresarVPodpore(nazev).let { adresar ->
    ulozisteDbVAdresari(adresar, UpravySVyloucenim(adresar, UpravySouboruIos(adresar)))
}

/** Adresář [nazev] v `Application Support`; existující dostane ochranu a vyloučení ze zálohy. */
private fun adresarVPodpore(nazev: String): String {
    val podpora = NSFileManager.defaultManager.URLsForDirectory(
        NSApplicationSupportDirectory,
        NSUserDomainMask,
    ).first() as NSURL
    return (checkNotNull(podpora.path) + "/" + nazev).also(::zajistiOchranu)
}

private fun zajistiOchranu(adresar: String) {
    val problemy = OchranaSouboruIos.zajistiAdresar(adresar)
    if (problemy.isNotEmpty()) loggerSouboru(adresar).w { "Ochrana adresáře DB: ${problemy.joinToString()}" }
}

/** Log práce se soubory v [adresar]: řádky zkoušky se od ostré evidence poznají podle tagu. */
internal fun loggerSouboru(adresar: String): Logger = Logger.withTag(
    when (adresar.substringAfterLast('/')) {
        NAZEV_ADRESARE_ZKOUSKY, NAZEV_ADRESARE_ZNACKY -> "${Tagy.ZKOUSKA}.${Tagy.DB}"
        else -> Tagy.DB
    },
)

/** Nový adresář je vyloučený ze zálohy hned: v adresáři značky se driver, který to jinak zařídí, nikdy neotevře. */
private class UpravySVyloucenim(private val adresar: String, private val upravy: UpravySouboruDb) :
    UpravySouboruDb by upravy {
    override fun zalozAdresar() {
        upravy.zalozAdresar()
        zajistiOchranu(adresar)
    }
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
    loggerSouboru(adresar).w { "Vyloučení DB ze zálohy: výjimka ${e::class.simpleName}" }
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
