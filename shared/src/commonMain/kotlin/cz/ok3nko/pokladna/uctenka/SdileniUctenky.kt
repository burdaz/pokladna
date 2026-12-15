package cz.ok3nko.pokladna.uctenka

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.shareFile

/**
 * Otevře systémové sdílení PDF účtenky (FileKit). Soubor se nemaže hned: cílová aplikace ho čte až po návratu,
 * smaže ho úklid po 24 h. E-mail zákazníka aplikace neukládá (docs/34 kap. 8).
 *
 * @throws io.github.vinceglb.filekit.dialogs.FileKitDialogException sdílení nejde spustit
 */
suspend fun sdilejUctenku(cesta: String) {
    FileKit.shareFile(PlatformFile(cesta))
}
