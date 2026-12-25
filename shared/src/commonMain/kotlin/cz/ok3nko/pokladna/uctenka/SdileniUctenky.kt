package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.export.nastaveniSdileni
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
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
    FileKit.shareFile(PlatformFile(cesta), nastaveniSdileni())
}

/**
 * Přečte PDF účtenky pro systémový tisk (docs/47 kap. 5.4): systém dostane jen bajty přes deskriptor. Soubor v cache
 * `uctenky/` smaže úklid po 24 h jako u sdílení (mazání souborů mimo výjimky Z12 hlídá `kontrola-sql`).
 */
suspend fun nactiUctenkuKTisku(cesta: String): ByteArray = withContext(Dispatchers.IO) {
    PlatformFile(cesta).readBytes()
}
