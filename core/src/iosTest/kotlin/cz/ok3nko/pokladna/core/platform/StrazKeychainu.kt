@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSUUID
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.kSecAttrAccessGroup
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecAttrSynchronizable
import platform.Security.kSecAttrSynchronizableAny
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassKey
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitAll
import platform.Security.kSecReturnAttributes
import platform.Security.kSecValueData

/**
 * Stráž testů nad skutečným Keychainem (docs/54 kap. 0.3 Q3 A bod 2): než test na Keychain sáhne, ověří, že proces
 * vidí **jen vlastní testovací skupinu**. Zapíše pomocnou položku bez skupiny, přečte její `kSecAttrAccessGroup`
 * (musí být přesně testovací, [povolenaSkupina]) a výčtem jen atributů (`kSecClassGenericPassword` i `kSecClassKey`,
 * i synchronizované) ověří, že žádná viditelná položka nemá jinou skupinu. Jinak chyba a nic dalšího se neprovede:
 * [skupina] hází při každém volání znovu, takže se nespustí ani úklid.
 *
 * Další skupinu, ve které zatím nic není, výčet nepozná; tu vylučuje přesná kontrola entitlements před instalací
 * (`tools/ios/kontrakt-zarizeni.sh`). Kontrola proběhne jednou za proces. `eet/iosTest` má vlastní obdobu
 * (testovací kód modulů se nesdílí).
 */
internal object StrazKeychainu {
    /** ID testovací aplikace na iPhonu (`tools/ios/kontrakt-zarizeni.sh`). */
    const val ID_KONTRAKTU = "cz.ok3nko.pokladna.kontrakt"

    /** `kSecAttrService` pomocných položek kontraktu (stráž, záznam běhu 1); produkce ji nepoužívá. */
    const val SLUZBA_KONTRAKTU = "cz.ok3nko.pokladna.kontrakt"

    /** Skupina testovací binárky simulátoru (`core/simulator-test.entitlements`); fiktivní tým, na iPhonu nevznikne. */
    private const val SKUPINA_SIMULATORU = "EETTEST000.cz.ok3nko.pokladna.core.test"
    private val SKUPINA_KONTRAKTU = Regex("[A-Z0-9]{10}\\.cz\\.ok3nko\\.pokladna\\.kontrakt")

    private val vysledek: Result<String> by lazy { runCatching { over() } }

    /** Ověřená skupina Keychainu testovací binárky; nesplněná stráž = výjimka. */
    fun skupina(): String = vysledek.getOrThrow()

    /** Přesná shoda celého názvu (žádné podřetězce): simulátor, nebo `<TEAMID>.cz.ok3nko.pokladna.kontrakt`. */
    fun povolenaSkupina(skupina: String?): Boolean =
        skupina != null && (skupina == SKUPINA_SIMULATORU || SKUPINA_KONTRAKTU.matches(skupina))

    /** Počet položek, které nemají přesně skupinu [vlastni] (chybějící skupina = cizí). */
    fun pocetCizich(polozky: List<Map<Any?, Any?>>, vlastni: String): Int =
        polozky.count { it[klic(kSecAttrAccessGroup)] != vlastni }

    private fun over(): String {
        val ucet = "straz-" + NSUUID().UUIDString
        val pridani = pridejPomocnou(ucet, null, byteArrayOf(1))
        check(pridani == 0) { "STRÁŽ: pomocnou položku nejde zapsat ($pridani)" }
        val pomocna = polozky(kSecClassGenericPassword) {
            text(kSecAttrService, SLUZBA_KONTRAKTU)
            text(kSecAttrAccount, ucet)
        }
        val skupina = pomocna.singleOrNull()?.get(klic(kSecAttrAccessGroup)) as? String
        // maže se jen právě vytvořená položka (náhodný účet) a jen s výslovnou skupinou
        if (skupina != null) {
            val s = dotazCf {
                nastav(kSecClass, kSecClassGenericPassword)
                text(kSecAttrAccessGroup, skupina)
                text(kSecAttrService, SLUZBA_KONTRAKTU)
                text(kSecAttrAccount, ucet)
                SecItemDelete(slovnik)
            }
            check(s == 0) { "STRÁŽ: pomocnou položku nejde smazat ($s)" }
        }
        // název skupiny se nevypisuje (na iPhonu obsahuje Team ID)
        check(povolenaSkupina(skupina)) { "STRÁŽ: skupina Keychainu není testovací" }
        val videt = viditelne()
        val cizich = pocetCizich(videt, checkNotNull(skupina))
        check(cizich == 0) { "STRÁŽ: $cizich viditelných položek má cizí skupinu" }
        println("STRÁŽ: OK, jen vlastní testovací skupina, položek ${videt.size}")
        return skupina
    }

