@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet.crypto

import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRelease
import platform.Foundation.NSUUID
import platform.Security.kSecAttrAccessGroup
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
 * Stráž testů nad skutečným Keychainem (docs/54 kap. 0.3 Q3 A bod 2), obdoba `StrazKeychainu` v `core/iosTest`
 * (testovací kód modulů se nesdílí): pomocná položka bez skupiny musí skončit přesně v testovací skupině a žádná
 * viditelná položka (`kSecClassGenericPassword`, `kSecClassKey`, i synchronizovaná) nesmí mít jinou. Jinak [skupina]
 * hází při každém volání, takže se test ani úklid nespustí. Kontrola proběhne jednou za proces.
 */
internal object StrazKeychainu {
    private const val SLUZBA = "cz.ok3nko.pokladna.kontrakt"

    /** `eet/simulator-test.entitlements`; fiktivní tým, na iPhonu nevznikne. */
    private const val SKUPINA_SIMULATORU = "EETTEST000.cz.ok3nko.eet.test"
    private val SKUPINA_KONTRAKTU = Regex("[A-Z0-9]{10}\\.cz\\.ok3nko\\.pokladna\\.kontrakt")

    private val vysledek: Result<String> by lazy { runCatching { over() } }

    /** Ověřená skupina Keychainu testovací binárky; nesplněná stráž = výjimka. */
    fun skupina(): String = vysledek.getOrThrow()

    /** Přesná shoda celého názvu: simulátor, nebo `<TEAMID>.cz.ok3nko.pokladna.kontrakt`. */
    fun povolenaSkupina(skupina: String?): Boolean =
        skupina != null && (skupina == SKUPINA_SIMULATORU || SKUPINA_KONTRAKTU.matches(skupina))

    private fun over(): String {
        val ucet = "straz-" + NSUUID().UUIDString
        val pridani = CfObor().use { cf ->
            val d = cf.slovnik()
            d.nastav(kSecClass, kSecClassGenericPassword)
            d.nastav(kSecAttrService, cf.text(SLUZBA))
            d.nastav(kSecAttrAccount, cf.text(ucet))
            d.nastav(kSecValueData, cf.data(byteArrayOf(1)))
            zakladniAtributy(d)
            SystemovyKeychain.pridej(d)
        }
        check(pridani == OsStatus.USPECH) { "STRÁŽ: pomocnou položku nejde zapsat ($pridani)" }
        val skupina = skupiny(kSecClassGenericPassword, ucet).singleOrNull()
        // maže se jen právě vytvořená položka (náhodný účet) a jen s výslovnou skupinou
        if (skupina != null) {
            val s = CfObor().use { cf ->
                val d = cf.slovnik()
                d.nastav(kSecClass, kSecClassGenericPassword)
                d.nastav(kSecAttrAccessGroup, cf.text(skupina))
                d.nastav(kSecAttrService, cf.text(SLUZBA))
                d.nastav(kSecAttrAccount, cf.text(ucet))
                SystemovyKeychain.smaz(d)
            }
            check(s == OsStatus.USPECH) { "STRÁŽ: pomocnou položku nejde smazat ($s)" }
        }
        // název skupiny se nevypisuje (na iPhonu obsahuje Team ID)
        check(povolenaSkupina(skupina)) { "STRÁŽ: skupina Keychainu není testovací" }
        val videt = skupiny(kSecClassGenericPassword, null) + skupiny(kSecClassKey, null)
        val cizich = videt.count { it != skupina }
        check(cizich == 0) { "STRÁŽ: $cizich viditelných položek má cizí skupinu" }
        println("STRÁŽ: OK, jen vlastní testovací skupina, položek ${videt.size}")
        return checkNotNull(skupina)
    }

    /** Skupiny všech viditelných položek třídy [trida] (`null` = položka bez skupiny); s [ucet] jen pomocná položka. */
    private fun skupiny(trida: CFStringRef?, ucet: String?): List<String?> = CfObor().use { cf ->
        val d = cf.slovnik()
        d.nastav(kSecClass, trida)
        d.nastav(kSecAttrSynchronizable, kSecAttrSynchronizableAny)
        d.nastav(kSecReturnAttributes, kCFBooleanTrue)
        d.nastav(kSecMatchLimit, kSecMatchLimitAll)
        if (ucet != null) {
            d.nastav(kSecAttrService, cf.text(SLUZBA))
            d.nastav(kSecAttrAccount, cf.text(ucet))
        }
        val n = SystemovyKeychain.najdi(d)
        // +1 přechází na Kotlin; CFArray slovníků = List<Map>
        val pole = CFBridgingRelease(n.hodnota)
        if (n.status == OsStatus.NENALEZENO) return emptyList()
        check(n.status == OsStatus.USPECH) { "SecItemCopyMatching ${n.status}" }
        val klic = CFBridgingRelease(platform.CoreFoundation.CFRetain(kSecAttrAccessGroup))
        (pole as List<*>).map { (it as Map<*, *>)[klic] as? String }
    }
}
