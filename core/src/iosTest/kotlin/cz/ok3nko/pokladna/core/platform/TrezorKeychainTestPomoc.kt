@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.NSData
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.kSecAttrAccessGroup
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrApplicationTag
import platform.Security.kSecAttrService
import platform.Security.kSecAttrSynchronizable
import platform.Security.kSecAttrSynchronizableAny
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassKey
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * Úklid a přímé čtení testovacích položek v Keychainu (docs/52 kap. 2.6, docs/54 Q3 A): `SecItemDelete` přímo
 * z `platform.Security` – produkční API mazání nemá. **Každá operace má výslovnou skupinu** ověřenou [StrazKeychainu];
 * bez splněné stráže nic nesmaže ani nezapíše (výjimka).
 */
internal object TrezorKeychainTestPomoc {
    private const val NENALEZENO = StrazKeychainu.NENALEZENO

    /** Prefix služby metadat a tagu klíčů certifikátu (`eet`, `KlicoveUloziste.ios.kt`). */
    private const val PREFIX_EET = "cz.ok3nko.pokladna.eet."

    fun sluzba(p: EetEnvironment) = "cz.ok3nko.pokladna.trezor.${p.name}"

    /** Dotaz class + skupina + service (+ account). */
    private fun <T> dotaz(sluzba: String, ucet: String?, blok: DotazCf.() -> T): T {
        val skupina = StrazKeychainu.skupina()
        return dotazCf {
            nastav(kSecClass, kSecClassGenericPassword)
            text(kSecAttrAccessGroup, skupina)
            text(kSecAttrService, sluzba)
            if (ucet != null) text(kSecAttrAccount, ucet)
            blok()
        }
    }

    private fun smazSluzbu(sluzba: String) {
        val s = dotaz(sluzba, null) {
            nastav(kSecAttrSynchronizable, kSecAttrSynchronizableAny)
            SecItemDelete(slovnik)
        }
        check(s == 0 || s == NENALEZENO) { "SecItemDelete $s" }
    }

    /** Smaže všechny položky trezoru obou prostředí (i odložené `stav.vadny-*`). */
    fun uklid() = EetEnvironment.entries.forEach { smazSluzbu(sluzba(it)) }

    /**
     * Závěrečný úklid kontraktu na iPhonu: trezor, metadata a klíče certifikátů (`eet`) a pomocné položky, vše jen ve
     * vlastní skupině. Klíče se vyberou výčtem atributů podle prefixu tagu.
     */
    fun uklidVse() {
        uklid()
        EetEnvironment.entries.forEach { smazSluzbu(PREFIX_EET + it.name) }
        smazSluzbu(StrazKeychainu.SLUZBA_KONTRAKTU)
        val skupina = StrazKeychainu.skupina()
        val tag = StrazKeychainu.klic(kSecAttrApplicationTag)
        StrazKeychainu.polozky(kSecClassKey) { text(kSecAttrAccessGroup, skupina) }
            .mapNotNull { textTagu(it[tag]) }
            .filter { it.startsWith(PREFIX_EET) }
            .distinct()
            .forEach { t ->
                val s = dotazCf {
                    nastav(kSecClass, kSecClassKey)
                    text(kSecAttrAccessGroup, skupina)
                    nastav(kSecAttrSynchronizable, kSecAttrSynchronizableAny)
                    data(kSecAttrApplicationTag, t.encodeToByteArray())
                    SecItemDelete(slovnik)
                }
                check(s == 0) { "SecItemDelete klíče $s" }
            }
    }

    private fun textTagu(v: Any?): String? = when (v) {
        is String -> v
        is NSData -> v.bytes?.reinterpret<ByteVar>()?.readBytes(v.length.toInt())?.decodeToString()
        else -> null
    }

    /** Atributy (bez dat) položek účtu [ucet]. */
    fun atributy(p: EetEnvironment, ucet: String): List<Map<Any?, Any?>> {
        val skupina = StrazKeychainu.skupina()
        return StrazKeychainu.polozky(kSecClassGenericPassword) {
            text(kSecAttrAccessGroup, skupina)
            text(kSecAttrService, sluzba(p))
            text(kSecAttrAccount, ucet)
        }
    }

    /**
     * Přímé `SecItemAdd` libovolného účtu služby trezoru (příprava kolizí `stav.vadny-*`); vrací OSStatus. Atributy
     * dostupnosti se nenastavují – jen testovací příprava, produkční zápis jde přes adaptér.
     */
    fun pridej(p: EetEnvironment, ucet: String, data: ByteArray): Int = dotaz(sluzba(p), ucet) {
        data(kSecValueData, data)
        SecItemAdd(slovnik, null)
    }

    /** Data položky účtu [ucet] (test smí `kSecReturnData`); `null` = nenalezeno. */
    fun data(p: EetEnvironment, ucet: String): ByteArray? = dataSluzby(sluzba(p), ucet)

    fun dataSluzby(sluzba: String, ucet: String): ByteArray? = dotaz(sluzba, ucet) {
        nastav(kSecReturnData, kCFBooleanTrue)
        memScoped {
            val v = alloc<CFTypeRefVar>()
            val s = SecItemCopyMatching(slovnik, v.ptr)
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
