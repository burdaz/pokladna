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
import platform.Foundation.NSNumber
import platform.Security.SecItemAdd
import platform.Security.kSecAttrAccessGroup
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlock
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecAttrSynchronizable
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
import kotlin.test.assertFalse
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
        val skupina = StrazKeychainu.skupina() // bez splněné stráže se nic nesmaže (docs/54 Q3 A)
        for (p in EetEnvironment.entries) {
            CfObor().use { cf ->
                val d = cf.slovnik()
                d.nastav(kSecClass, kSecClassGenericPassword)
                d.nastav(kSecAttrAccessGroup, cf.text(skupina))
                d.nastav(kSecAttrService, cf.text(PolozkyKeychainu.sluzbaTrezoru(p)))
                SystemovyKeychain.smaz(d)
            }
        }
    }

    /** Přesné hodnoty atributů po zápisu i odložení (docs/54 kap. 3.1), ne jen [spravneAtributy]. */
    @Test
    fun presneHodnotyAtributu() {
        val k = PolozkyKeychainu.systemove()
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, znacka, byteArrayOf(1)))
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, byteArrayOf(2)))
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PRODUKCE, 1_800_000_000))
        for (u in listOf("znacka", "stav.vadny-1800000000")) {
            val a = atributy(PRODUKCE, u).single()
            val dostupnost = text(CFDictionaryGetValue(a, kSecAttrAccessible))
            assertEquals(text(kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly), dostupnost, u)
            assertTrue(StrazKeychainu.skupina() == text(CFDictionaryGetValue(a, kSecAttrAccessGroup)), "$u: skupina")
            // Keychain vrací číslo 0, ne CFBoolean
            val sync = CFDictionaryGetValue(a, kSecAttrSynchronizable)?.let { CFBridgingRelease(CFRetain(it)) }
            assertTrue(sync == null || (sync as? NSNumber)?.intValue == 0, "$u: synchronizace")
        }
    }

    @Test
    fun strazJenPresnaTestovaciSkupina() {
        assertTrue(StrazKeychainu.povolenaSkupina("ABCDE12345.cz.ok3nko.pokladna.kontrakt"))
        assertTrue(StrazKeychainu.povolenaSkupina("EETTEST000.cz.ok3nko.eet.test"))
        for (s in listOf(
            null,
            "ABCDE12345.cz.ok3nko.pokladna",
            "ABCDE12345.cz.ok3nko.pokladna.debug",
            "ABCDE12345.cz.ok3nko.pokladna.kontrakt.x",
            "XABCDE12345.cz.ok3nko.pokladna.kontrakt",
            "ABCDE12345.cz.ok3nko.eet.test",
            "ABCDE12345.*",
        )) {
            assertFalse(StrazKeychainu.povolenaSkupina(s), "$s")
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
        // vlastní kód mimo −1 (log chyb souborů) a mimo kódy trezoru core (−1001 … −1005)
        assertEquals(-1101, PolozkyKeychainu.CHYBA_ATRIBUTU)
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

    /**
     * Zúžení na skutečných voláních (docs/52 kap. 2.1, B6/N3): každý dotaz všech operací (čtení, zápis, oprava
     * atributů, hledání jména, přejmenování) má třídu GenericPassword, přesnou službu prostředí volání a účet jen
     * `znacka`/`stav`/`stav.vadny-*`; přejmenování mění jen `stav` → `stav.vadny-*`; mazání se nevolá (fake hází).
     */
    @Test
    fun kazdyDotazJenGenericPasswordSluzbaProstrediAPovolenyUcet() {
        for (p in EetEnvironment.entries) {
            val z = ZaznamKeychain()
            val k = PolozkyKeychainu(z)
            assertEquals(PolozkyKeychainu.Cteni.Chybi, k.cti(p, znacka, 64))
            assertEquals(OsStatus.USPECH, k.zapis(p, znacka, "u".encodeToByteArray()))
            assertEquals(OsStatus.USPECH, k.zapis(p, stav, "s".encodeToByteArray()))
            assertEquals(OsStatus.USPECH, k.zapis(p, stav, "t".encodeToByteArray()))
            assertIs<PolozkyKeychainu.Cteni.Data>(k.cti(p, stav, 64))
            assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(p, 1_800_000_000))
            assertEquals(OsStatus.USPECH, k.zapis(p, stav, "u".encodeToByteArray()))
            assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(p, 1_800_000_000))
            assertTrue(z.dotazy.size >= 10, "${z.dotazy.size}")
            val sluzba = PolozkyKeychainu.sluzbaTrezoru(p)
            for ((genericka, s, u) in z.dotazy) {
                assertTrue(genericka, "$p: třída")
                assertEquals(sluzba, s, "$p: služba")
                assertTrue(u == "znacka" || u == "stav" || u?.startsWith("stav.vadny-1800000000") == true, "$p: $u")
            }
            val prejmenovani = z.noveUcty.filterNotNull()
            assertEquals(listOf("stav.vadny-1800000000", "stav.vadny-1800000000-1"), prejmenovani)
            val jine = EetEnvironment.entries.single { it != p }
            assertTrue(atributy(jine, "stav").isEmpty() && atributy(jine, "znacka").isEmpty(), "$jine nedotčeno")
            uklid()
        }
    }

    /** Chyba uprostřed hledání volného jména (−25308 u třetího) → `Chyba`, nic se nepřejmenuje, data zůstanou. */
    @Test
    fun chybaUprostredHledaniJmena() {
        var hledani = 0
        val z = ZaznamKeychain(podvrh = { op, d ->
            if (op == ZaznamKeychain.Op.NAJDI && ucet(d)?.startsWith("stav.vadny-") == true) {
                if (++hledani < 3) OsStatus.USPECH else OsStatus.NEDOSTUPNE
            } else {
                null
            }
        })
        val k = PolozkyKeychainu(z)
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, "data".encodeToByteArray()))
        val uprav = z.operace.count { it == ZaznamKeychain.Op.UPRAV }
        assertEquals(PolozkyKeychainu.Odlozeni.Chyba(OsStatus.NEDOSTUPNE), k.odlozStav(PRODUKCE, 7))
        assertEquals(3, hledani)
        assertEquals(listOf("stav.vadny-7", "stav.vadny-7-1", "stav.vadny-7-2"), z.ucty.takeLast(3))
        assertEquals(uprav, z.operace.count { it == ZaznamKeychain.Op.UPRAV }, "nic se nepřejmenovalo")
        assertContentEquals("data".encodeToByteArray(), data(k.cti(PRODUKCE, stav, 100)))
        assertTrue(atributy(PRODUKCE, "stav.vadny-7").isEmpty())
    }

    /** Souběh při přejmenování (SecItemUpdate −25299: cílové jméno mezitím vzniklo) → `Chyba`, `stav` zůstane. */
    @Test
    fun soubehPriPrejmenovani() {
        val z = ZaznamKeychain(podvrh = { op, _ ->
            if (op == ZaznamKeychain.Op.UPRAV) OsStatus.DUPLICITA else null
        })
        assertEquals(OsStatus.USPECH, PolozkyKeychainu.systemove().zapis(PLAYGROUND, stav, byteArrayOf(9)))
        assertEquals(PolozkyKeychainu.Odlozeni.Chyba(OsStatus.DUPLICITA), PolozkyKeychainu(z).odlozStav(PLAYGROUND, 8))
        assertEquals(listOf<String?>("stav.vadny-8"), z.noveUcty.toList())
        assertContentEquals(byteArrayOf(9), dataUctu(PLAYGROUND, "stav"))
        assertTrue(atributy(PLAYGROUND, "stav.vadny-8").isEmpty())
    }

    /** Odložení v PRODUKCI nesahá na `stav` ani na odložené položky PG (a naopak). */
    @Test
    fun odlozeniOddelenePodleProstredi() {
        val k = PolozkyKeychainu.systemove()
        assertEquals(OsStatus.USPECH, k.zapis(PLAYGROUND, stav, "pg".encodeToByteArray()))
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, "prod".encodeToByteArray()))
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PRODUKCE, 1_800_000_000))
        assertContentEquals("pg".encodeToByteArray(), data(k.cti(PLAYGROUND, stav, 100)), "PG stav zůstává")
        assertTrue(atributy(PLAYGROUND, "stav.vadny-1800000000").isEmpty(), "PG bez odložené položky")
        assertContentEquals("prod".encodeToByteArray(), dataUctu(PRODUKCE, "stav.vadny-1800000000"))
        // stejné jméno odložené položky v PG je volné (kolize se počítají jen ve službě prostředí)
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PLAYGROUND, 1_800_000_000))
        assertContentEquals("pg".encodeToByteArray(), dataUctu(PLAYGROUND, "stav.vadny-1800000000"))
        assertTrue(atributy(PLAYGROUND, "stav.vadny-1800000000-1").isEmpty())
    }

    /** Úspěch bez dat (`CFData` chybí) → `Chyba(DEKODOVANI)`, ne prázdná data ani `Chybi`. */
    @Test
    fun uspechBezDatJeChybaDekodovani() {
        val k = PolozkyKeychainu(ZaznamKeychain(podvrh = { op, _ -> if (op == ZaznamKeychain.Op.NAJDI) 0 else null }))
        assertEquals(PolozkyKeychainu.Cteni.Chyba(OsStatus.DEKODOVANI), k.cti(PRODUKCE, znacka, 100))
    }

    /** Update −25308 (zamčeno) se vrátí hned: žádné SecItemAdd ani zpětné čtení. Přepis existující = bez Add. */
    @Test
    fun zapisNedostupnyBezAddAPrepisBezAdd() {
        val zamceno = ZaznamKeychain(podvrh = { op, _ ->
            if (op == ZaznamKeychain.Op.UPRAV) OsStatus.NEDOSTUPNE else null
        })
        assertEquals(OsStatus.NEDOSTUPNE, PolozkyKeychainu(zamceno).zapis(PRODUKCE, stav, byteArrayOf(1)))
        assertEquals(listOf(ZaznamKeychain.Op.UPRAV), zamceno.operace)
        val z = ZaznamKeychain()
        val k = PolozkyKeychainu(z)
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, byteArrayOf(1)))
        assertEquals(
            listOf(ZaznamKeychain.Op.UPRAV, ZaznamKeychain.Op.PRIDEJ, ZaznamKeychain.Op.NAJDI),
            z.operace,
            "založení: Update −25300 → Add → zpětné čtení",
        )
        z.operace.clear()
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, byteArrayOf(2)))
        assertEquals(listOf(ZaznamKeychain.Op.UPRAV, ZaznamKeychain.Op.NAJDI), z.operace, "přepis bez Add")
        assertContentEquals(byteArrayOf(2), data(k.cti(PRODUKCE, stav, 10)))
        assertEquals(1, atributy(PRODUKCE, "stav").size)
    }

    /** Záporný čas dá jméno mimo povolený tvar: chyba volajícího (IAE), nic se nezmění. */
    @Test
    fun zapornyCasOdlozeniJeChybaVolajiciho() {
        val k = PolozkyKeychainu.systemove()
        assertEquals(OsStatus.USPECH, k.zapis(PRODUKCE, stav, byteArrayOf(3)))
        assertFailsWith<IllegalArgumentException> { k.odlozStav(PRODUKCE, -1) }
        assertContentEquals(byteArrayOf(3), dataUctu(PRODUKCE, "stav"))
        // největší epocha (19 číslic) je ještě povolený tvar
        assertEquals(PolozkyKeychainu.Odlozeni.Ok, k.odlozStav(PRODUKCE, Long.MAX_VALUE))
        assertContentEquals(byteArrayOf(3), dataUctu(PRODUKCE, "stav.vadny-${Long.MAX_VALUE}"))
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

        /** Každý dotaz (i atributy SecItemAdd): třída GenericPassword?, služba, účet. */
        val dotazy = mutableListOf<Triple<Boolean, String?, String?>>()

        /** Účet v `zmeny` každého SecItemUpdate (`null` = účet se nemění). */
        val noveUcty = mutableListOf<String?>()

        /** Pro každé SecItemAdd / SecItemUpdate: obsahují atributy [zakladniAtributy]? */
        val pridani = mutableListOf<Boolean>()
        val upravy = mutableListOf<Boolean>()

        private fun zapisDotaz(d: CFDictionaryRef) {
            dotazy += Triple(
                cfRovno(CFDictionaryGetValue(d, kSecClass), kSecClassGenericPassword),
                text(CFDictionaryGetValue(d, kSecAttrService)),
                ucet(d),
            )
        }

        override fun pridej(atributy: CFDictionaryRef): Int {
            operace += Op.PRIDEJ
            pridani += spravneAtributy(atributy)
            zapisDotaz(atributy)
            return podvrh(Op.PRIDEJ, atributy) ?: SystemovyKeychain.pridej(atributy)
        }

        override fun najdi(dotaz: CFDictionaryRef): Nalez {
            operace += Op.NAJDI
            ucty += ucet(dotaz)
            zapisDotaz(dotaz)
            return podvrh(Op.NAJDI, dotaz)?.let { Nalez(it, null) } ?: SystemovyKeychain.najdi(dotaz)
        }

        override fun uprav(dotaz: CFDictionaryRef, zmeny: CFDictionaryRef): Int {
            operace += Op.UPRAV
            upravy += spravneAtributy(zmeny)
            zapisDotaz(dotaz)
            noveUcty += ucet(zmeny)
            return podvrh(Op.UPRAV, dotaz) ?: SystemovyKeychain.uprav(dotaz, zmeny)
        }

        override fun smaz(dotaz: CFDictionaryRef): Int = fail("adaptér trezoru nesmí mazat")
    }

    private companion object {
        fun text(v: platform.CoreFoundation.CFTypeRef?): String? = v?.let { CFBridgingRelease(CFRetain(it)) as? String }

        fun ucet(d: CFDictionaryRef): String? = text(CFDictionaryGetValue(d, kSecAttrAccount))
    }
}
