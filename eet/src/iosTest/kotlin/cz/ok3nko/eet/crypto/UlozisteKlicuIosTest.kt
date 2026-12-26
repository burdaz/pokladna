@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSNumber
import platform.Foundation.numberWithInt
import platform.Security.SecItemAdd
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlock
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrApplicationLabel
import platform.Security.kSecAttrApplicationTag
import platform.Security.kSecAttrCreator
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPrivate
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeRSA
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassKey
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitAll
import platform.Security.kSecReturnAttributes
import platform.Security.kSecValueRef
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Kontrakt nad skutečným Keychainem simulátoru (docs/31 kap. 8.2) + případy jen pro iOS: zpětné čtení atributů
 * pro obě varianty zápisu, label, víc položek pod tagem, zbloudilá položka, oprava atributů, částečné selhání
 * (fake [KeychainApi]). Keychain v `.kexe` bez entitlements by vracel −34018 – pak tyto testy selžou (ne přeskočí).
 */
internal class UlozisteKlicuIosTest : UlozisteKlicuKontrakt() {

    private val keychain = vychoziPlatformaKlicu() as IosKeychain

    /** Bez splněné stráže se žádný test nespustí (docs/54 Q3 A). */
    @BeforeTest
    fun straz() {
        StrazKeychainu.skupina()
    }

    @AfterTest
    fun obnovVariantu() {
        keychain.vynucenaVarianta = null
    }

