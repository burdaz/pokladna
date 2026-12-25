package cz.ok3nko.pokladna.export

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.shareFile

/**
 * Otevře systémové sdílení kopie exportu (FileKit). Kopie se nemaže hned: cílová aplikace ji čte až po návratu,
 * smaže ji úklid po 24 h (`SouboryExportu.uklid`). MIME určí FileKit z přípony názvu (docs/41 E2).
 *
 * @throws io.github.vinceglb.filekit.dialogs.FileKitDialogException sdílení nejde spustit
 */
suspend fun sdilejExport(cesta: String) {
    FileKit.shareFile(PlatformFile(cesta), nastaveniSdileni())
}
