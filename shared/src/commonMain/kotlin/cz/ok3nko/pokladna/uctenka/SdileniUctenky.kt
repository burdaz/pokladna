package cz.ok3nko.pokladna.uctenka

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.dialogs.shareFile
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Otevře systémové sdílení PDF účtenky (FileKit). Soubor se nemaže hned: cílová aplikace ho čte až po návratu,
 * smaže ho úklid po 24 h. E-mail zákazníka aplikace neukládá (docs/34 kap. 8).
 *
 * @throws io.github.vinceglb.filekit.dialogs.FileKitDialogException sdílení nejde spustit
 */
suspend fun sdilejUctenku(cesta: String) {
    FileKit.shareFile(PlatformFile(cesta))
}

/**
 * Přečte PDF účtenky pro systémový tisk (docs/47 kap. 5.4) a soubor hned smaže: systém dostane jen bajty přes
 * deskriptor, soubor nikomu dalšímu nepatří. Nepovede-li se smazat, odstraní ho úklid po 24 h.
 */
suspend fun nactiUctenkuKTisku(cesta: String): ByteArray = withContext(Dispatchers.IO) {
    val soubor = PlatformFile(cesta)
    val data = soubor.readBytes()
    try {
        soubor.delete(mustExist = false)
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
        // best-effort, viz výše
    }
    data
}
