package cz.ok3nko.pokladna.export

import io.github.vinceglb.filekit.dialogs.FileKitShareSettings

internal actual fun nastaveniSdileni(): FileKitShareSettings = FileKitShareSettings.createDefault()
