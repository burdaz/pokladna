package cz.ok3nko.pokladna.export

import io.github.vinceglb.filekit.dialogs.FileKitShareSettings

/**
 * Nastavení systémového sdílení (FileKit). Android: výchozí. iOS: bez Schránky, Kontaktu a Fotek
 * (docs/53 kap. 4.1); `completionWithItemsHandler` se nepřepisuje.
 */
internal expect fun nastaveniSdileni(): FileKitShareSettings
