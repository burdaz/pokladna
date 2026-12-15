@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet.crypto

import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFDictionaryRemoveValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.Security.SecKeyCopyExternalRepresentation
import platform.Security.SecKeyRef
import platform.Security.kSecValueData

/** Export privátního klíče se nezdařil (vlastní kód, mimo rozsah OSStatus). */
internal const val ZAPIS_DATA_EXPORT_SELHAL = -1

/**
 * Náhradní zápis privátního klíče, když `kSecValueRef` selže (docs/31 kap. 4.3 bod 2, op D8, bz d6, C7 A).
 * **Jediná** exportní cesta privátního klíče v aplikaci (CI pravidlo 3): bajty klíče zůstanou jen jako `CFData`
 * (nikdy `ByteArray` v haldě Kotlinu), ze slovníku se hned odeberou a uvolní.
 *
 * @param atributy úplné atributy položky klíče (třída, tag, label, [zakladniAtributy]) bez hodnoty.
 * @return OSStatus `SecItemAdd`, nebo [ZAPIS_DATA_EXPORT_SELHAL].
 */
internal fun zapisKlicPresData(api: KeychainApi, atributy: CFMutableDictionaryRef, klic: SecKeyRef): Int {
    val data = SecKeyCopyExternalRepresentation(klic, null) ?: return ZAPIS_DATA_EXPORT_SELHAL
    return try {
        atributy.nastav(kSecValueData, data)
        api.pridej(atributy)
    } finally {
        CFDictionaryRemoveValue(atributy, kSecValueData)
        CFRelease(data)
    }
}