    /** Atributy všech položek obou tříd, které proces vidí (bez dat a bez omezení na skupinu). */
    fun viditelne(): List<Map<Any?, Any?>> = polozky(kSecClassGenericPassword) {} + polozky(kSecClassKey) {}

    /** Zápis pomocné položky služby [SLUZBA_KONTRAKTU]; vrací OSStatus. */
    fun pridejPomocnou(ucet: String, skupina: String?, data: ByteArray): Int = dotazCf {
        nastav(kSecClass, kSecClassGenericPassword)
        nastav(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
        if (skupina != null) text(kSecAttrAccessGroup, skupina)
        text(kSecAttrService, SLUZBA_KONTRAKTU)
        text(kSecAttrAccount, ucet)
        data(kSecValueData, data)
        SecItemAdd(slovnik, null)
    }

    /** Atributy položek třídy [trida] podle dotazu [dalsi]; nenalezeno = prázdný seznam, jiná chyba = výjimka. */
    fun polozky(trida: CFStringRef?, dalsi: DotazCf.() -> Unit): List<Map<Any?, Any?>> = dotazCf {
        nastav(kSecClass, trida)
        nastav(kSecAttrSynchronizable, kSecAttrSynchronizableAny)
        nastav(kSecReturnAttributes, kCFBooleanTrue)
        nastav(kSecMatchLimit, kSecMatchLimitAll)
        dalsi()
        memScoped {
            val v = alloc<CFTypeRefVar>()
            val s = SecItemCopyMatching(slovnik, v.ptr)
            // +1 přechází na Kotlin; CFArray slovníků = List<Map>
            val pole = CFBridgingRelease(v.value)
            if (s == NENALEZENO) return@memScoped emptyList()
            check(s == 0) { "SecItemCopyMatching $s" }
            (pole as List<*>).map {
                @Suppress("UNCHECKED_CAST")
                it as Map<Any?, Any?>
            }
        }
    }

    /** Hodnota konstanty Security jako klíč nebo hodnota ve slovníku z [polozky]. */
    fun klic(k: CFStringRef?): String = CFBridgingRelease(platform.CoreFoundation.CFRetain(k)) as String

    const val NENALEZENO = -25300
}

/** Rozpracovaný dotaz `SecItem*`: slovník přes CF API (most Kotlin `Map` → `NSDictionary` Security odmítá s −50). */
internal class DotazCf(val slovnik: CFMutableDictionaryRef) {
    private val zdroje = mutableListOf<CFTypeRef>()

    fun nastav(klic: CFStringRef?, hodnota: CFTypeRef?) = CFDictionarySetValue(slovnik, klic, hodnota)

    fun text(klic: CFStringRef?, hodnota: String) = nastav(klic, drz(CFBridgingRetain(hodnota)))

    fun data(klic: CFStringRef?, hodnota: ByteArray) = nastav(
        klic,
        drz(hodnota.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret<UByteVar>(), hodnota.size.toLong()) }),
    )

    private fun drz(v: CFTypeRef?): CFTypeRef = checkNotNull(v).also { zdroje += it }

    fun uvolni() {
        zdroje.forEach { CFRelease(it) }
        zdroje.clear()
    }
}

internal fun <T> dotazCf(blok: DotazCf.() -> T): T {
    val d = checkNotNull(
        CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr),
    )
    val dotaz = DotazCf(d)
    try {
        return dotaz.blok()
    } finally {
        dotaz.uvolni()
        val slovnik: CFDictionaryRef = d
        CFRelease(slovnik)
    }
}
