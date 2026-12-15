@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet.crypto

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataGetTypeID
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFGetTypeID
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringCreateWithCharacters
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanFalse
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.SecKeyCopyExternalRepresentation
import platform.Security.SecKeyRef
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrSynchronizable

/** OSStatus Security.framework (docs/31 kap. 4.3). */
internal object OsStatus {
    const val USPECH = 0
    const val NENALEZENO = -25300
    const val DUPLICITA = -25299
    const val NEDOSTUPNE = -25308
    const val CHYBI_ENTITLEMENT = -34018
    const val AUTENTIZACE = -25293
    const val PKCS12_OVERENI = -25264
    const val DEKODOVANI = -26275
}

/** Výsledek `SecItemCopyMatching`: stav a hodnota (+1, uvolní volající – typicky přes [CfObor]). */
internal class Nalez(val status: Int, val hodnota: CFTypeRef?)

/**
 * Tenké rozhraní nad `SecItem*` (docs/31 kap. 8.2: fake pro chybové případy a riziko −34018 v `.kexe`).
 * Výchozí [SystemovyKeychain]; testy ho obalí a vnutí chybu.
 */
internal interface KeychainApi {
    fun pridej(atributy: CFDictionaryRef): Int
    fun najdi(dotaz: CFDictionaryRef): Nalez
    fun uprav(dotaz: CFDictionaryRef, zmeny: CFDictionaryRef): Int
    fun smaz(dotaz: CFDictionaryRef): Int
}

internal object SystemovyKeychain : KeychainApi {
    override fun pridej(atributy: CFDictionaryRef): Int = SecItemAdd(atributy, null)

    override fun najdi(dotaz: CFDictionaryRef): Nalez = memScoped {
        val vysledek = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(dotaz, vysledek.ptr)
        Nalez(status, vysledek.value)
    }

    override fun uprav(dotaz: CFDictionaryRef, zmeny: CFDictionaryRef): Int = SecItemUpdate(dotaz, zmeny)

    override fun smaz(dotaz: CFDictionaryRef): Int = SecItemDelete(dotaz)
}

/**
 * Jediné místo, kde se nastavuje dostupnost a synchronizace položek Keychainu (docs/31 kap. 4.3, bz d5,
 * CI pravidlo 2): `AfterFirstUnlockThisDeviceOnly` (bez zálohy na jiné zařízení), bez iCloud synchronizace,
 * bez access group. Volá ho každý zápis i oprava atributů.
 */
internal fun zakladniAtributy(d: CFMutableDictionaryRef) {
    d.nastav(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
    d.nastav(kSecAttrSynchronizable, kCFBooleanFalse)
}

/**
 * Veřejný klíč jako `RSAPublicKey` (PKCS#1) – **jen veřejný** [klic] (`SecKeyCopyPublicKey`); CI pravidlo 3
 * povoluje `SecKeyCopyExternalRepresentation` jen tady a v [zapisKlicPresData].
 */
internal fun verejnyKlic(klic: SecKeyRef): ByteArray? {
    val data = SecKeyCopyExternalRepresentation(klic, null) ?: return null
    return try {
        bajty(data)
    } finally {
        CFRelease(data)
    }
}

/** Obsah `CFData` jako kopie (jen veřejná data: DER, štítky, veřejný klíč – nikdy privátní klíč). */
internal fun bajty(d: CFDataRef): ByteArray {
    val n = CFDataGetLength(d).toInt()
    val p: CPointer<ByteVar>? = CFDataGetBytePtr(d)?.reinterpret()
    return if (n == 0 || p == null) ByteArray(0) else p.readBytes(n)
}

/** `CFData` z hodnoty typu CFTypeRef, když to `CFData` je; jinak null. */
internal fun jakoData(v: CFTypeRef?): CFDataRef? = v?.takeIf { CFGetTypeID(it) == CFDataGetTypeID() }?.reinterpret()

/** Rovnost CF hodnot přes most do Objective-C (`isEqual`); `CFEqual` K/N neimportuje. null → false. */
internal fun cfRovno(a: CFTypeRef?, b: CFTypeRef?): Boolean {
    if (a == null || b == null) return false
    return CFBridgingRelease(CFRetain(a)) == CFBridgingRelease(CFRetain(b))
}

internal fun CFMutableDictionaryRef.nastav(klic: CFStringRef?, hodnota: CFTypeRef?) =
    CFDictionarySetValue(this, klic, hodnota)

/**
 * Vlastník CF objektů (+1) v jednom bloku: [close] je uvolní v obráceném pořadí. Slovníky drží své hodnoty
 * samy (retain), takže hodnoty vložené do slovníku lze uvolnit hned po vložení.
 */
internal class CfObor : AutoCloseable {
    private val zdroje = ArrayList<CFTypeRef>()

    fun <T : CPointer<*>> drz(p: T?): T? {
        if (p != null) zdroje += p
        return p
    }

    fun slovnik(): CFMutableDictionaryRef = drz(
        CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr),
    ) ?: error("CFDictionaryCreateMutable")

    fun data(b: ByteArray): CFDataRef = drz(
        if (b.isEmpty()) {
            CFDataCreate(null, null, 0)
        } else {
            b.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret(), b.size.toLong()) }
        },
    ) ?: error("CFDataCreate")

    fun text(s: String): CFTypeRef = drz(CFBridgingRetain(s)) ?: error("CFBridgingRetain")

    /**
     * `CFString` přímo ze znaků [z] (review 4b bz d8): heslo nevznikne jako neměnný `String` v haldě Kotlinu (pole
     * volající vynuluje). Kopie znaků uvnitř `CFString` zanikne s [close] (`CFRelease`), vynulovat ji nejde.
     */
    fun textZeZnaku(z: CharArray): CFTypeRef = drz(
        if (z.isEmpty()) {
            CFStringCreateWithCharacters(null, null, 0)
        } else {
            z.usePinned { CFStringCreateWithCharacters(null, it.addressOf(0).reinterpret(), z.size.toLong()) }
        },
    ) ?: error("CFStringCreateWithCharacters")

    override fun close() {
        for (i in zdroje.indices.reversed()) CFRelease(zdroje[i])
        zdroje.clear()
    }
}
