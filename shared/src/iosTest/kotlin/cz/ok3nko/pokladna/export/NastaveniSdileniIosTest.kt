package cz.ok3nko.pokladna.export

import platform.UIKit.UIActivityTypeAssignToContact
import platform.UIKit.UIActivityTypeCopyToPasteboard
import platform.UIKit.UIActivityTypePrint
import platform.UIKit.UIActivityTypeSaveToCameraRoll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/**
 * Cíle sdílení na iOS (docs/53 kap. 4.1, R7). Jen v iosTest: Android `actual` načítá třídy FileKitu zkompilované pro
 * novější Javu, než má host test v CI (JDK 17); na zařízení (dex) to nevadí.
 */
class NastaveniSdileniIosTest {
    @Test
    fun vylouceneCileBezTisku() {
        val vyloucene = vyloucenaSdileni()
        assertEquals(
            setOf(UIActivityTypeCopyToPasteboard, UIActivityTypeAssignToContact, UIActivityTypeSaveToCameraRoll),
            vyloucene.toSet(),
        )
        assertFalse(UIActivityTypePrint in vyloucene, "Tisk zůstává (nahrazuje AirPrint)")
    }

    @Test
    fun nastaveniSeSestaviBezVyjimky() {
        assertNotNull(nastaveniSdileni())
    }
}
