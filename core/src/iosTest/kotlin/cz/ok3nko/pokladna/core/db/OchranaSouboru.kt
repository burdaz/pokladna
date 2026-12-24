package cz.ok3nko.pokladna.core.db

import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSProcessInfo
import kotlin.test.assertEquals

/** Test běží v simulátoru (ten ochranu dat nevede a atribut `NSFileProtectionKey` nevrací). */
internal val jeSimulator: Boolean get() = NSProcessInfo.processInfo.environment["SIMULATOR_UDID"] != null

/**
 * Soubor [cesta] má třídu ochrany `CompleteUntilFirstUserAuthentication`. V simulátoru atribut chybí (ochrana dat tam
 * není), proto se tam ověří jen, že není jiná třída; plné ověření je na zařízení.
 */
internal fun assertOchranaDb(cesta: String, popis: String = cesta.substringAfterLast('/')) {
    val trida = atributy(cesta)?.get(NSFileProtectionKey)
    if (trida == null && jeSimulator) return
    assertEquals(NSFileProtectionCompleteUntilFirstUserAuthentication, trida, popis)
}
