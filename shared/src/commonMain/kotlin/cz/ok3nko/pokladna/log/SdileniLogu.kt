// Soubor patří ke sdílení logu (sdilejLog); PlatformaExportu je jen jeho pomocný typ.
@file:Suppress("MatchingDeclarationName")

package cz.ok3nko.pokladna.log

import cz.ok3nko.pokladna.core.log.HlavickaExportu
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.export.nastaveniSdileni
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.shareFile

/**
 * Platformní údaje pro export logu: cílový adresář (`…/export-logu`, mimo zálohy) a hlavička.
 * Nastaví je `inicializujLogovani`.
 */
internal class PlatformaExportu(val adresar: String, val hlavicka: () -> HlavickaExportu)

/** Údaje z `inicializujLogovani`; před inicializací vyhodí `IllegalStateException`. */
internal expect fun platformaExportu(): PlatformaExportu

/**
 * Připraví export logu (úklid starých exportů → soubor `pokladna-log-<UTC>.txt` se znovu
 * redigovaným obsahem) a otevře systémové sdílení (FileKit). Export se nemaže hned: na Androidu
 * cílová aplikace čte soubor až po návratu; smaže ho úklid při dalším exportu nebo startu (po 24 h).
 *
 * @throws kotlinx.io.IOException export nejde zapsat; `FileKitDialogException` sdílení nejde spustit
 */
suspend fun Logovani.sdilejLog() {
    val platforma = platformaExportu()
    val cesta = pripravExport(platforma.hlavicka(), platforma.adresar)
    FileKit.shareFile(PlatformFile(cesta), nastaveniSdileni())
}
