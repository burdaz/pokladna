@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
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
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRetain
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * Úklid a přímé čtení položek trezoru v Keychainu simulátoru (docs/52 kap. 2.6): `SecItemDelete` přímo
 * z `platform.Security` – produkční API mazání nemá. Jen služby `cz.ok3nko.pokladna.trezor.*` testovací binárky
 * (vlastní access group z `core/simulator-test.entitlements`). Slovníky přes CF API (most Kotlin `Map` →
 * `NSDictionary` Security odmítá s −50).
 */
internal object TrezorKeychainTestPomoc {
    private const val NENALEZENO = -25300

    fun sluzba(p: EetEnvironment) = "cz.ok3nko.pokladna.trezor.${p.name}"

    /** Dotaz class + service (+ account); řetězce jsou +1 a uvolní je [blok] přes `uvolnit`. */
    private fun <T> dotaz(p: EetEnvironment, ucet: String?, blok: (CFMutableDictionaryRef) -> T): T {
        val d = checkNotNull(
            CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr),
        )
        val retezce = mutableListOf<CFTypeRef>()
        fun text(s: String): CFTypeRef = checkNotNull(CFBridgingRetain(s)).also { retezce += it }
        try {
            CFDictionarySetValue(d, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(d, kSecAttrService, text(sluzba(p)))
            if (ucet != null) CFDictionarySetValue(d, kSecAttrAccount, text(ucet))
            return blok(d)
        } finally {
            retezce.forEach { CFRelease(it) }
            CFRelease(d)
        }
    }

    /** Smaže všechny položky trezoru obou prostředí (i odložené `stav.vadny-*`). */
    fun uklid() {
        for (p in EetEnvironment.entries) {
            val s = dotaz(p, null) { SecItemDelete(it) }
            check(s == 0 || s == NENALEZENO) { "SecItemDelete $s" }
        }
    }

    /**
     * Přímé `SecItemAdd` libovolného účtu služby trezoru (příprava kolizí `stav.vadny-*`); vrací OSStatus. Atributy
     * dostupnosti se nenastavují – jen testovací příprava, produkční zápis jde přes adaptér.
     */
    fun pridej(p: EetEnvironment, ucet: String, data: ByteArray): Int = dotaz(p, ucet) { q ->
        val d = data.usePinned {
            checkNotNull(CFDataCreate(null, it.addressOf(0).reinterpret<UByteVar>(), data.size.toLong()))
        }
        try {
            CFDictionarySetValue(q, kSecValueData, d)
            SecItemAdd(q, null)
        } finally {
            CFRelease(d)
        }
    }

    /** Data položky účtu [ucet] (test smí `kSecReturnData`); `null` = nenalezeno. */
    fun data(p: EetEnvironment, ucet: String): ByteArray? = dotaz(p, ucet) { q ->
        CFDictionarySetValue(q, kSecReturnData, kCFBooleanTrue)
        memScoped {
            val v = alloc<CFTypeRefVar>()
            val s = SecItemCopyMatching(q, v.ptr)
            val h = v.value
            try {
                if (s != 0 || h == null) {
                    check(s == NENALEZENO) { "SecItemCopyMatching $s" }
                    null
                } else {
                    val d: CFDataRef = h.reinterpret()
                    val n = CFDataGetLength(d).toInt()
                    val b: CPointer<ByteVar>? = CFDataGetBytePtr(d)?.reinterpret()
                    if (n == 0 || b == null) ByteArray(0) else b.readBytes(n)
                }
            } finally {
                if (h != null) CFRelease(h)
            }
        }
    }
}
