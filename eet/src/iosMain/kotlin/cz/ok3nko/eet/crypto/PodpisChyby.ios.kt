package cz.ok3nko.eet.crypto

import platform.Foundation.NSError
import platform.Foundation.NSOSStatusErrorDomain

/**
 * Převod `CFError` z `SecKeyCreateSignature` na [EetPodpisException] (docs/20 kap. 3.3).
 * OSStatus jen z domény `NSOSStatusErrorDomain` (= `kCFErrorDomainOSStatus`); popis `CFError` se nepřebírá.
 * „Chráněná data nedostupná“ je v 3b neznámo (null), sondu dodá PR 4/7 (N-1).
 */
internal fun chybaPodpisuIos(chyba: NSError?, puvod: String): EetPodpisException {
    val osStatus = chyba?.takeIf { it.domain == NSOSStatusErrorDomain }?.code
    return EetPodpisException(KlasifikacePodpisu.ios(osStatus, chranenaDataNedostupna = null), osStatus, puvod)
}
