@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSNumber
import platform.Foundation.numberWithInt
import platform.Security.SecItemAdd
import platform.Security.SecItemDelete
import platform.Security.SecKeyCreateRandomKey
import platform.Security.kSecAttrAccessGroup
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrApplicationTag
import platform.Security.kSecAttrKeySizeInBits
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeECSECPrimeRandom
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassKey
import platform.Security.kSecValueData
import platform.Security.kSecValueRef
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stráž a úklid testů nad Keychainem (docs/54 Q3 A): přesná skupina, rozpoznání cizí položky, úplný úklid. */
internal class StrazKeychainuTest {
    @AfterTest
    fun uklid() = TrezorKeychainTestPomoc.uklidVse()

    @Test
    fun jenPresnaTestovaciSkupina() {
        assertTrue(StrazKeychainu.povolenaSkupina("ABCDE12345.cz.ok3nko.pokladna.kontrakt"))
        assertTrue(StrazKeychainu.povolenaSkupina("EETTEST000.cz.ok3nko.pokladna.core.test"))
        for (s in listOf(
            null,
            "",
            "cz.ok3nko.pokladna.kontrakt",
            "ABCDE12345.cz.ok3nko.pokladna",
            "ABCDE12345.cz.ok3nko.pokladna.debug",
            "ABCDE12345.cz.ok3nko.pokladna.kontrakt.x",
            "ABCDE12345.cz.ok3nko.pokladna.kontrakt\n",
            "XABCDE12345.cz.ok3nko.pokladna.kontrakt",
            "abcde12345.cz.ok3nko.pokladna.kontrakt",
            "ABCDE12345.czXok3nko.pokladna.kontrakt",
            "ABCDE12345.*",
            "group.cz.ok3nko.pokladna.kontrakt",
            "ABCDE12345.cz.ok3nko.pokladna.core.test",
        )) {
            assertFalse(StrazKeychainu.povolenaSkupina(s), "$s")
        }
    }

    @Test
    fun ciziNeboChybejiciSkupinaSePozna() {
        val k = StrazKeychainu.klic(kSecAttrAccessGroup)
        val vlastni = "ABCDE12345.cz.ok3nko.pokladna.kontrakt"
        assertEquals(0, StrazKeychainu.pocetCizich(listOf(mapOf(k to vlastni)), vlastni))
        assertEquals(
            3,
            StrazKeychainu.pocetCizich(
                listOf(
                    mapOf(k to vlastni),
                    mapOf(k to "ABCDE12345.cz.ok3nko.pokladna"),
                    mapOf(k to "$vlastni.x"),
                    emptyMap(),
                ),
                vlastni,
            ),
        )
    }

    /** Závěrečný úklid smaže trezor, metadata certifikátu, klíče i pomocné položky; cizí službu nechá. */
    @Test
    fun uklidVseSmazeJenZnameSluzby() {
        val skupina = StrazKeychainu.skupina()
        val cizi = "cz.ok3nko.jina-sluzba"
        smazSluzbu(skupina, cizi) // zbytek po předchozím ukončeném běhu
        TrezorKeychainTestPomoc.uklidVse()
        try {
            assertEquals(0, TrezorKeychainTestPomoc.pridej(EetEnvironment.PRODUKCE, "stav.vadny-1", byteArrayOf(1)))
            assertEquals(0, polozka(skupina, "cz.ok3nko.pokladna.eet.PLAYGROUND"))
            assertEquals(0, StrazKeychainu.pridejPomocnou("beh1", skupina, byteArrayOf(1)))
            assertEquals(0, polozka(skupina, cizi))
            assertEquals(0, klic(skupina, "cz.ok3nko.pokladna.eet.test-uklidu"))
            assertEquals(1, klicu(skupina), "klíč uložen")
            TrezorKeychainTestPomoc.uklidVse()
            assertNull(TrezorKeychainTestPomoc.data(EetEnvironment.PRODUKCE, "stav.vadny-1"))
            assertNull(TrezorKeychainTestPomoc.dataSluzby("cz.ok3nko.pokladna.eet.PLAYGROUND", "u"))
            assertNull(TrezorKeychainTestPomoc.dataSluzby(StrazKeychainu.SLUZBA_KONTRAKTU, "beh1"))
            assertEquals(0, klicu(skupina))
            assertEquals(1, StrazKeychainu.viditelne().size, "cizí služba zůstala")
        } finally {
            smazSluzbu(skupina, cizi)
        }
    }

    private fun smazSluzbu(skupina: String, sluzba: String) = dotazCf {
        nastav(kSecClass, kSecClassGenericPassword)
        text(kSecAttrAccessGroup, skupina)
        text(kSecAttrService, sluzba)
        SecItemDelete(slovnik)
    }

    private fun klicu(skupina: String) =
        StrazKeychainu.polozky(kSecClassKey) { text(kSecAttrAccessGroup, skupina) }.size

    private fun polozka(skupina: String, sluzba: String): Int = dotazCf {
        nastav(kSecClass, kSecClassGenericPassword)
        text(kSecAttrAccessGroup, skupina)
        text(kSecAttrService, sluzba)
        text(kSecAttrAccount, "u")
        data(kSecValueData, byteArrayOf(1))
        SecItemAdd(slovnik, null)
    }

    /** Uloží nový klíč EC (rychlý) s tagem [tag] do skupiny [skupina]; vrací OSStatus. */
    private fun klic(skupina: String, tag: String): Int {
        val klic = dotazCf {
            val bity = CFBridgingRetain(NSNumber.numberWithInt(256))
            nastav(kSecAttrKeyType, kSecAttrKeyTypeECSECPrimeRandom)
            nastav(kSecAttrKeySizeInBits, bity)
            CFRelease(checkNotNull(bity))
            checkNotNull(SecKeyCreateRandomKey(slovnik, null)) { "SecKeyCreateRandomKey" }
        }
        return dotazCf {
            nastav(kSecClass, kSecClassKey)
            text(kSecAttrAccessGroup, skupina)
            data(kSecAttrApplicationTag, tag.encodeToByteArray())
            nastav(kSecValueRef, klic)
            CFRelease(klic)
            SecItemAdd(slovnik, null)
        }
    }
}