    @Test
    fun zpetneCteniAtributuALabelProObeVariantyZapisu() {
        for (v in VariantaZapisu.entries) {
            keychain.vynucenaVarianta = v
            val c = Pripad()
            assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE), "$v")
            assertEquals(v, keychain.posledniVarianta, "použitá varianta")
            val klice = atributy(dotazTag(c.alias))
            assertEquals(1, klice.size, "$v: položek klíče pod tagem")
            assertTrue(klice.all { spravneAtributy(it) }, "$v: atributy klíče")
            val metadata = atributy(dotazMetadat(PLAYGROUND, c.alias))
            assertEquals(1, metadata.size, "$v: položek metadat")
            assertTrue(metadata.all { spravneAtributy(it) }, "$v: atributy metadat")
            // label položky privátního klíče = label veřejného klíče z SecKeyCreateWithData (bz d3)
            val label = CfObor().use { cf -> labelZPkcs1(cf, c.overeny.leaf.rsaPkcs1!!) }
            val ulozeny = jakoData(CFDictionaryGetValue(klice[0], kSecAttrApplicationLabel))?.let { bajty(it) }
            assertNotNull(label)
            assertContentEquals(label, ulozeny, "$v: ApplicationLabel")
            assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der), "$v")
            overPodpis(c.der, uloziste.podepisovac(PLAYGROUND, c.alias, c.der))
        }
        println("OVĚŘENO: Keychain simulátoru, zápis ref i CFData, atributy AfterFirstUnlockThisDeviceOnly, label")
    }

    @Test
    fun dvePolozkySeStejnymTagemALabelem() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        // druhá položka téhož klíče (jiný kSecAttrCreator = jiný primární klíč položky)
        val label = CfObor().use { cf -> labelZPkcs1(cf, c.overeny.leaf.rsaPkcs1!!) }!!
        val s = CfObor().use { cf ->
            val a = cf.slovnik()
            a.nastav(kSecClass, kSecClassKey)
            a.nastav(kSecAttrKeyClass, kSecAttrKeyClassPrivate)
            a.nastav(kSecAttrKeyType, kSecAttrKeyTypeRSA)
            a.nastav(kSecAttrApplicationTag, cf.data(tagKlice(c.alias)))
            a.nastav(kSecAttrApplicationLabel, cf.data(label))
            a.nastav(kSecAttrCreator, cf.drz(CFBridgingRetain(NSNumber.numberWithInt(0x45455432))))
            a.nastav(kSecValueRef, (c.p12.klic as IosKlic).ref)
            SecItemAdd(a, null)
        }
        assertEquals(OsStatus.USPECH, s, "druhá položka se stejným tagem a labelem")
        assertEquals(2, atributy(dotazTag(c.alias)).size)
        assertEquals(UlozeniKlice.Chyba("vicePolozek"), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        val e = runCatching { uloziste.podepisovac(PLAYGROUND, c.alias, c.der).sign(byteArrayOf(1)) }.exceptionOrNull()
        assertEquals(DruhChybyPodpisu.PODPIS, (e as? EetPodpisException)?.druh)
        // smaz podle tagu smaže obě
        assertTrue(uloziste.smaz(PLAYGROUND, c.alias))
        assertEquals(0, atributy(dotazTag(c.alias)).size)
    }

    @Test
    fun smazSmazeZbloudilouPolozkuSeStejnymTagem() {
        val a = Pripad()
        val b = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(a.overeny, a.p12, INSTALACE))
        // klíč B pod tagem aliasu A (jiný label)
        assertEquals(OsStatus.USPECH, pridejKlic(a.alias, (b.par.klic as IosKlic)))
        assertEquals(2, atributy(dotazTag(a.alias)).size)
        // vlastní položka (tag + label) se dál najde a podepisuje
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, a.alias, a.der))
        assertTrue(uloziste.smaz(PLAYGROUND, a.alias))
        assertEquals(0, atributy(dotazTag(a.alias)).size)
        assertEquals(0, atributy(dotazMetadat(PLAYGROUND, a.alias)).size)
    }

    @Test
    fun opravaAtributu() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        // položkám se zvenku nastaví jiná dostupnost (bez ThisDeviceOnly)
        for (dotaz in listOf(dotazTag(c.alias), dotazMetadat(PLAYGROUND, c.alias))) {
            val s = CfObor().use { cf ->
                val zmeny = cf.slovnik()
                zmeny.nastav(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlock)
                SecItemUpdate(dotaz(cf), zmeny)
            }
            assertEquals(OsStatus.USPECH, s)
        }
        assertTrue(atributy(dotazTag(c.alias)).none { spravneAtributy(it) }, "příprava: špatná dostupnost klíče")
        assertEquals(UlozeniKlice.Ulozeno(novy = false), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertTrue(atributy(dotazTag(c.alias)).all { spravneAtributy(it) }, "opraveno: klíč")
        assertTrue(atributy(dotazMetadat(PLAYGROUND, c.alias)).all { spravneAtributy(it) }, "opraveno: metadata")
    }

    @Test
    fun existujePoCastecnemSelhani() {
        val c = Pripad()
        // metadata nejdou zapsat → klíč zůstane, existuje = Ne
        val bezMetadat = KlicoveUloziste(IosKeychain(SelhavajiciKeychain { jeTrida(it, kSecClassGenericPassword) }))
        assertEquals(UlozeniKlice.Chyba("metadata"), bezMetadat.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(1, atributy(dotazTag(c.alias)).size)
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
        // další import téhož páru metadata doplní
        assertEquals(UlozeniKlice.Ulozeno(novy = false), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(StavAliasu.Ano, uloziste.existuje(PLAYGROUND, c.alias, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, "jina-instalace"))
        // bez klíče (jen metadata) → Ne
        assertEquals(OsStatus.USPECH, CfObor().use { cf -> SecItemDelete(dotazTag(c.alias)(cf)) })
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
    }

    @Test
    fun selhaniZapisuPriVymene() {
        val c = Pripad()
        assertEquals(ZapisKlice.Ok, vlozPrimo(c.alias, TestovaciKlice.poskozeny(c.par), c.der))
        val bezZapisuKlice = KlicoveUloziste(IosKeychain(SelhavajiciKeychain { jeTrida(it, kSecClassKey) }))
        assertEquals(UlozeniKlice.Chyba("vymena"), bezZapisuKlice.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(0, atributy(dotazTag(c.alias)).size, "starý klíč smazán, nový nezapsán")
        // klíč téhož páru je dál v .p12: další import ho zapíše
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
    }

    @Test
    fun instalaceASeznam() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertTrue(uloziste.aktualizujInstalaci(PLAYGROUND, c.alias, "nova"))
        assertEquals(StavAliasu.Ano, uloziste.existuje(PLAYGROUND, c.alias, "nova"))
        assertTrue(c.alias !in uloziste.seznam(EetEnvironment.PRODUKCE))
        assertTrue(uloziste.smazAliasSpiku())
    }

    // --- pomocné dotazy přímo do Keychainu ---------------------------------------------------------------

    private fun dotazTag(alias: String): (CfObor) -> CFMutableDictionaryRef = { cf ->
        cf.slovnik().also {
            it.nastav(kSecClass, kSecClassKey)
            it.nastav(kSecAttrApplicationTag, cf.data(tagKlice(alias)))
        }
    }

    private fun dotazMetadat(p: EetEnvironment, alias: String): (CfObor) -> CFMutableDictionaryRef = { cf ->
        cf.slovnik().also {
            it.nastav(kSecClass, kSecClassGenericPassword)
            it.nastav(kSecAttrService, cf.text(sluzbaMetadat(p)))
            it.nastav(kSecAttrAccount, cf.text(alias))
        }
    }

    /** Atributy všech položek dotazu (slovníky platí jen uvnitř; kopie hodnot si test bere hned). */
    private fun atributy(dotaz: (CfObor) -> CFMutableDictionaryRef): List<CFDictionaryRef> {
        val cf = CfObor() // záměrně neuzavřený do konce testu: slovníky se čtou po návratu (únik v testu přijat)
        val d = dotaz(cf)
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

    private fun pridejKlic(alias: String, klic: IosKlic): Int = CfObor().use { cf ->
        val a = cf.slovnik()
        a.nastav(kSecClass, kSecClassKey)
        a.nastav(kSecAttrKeyClass, kSecAttrKeyClassPrivate)
        a.nastav(kSecAttrApplicationTag, cf.data(tagKlice(alias)))
        a.nastav(kSecValueRef, klic.ref)
        SecItemAdd(a, null)
    }

    private fun jeTrida(a: CFDictionaryRef, trida: platform.CoreFoundation.CFStringRef?): Boolean =
        cfRovno(CFDictionaryGetValue(a, kSecClass), trida)

    /** Keychain, kde `pridej` pro vybrané položky selže (vlastní kód −4 = errSecUnimplemented). */
    private class SelhavajiciKeychain(private val selze: (CFDictionaryRef) -> Boolean) : KeychainApi {
        override fun pridej(atributy: CFDictionaryRef): Int =
            if (selze(atributy)) CHYBA else SystemovyKeychain.pridej(atributy)

        override fun najdi(dotaz: CFDictionaryRef): Nalez = SystemovyKeychain.najdi(dotaz)
        override fun uprav(dotaz: CFDictionaryRef, zmeny: CFDictionaryRef): Int = SystemovyKeychain.uprav(dotaz, zmeny)
        override fun smaz(dotaz: CFDictionaryRef): Int = SystemovyKeychain.smaz(dotaz)

        companion object {
            const val CHYBA = -4
        }
    }
}
