@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRelease
import platform.Security.SecItemAdd
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlock
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitAll
import platform.Security.kSecReturnAttributes
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Adaptér trezoru [PolozkyKeychainu] (docs/52 kap. 2.1, 2.6): nad skutečným Keychainem simulátoru (entitlements
 * testovací binárky) a s obaleným [KeychainApi] pro chybové kódy (−25308, −34018), částečný zápis, opravu
 * atributů, [zakladniAtributy] u každého zápisu i přejmenování a strop kolizí přípon.
 */
internal class PolozkyKeychainuIosTest {
    private val znacka = PolozkyKeychainu.Ucet.ZNACKA
    private val stav = PolozkyKeychainu.Ucet.STAV

    @BeforeTest
    @AfterTest
    fun uklid() {
        for (p in EetEnvironment.entries) {
            CfObor().use { cf ->
                val d = cf.slovnik()
                d.nastav(kSecClass, kSecClassGenericPassword)
                d.nastav(kSecAttrService, cf.text(PolozkyKeychainu.sluzbaTrezoru(p)))
                SystemovyKeychain.smaz(d)
            }
        }
    }

    @Test
    fun zapisACteniOddelenePodleProstrediAUctu() {
        val k = PolozkyKeychainu.systemove()
        for (p in EetEnvironment.entries) {
            for (u in PolozkyKeychainu.Ucet.entries) {
                assertEquals(PolozkyKeychainu.Cteni.Chybi, k.cti(p, u, 100), "$p $u")
            }
        }
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, znacka, "a".encodeToByteArray()))
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, znacka, "b".encodeToByteArray()), "přepis")
        assertEquals(OsStatus.USPECH, k.zapis(PLAYGROUND, stav, "c".encodeToByteArray()))
        assertContentEquals("b".encodeToByteArray(), data(k.cti(PRODUKCE, znacka, 100)))
        assertContentEquals("c".encodeToByteArray(), data(k.cti(PLAYGROUND, stav, 100)))
        assertEquals(PolozkyKeychainu.Cteni.Chybi, k.cti(PLAYGROUND, znacka, 100))
        assertEquals(PolozkyKeychainu.Cteni.Chybi, k.cti(PRODUKCE, stav, 100))
        assertEquals(1, atributy(PRODUKCE, "znacka").size, "přepis = jedna položka")
        for (a in atributy(PRODUKCE, "znacka") + atributy(PLAYGROUND, "stav")) assertTrue(spravneAtributy(a))
        println("OVĚŘENO: trezor v Keychainu simulátoru, GenericPassword, AfterFirstUnlockThisDeviceOnly")
    }

    @Test
    fun cteniOmezeneMaxBajtu() {
        val k = PolozkyKeychainu.systemove()
        assertEquals(OsStatus.USPECH, k.zapis(PLAYGROUND, stav, ByteArray(100) { 7 }))
        assertEquals(11, data(k.cti(PLAYGROUND, stav, 10)).size, "max + 1: volající pozná překročení")
        assertEquals(100, data(k.cti(PLAYGROUND, stav, 100)).size)
    }

    @Test
    fun opravaAtributuExistujiciPolozky() {
        // cizí položka se špatnou dostupností (AfterFirstUnlock bez ThisDeviceOnly) pod účtem stav
        val s = CfObor().use { cf ->
            val a = cf.slovnik()
            a.nastav(kSecClass, kSecClassGenericPassword)
            a.nastav(kSecAttrService, cf.text(PolozkyKeychainu.sluzbaTrezoru(PLAYGROUND)))
            a.nastav(kSecAttrAccount, cf.text("stav"))
            a.nastav(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlock)
            a.nastav(kSecValueData, cf.data(byteArrayOf(1)))
            SecItemAdd(a, null)
        }
        assertEquals(OsStatus.USPECH, s)
        assertTrue(atributy(PLAYGROUND, "stav").none { spravneAtributy(it) }, "výchozí stav testu")
        assertEquals(OsStatus.USPECH, PolozkyKeychainu.systemove().zapis(PLAYGROUND, stav, byteArrayOf(2)))
        assertTrue(atributy(PLAYGROUND, "stav").all { spravneAtributy(it) }, "atributy opravené")
    }

    @Test
    fun odlozStavPrejmenujeAZachovaData() {
        val zaznam = ZaznamKeychain()
        val k = PolozkyKeychainu(zaznam)
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, "vadny".encodeToByteArray()))
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PRODUKCE, 1_800_000_000))
        assertEquals(PolozkyKeychainu.Cteni.Chybi, k.cti(PRODUKCE, stav, 100))
        assertEquals(1, atributy(PRODUKCE, "stav.vadny-1800000000").size)
        assertTrue(atributy(PRODUKCE, "stav.vadny-1800000000").all { spravneAtributy(it) })
        assertContentEquals("vadny".encodeToByteArray(), dataUctu(PRODUKCE, "stav.vadny-1800000000"), "obsah zachován")
        // druhé odložení téže sekundy → přípona -1, první zůstává
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, "znovu".encodeToByteArray()))
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PRODUKCE, 1_800_000_000))
        assertEquals(1, atributy(PRODUKCE, "stav.vadny-1800000000-1").size)
        assertEquals(1, atributy(PRODUKCE, "stav.vadny-1800000000").size)
        assertTrue(zaznam.upravy.isNotEmpty() && zaznam.upravy.all { it }, "každé SecItemUpdate se zakladniAtributy")
        assertTrue(zaznam.pridani.all { it }, "každé SecItemAdd se zakladniAtributy")
        // bez stavu → chyba (−25300), nic se nevytvoří
        assertEquals(PolozkyKeychainu.Odlozeni.Chyba(OsStatus.NENALEZENO), k.odlozStav(PRODUKCE, 1_800_000_001))
    }

    @Test
    fun tisicKoliziVsechnaJmenaObsazena() {
        val z = ZaznamKeychain(podvrh = { op, _ -> if (op == ZaznamKeychain.Op.NAJDI) OsStatus.USPECH else null })
        val k = PolozkyKeychainu(z)
        assertEquals(PolozkyKeychainu.Odlozeni.VsechnaJmenaObsazena, k.odlozStav(PRODUKCE, 1_800_000_000))
        assertEquals(PolozkyKeychainu.MAX_KOLIZI + 1, z.ucty.size, "základ + -1 … -1000")
        assertEquals("stav.vadny-1800000000-1000", z.ucty.last())
        assertTrue(z.upravy.isEmpty(), "nic se nepřejmenovalo")
    }

    @Test
    fun posledniVolnePriponaTisic() {
        val obsazene = (listOf("stav.vadny-5") + (1..999).map { "stav.vadny-5-$it" }).toSet()
        val z = ZaznamKeychain(podvrh = { op, d ->
            if (op == ZaznamKeychain.Op.NAJDI && ucet(d) in obsazene) OsStatus.USPECH else null
        })
        val k = PolozkyKeychainu(z)
        assertEquals(OsStatus.USPECH, k.zapis(PLAYGROUND, stav, byteArrayOf(1)))
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PLAYGROUND, 5))
        assertEquals(1, atributy(PLAYGROUND, "stav.vadny-5-1000").size)
    }

    @Test
    fun chybyKeychainuSeVraceji() {
        for (kod in listOf(OsStatus.NEDOSTUPNE, OsStatus.CHYBI_ENTITLEMENT)) {
            val k = PolozkyKeychainu(ZaznamKeychain(podvrh = { _, _ -> kod }))
            assertEquals(PolozkyKeychainu.Cteni.Chyba(kod), k.cti(PRODUKCE, stav, 100), "$kod")
            assertEquals(kod, k.zapis(PRODUKCE, znacka, byteArrayOf(1)), "$kod")
            assertEquals(PolozkyKeychainu.Odlozeni.Chyba(kod), k.odlozStav(PRODUKCE, 1), "$kod")
        }
    }

    /** Částečné selhání zápisu: Update −25300 → Add; Add −25299 (souběh) → znovu Update; Add −34018 se vrátí. */
    @Test
    fun castecnyZapis() {
        var pridani = 0
        val soubeh = ZaznamKeychain(podvrh = { op, _ ->
            if (op == ZaznamKeychain.Op.PRIDEJ) OsStatus.DUPLICITA.also { pridani++ } else null
        })
        val k = PolozkyKeychainu(soubeh)
        // Update na neexistující → −25300 → Add (podvržené −25299) → Update znovu −25300 se vrátí
        assertEquals(OsStatus.NENALEZENO, k.zapis(PLAYGROUND, znacka, byteArrayOf(1)))
        assertEquals(1, pridani)
        assertEquals(
            listOf(ZaznamKeychain.Op.UPRAV, ZaznamKeychain.Op.PRIDEJ, ZaznamKeychain.Op.UPRAV),
            soubeh.operace,
        )
        val bezEntitlementu = ZaznamKeychain(podvrh = { op, _ ->
            if (op == ZaznamKeychain.Op.PRIDEJ) OsStatus.CHYBI_ENTITLEMENT else null
        })
        val vysledek = PolozkyKeychainu(bezEntitlementu).zapis(PLAYGROUND, stav, byteArrayOf(1))
        assertEquals(OsStatus.CHYBI_ENTITLEMENT, vysledek)
        assertEquals(PolozkyKeychainu.Cteni.Chybi, PolozkyKeychainu.systemove().cti(PLAYGROUND, stav, 10))
        // atributy nejdou opravit (Update opravy −25308) → kód opravy
        var uprav = 0
        val oprava = ZaznamKeychain(podvrh = { op, _ ->
            when (op) {
                ZaznamKeychain.Op.UPRAV -> if (uprav++ == 0) null else OsStatus.NEDOSTUPNE

                // bez položek → atributy „nesedí“
                ZaznamKeychain.Op.NAJDI -> OsStatus.USPECH

                else -> null
            }
        })
        assertEquals(OsStatus.NEDOSTUPNE, PolozkyKeychainu(oprava).zapis(PLAYGROUND, stav, byteArrayOf(1)))
        // atributy nesedí ani po úspěšné opravě → CHYBA_ATRIBUTU
        val nesedi = ZaznamKeychain(podvrh = { op, _ -> if (op == ZaznamKeychain.Op.NAJDI) OsStatus.USPECH else null })
        assertEquals(PolozkyKeychainu.CHYBA_ATRIBUTU, PolozkyKeychainu(nesedi).zapis(PLAYGROUND, stav, byteArrayOf(1)))
    }

    @Test
    fun zuzeniSluzbyUctuATridy() {
        val k = PolozkyKeychainu.systemove()
        for (u in listOf("", "jiny", "znacka2", "stav.vadny-", "stav.vadny-x", "../stav", "stav.vadny-1-12345")) {
            assertFailsWith<IllegalArgumentException>(u) { CfObor().use { cf -> k.dotaz(cf, PRODUKCE, u) } }
        }
        CfObor().use { cf ->
            val d = k.dotaz(cf, PLAYGROUND, "stav.vadny-1800000000-7")
            assertTrue(cfRovno(CFDictionaryGetValue(d, kSecClass), kSecClassGenericPassword))
            assertEquals("cz.ok3nko.pokladna.trezor.PLAYGROUND", text(CFDictionaryGetValue(d, kSecAttrService)))
        }
        assertEquals("cz.ok3nko.pokladna.trezor.PRODUKCE", PolozkyKeychainu.sluzbaTrezoru(PRODUKCE))
    }

    // --- pomocné ---

    private fun data(c: PolozkyKeychainu.Cteni): ByteArray = assertIs<PolozkyKeychainu.Cteni.Data>(c).bajty

    private fun dataUctu(p: EetEnvironment, ucet: String): ByteArray? = CfObor().use { cf ->
        val d = cf.slovnik()
        d.nastav(kSecClass, kSecClassGenericPassword)
        d.nastav(kSecAttrService, cf.text(PolozkyKeychainu.sluzbaTrezoru(p)))
        d.nastav(kSecAttrAccount, cf.text(ucet))
        d.nastav(kSecReturnData, kCFBooleanTrue)
        val n = SystemovyKeychain.najdi(d)
        cf.drz(n.hodnota)
        jakoData(n.hodnota)?.let { bajty(it) }
    }

    private fun atributy(p: EetEnvironment, ucet: String): List<CFDictionaryRef> {
        val cf = CfObor() // záměrně neuzavřený: slovníky se čtou po návratu (únik v testu přijat)
        val d = cf.slovnik()
        d.nastav(kSecClass, kSecClassGenericPassword)
        d.nastav(kSecAttrService, cf.text(PolozkyKeychainu.sluzbaTrezoru(p)))
        d.nastav(kSecAttrAccount, cf.text(ucet))
        d.nastav(kSecReturnAttributes, kCFBooleanTrue)
        d.nastav(kSecMatchLimit, kSecMatchLimitAll)
        val n = SystemovyKeychain.najdi(d)
        cf.drz(n.hodnota)
        return when (n.status) {
            OsStatus.USPECH -> polozkyPole(n.hodnota).mapNotNull { slovnikZ(it) }
            OsStatus.NENALEZENO -> emptyList()
            else -> fail("SecItemCopyMatching ${n.status}")
        }
    }

    /** Skutečný Keychain se záznamem volání; [podvrh] vrátí vlastní stav místo volání (`null` = skutečné volání). */
    private class ZaznamKeychain(private val podvrh: (Op, CFDictionaryRef) -> Int? = { _, _ -> null }) : KeychainApi {
        enum class Op { PRIDEJ, NAJDI, UPRAV }

        val operace = mutableListOf<Op>()
        val ucty = mutableListOf<String?>()

        /** Pro každé SecItemAdd / SecItemUpdate: obsahují atributy [zakladniAtributy]? */
        val pridani = mutableListOf<Boolean>()
        val upravy = mutableListOf<Boolean>()

        override fun pridej(atributy: CFDictionaryRef): Int {
            operace += Op.PRIDEJ
            pridani += spravneAtributy(atributy)
            return podvrh(Op.PRIDEJ, atributy) ?: SystemovyKeychain.pridej(atributy)
        }

        override fun najdi(dotaz: CFDictionaryRef): Nalez {
            operace += Op.NAJDI
            ucty += ucet(dotaz)
            return podvrh(Op.NAJDI, dotaz)?.let { Nalez(it, null) } ?: SystemovyKeychain.najdi(dotaz)
        }

        override fun uprav(dotaz: CFDictionaryRef, zmeny: CFDictionaryRef): Int {
            operace += Op.UPRAV
            upravy += spravneAtributy(zmeny)
            return podvrh(Op.UPRAV, dotaz) ?: SystemovyKeychain.uprav(dotaz, zmeny)
        }

        override fun smaz(dotaz: CFDictionaryRef): Int = fail("adaptér trezoru nesmí mazat")
    }

    private companion object {
        fun text(v: platform.CoreFoundation.CFTypeRef?): String? = v?.let { CFBridgingRelease(CFRetain(it)) as? String }

        fun ucet(d: CFDictionaryRef): String? = text(CFDictionaryGetValue(d, kSecAttrAccount))
    }
}
