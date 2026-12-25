package cz.ok3nko.pokladna.export

import io.github.vinceglb.filekit.dialogs.FileKitShareSettings
import platform.UIKit.UIActivityTypeAssignToContact
import platform.UIKit.UIActivityTypeCopyToPasteboard
import platform.UIKit.UIActivityTypeSaveToCameraRoll
import platform.UIKit.UIActivityViewController

/** Cíle sdílení, do kterých se export, záloha ani účtenka nemají posílat (docs/53 kap. 4.1, R7). */
internal fun vyloucenaSdileni() = listOf(
    UIActivityTypeCopyToPasteboard,
    UIActivityTypeAssignToContact,
    UIActivityTypeSaveToCameraRoll,
)

/**
 * iOS: bez Schránky, Kontaktu a Fotek; „Tisk“ zůstává (nahrazuje AirPrint). `completionWithItemsHandler` se nepřepisuje
 * (používá ho FileKit). Blok nesmí vyhodit výjimku (přes hranici Objective-C by shodila proces).
 */
internal actual fun nastaveniSdileni(): FileKitShareSettings = FileKitShareSettings(
    addOptionUIActivityViewController = { vc: UIActivityViewController ->
        @Suppress("TooGenericExceptionCaught", "SwallowedException")
        try {
            vc.excludedActivityTypes = vyloucenaSdileni()
        } catch (e: Throwable) {
            // nastavení je jen zpřísnění; bez něj se sdílí s výchozí nabídkou
        }
    },
)
