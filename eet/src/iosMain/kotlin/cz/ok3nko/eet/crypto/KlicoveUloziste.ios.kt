@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.reinterpret
import platform.CoreFoundation.CFArrayGetCount
import platform.CoreFoundation.CFArrayGetTypeID
import platform.CoreFoundation.CFArrayGetValueAtIndex
import platform.CoreFoundation.CFArrayRef
import platform.CoreFoundation.CFDictionaryGetTypeID
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionaryRemoveValue
import platform.CoreFoundation.CFGetTypeID
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRelease
import platform.Foundation.NSNumber
import platform.Security.SecKeyCopyAttributes
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyRef
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrApplicationLabel
import platform.Security.kSecAttrApplicationTag
import platform.Security.kSecAttrGeneric
import platform.Security.kSecAttrIsPermanent
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPrivate
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeRSA
import platform.Security.kSecAttrLabel
import platform.Security.kSecAttrService
import platform.Security.kSecAttrSynchronizable
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassKey
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitAll
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnAttributes
import platform.Security.kSecReturnData
import platform.Security.kSecReturnRef
import platform.Security.kSecValueData
import platform.Security.kSecValueRef

/** Způsob zápisu privátního klíče do Keychainu (docs/31 kap. 4.3; identita vypuštěna, bz 1). */
internal enum class VariantaZapisu { REF, DATA }

/** Prefix tagu klíče a služby metadat. */
private const val PREFIX = "cz.ok3nko.pokladna.eet."

/** `kSecAttrApplicationTag` klíče aliasu. */
internal fun tagKlice(alias: String): ByteArray = (PREFIX + alias).encodeToByteArray()

/** `kSecAttrService` metadat prostředí. */
internal fun sluzbaMetadat(p: EetEnvironment): String = PREFIX + p.name

/**
 * iOS Keychain [C2 A] (docs/31 kap. 4.3):
 * - privátní klíč `kSecClassKey` (RSA, privátní) s tagem `PREFIX + alias` a `ApplicationLabel` z atributů veřejného
 *   klíče (nepočítá se SHA-1 v Kotlinu); dotazy tag + label, `MatchLimitAll`, právě jedna položka;
 * - metadata `kSecClassGenericPassword`: service podle prostředí, account = alias, generic = instalace, data = DER;
 * - všechny položky jen `AfterFirstUnlockThisDeviceOnly`, bez synchronizace a access group ([zakladniAtributy]);
 *   po zápisu se atributy čtou zpět a případně opraví;
 * - zápis klíče `kSecValueRef`, při selhání [zapisKlicPresData] (`CFData`); identita (`SecIdentityRef`) se nepoužívá.
 *
 * Neexportovatelnost softwarového RSA klíče iOS nezaručí [ODCHYLKA `28` bz 6(c), C7 A].
 */
@Suppress("TooManyFunctions") // implementace rozhraní platformy + pomocné dotazy Keychainu
internal class IosKeychain(private val api: KeychainApi) : PlatformaKlicu {

    /** Jen testy: vnutí variantu zápisu klíče (zpětné čtení atributů pro každou variantu, bz d5). */
    internal var vynucenaVarianta: VariantaZapisu? = null

    /** Jen testy a diagnostika: varianta posledního úspěšného zápisu klíče. */
    internal var posledniVarianta: VariantaZapisu? = null
        private set

    override fun cti(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray): CteniKlice =
        CfObor().use { cf ->
            val label = labelZPkcs1(cf, verejnyPkcs1)
                ?: return CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "label")
            val vlastni = klice(cf, alias, label)
            when {
                vlastni.status != OsStatus.USPECH && vlastni.status != OsStatus.NENALEZENO -> chybaCteni(vlastni.status)

                vlastni.klice.size > 1 -> CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "vicePolozek")

                vlastni.klice.size == 1 -> verejnyZKlice(cf, vlastni.klice[0])

                // s naším labelem nic: leží pod tagem klíč jiného páru? (pak nikdy nenahradit, kap. 4.1.1)
                else -> {
                    val cizi = klice(cf, alias, null)
                    when {
                        cizi.status != OsStatus.USPECH && cizi.status != OsStatus.NENALEZENO -> chybaCteni(cizi.status)
                        cizi.klice.isEmpty() -> CteniKlice.Zadny
                        cizi.klice.size > 1 -> CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "vicePolozek")
                        else -> verejnyZKlice(cf, cizi.klice[0])
                    }
                }
            }
        }

    override fun zapis(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = CfObor().use { cf ->
        val ref = (klic as? IosKlic)?.ref ?: return ZapisKlice.Chyba("typKlice-ios")
        // label z atributů veřejného klíče téhož páru (kap. 4.3, bz d3)
        val verejny = cf.drz(SecKeyCopyPublicKey(ref)) ?: return ZapisKlice.Chyba("verejny")
        val label = labelKlice(cf, verejny) ?: return ZapisKlice.Chyba("label")
        val s = zapisKlic(cf, alias, label, ref)
        if (s != OsStatus.USPECH) return zapisChyba(s, "SecItemAdd")
        metadataAAtributy(cf, prostredi, alias, label, certifikatDer, instalace)
    }

    /** iOS: smazání klíče (tag) a nový zápis; selhání → `Chyba("vymena")` v [KlicoveUloziste] (kap. 4.1.1). */
    override fun vymen(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice {
        val s = CfObor().use { cf -> api.smaz(dotazKlice(cf, alias, null, jenPrivatni = false)) }
        if (s != OsStatus.USPECH && s != OsStatus.NENALEZENO) return zapisChyba(s, "SecItemDelete")
        return zapis(prostredi, alias, klic, verejnyPkcs1, certifikatDer, instalace)
    }

    override fun dopln(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = CfObor().use { cf ->
        val label = labelZPkcs1(cf, verejnyPkcs1) ?: return ZapisKlice.Chyba("label")
        metadataAAtributy(cf, prostredi, alias, label, certifikatDer, instalace)
    }

    override fun podepis(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        data: ByteArray,
    ): ByteArray = CfObor().use { cf ->
        val label = labelZPkcs1(cf, verejnyPkcs1)
            ?: throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "label")
        val k = klice(cf, alias, label)
        when {
            k.status == OsStatus.NENALEZENO || (k.status == OsStatus.USPECH && k.klice.isEmpty()) ->
                throw EetPodpisException(
                    DruhChybyPodpisu.KLIC_CHYBI,
                    OsStatus.NENALEZENO.toLong(),
                    "SecItemCopyMatching",
                )

            k.status != OsStatus.USPECH -> throw EetPodpisException(
                KlasifikacePodpisu.ios(k.status.toLong(), null),
                k.status.toLong(),
                "SecItemCopyMatching",
            )

            k.klice.size > 1 -> throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "vicePolozek")

            else -> podepisSecKey(k.klice[0], data)
        }
    }

    /** Nejdřív metadata, pak klíč podle tagu **bez labelu** (smaže i zbloudilé položky; bz d4); −25300 = OK. */
    override fun smaz(prostredi: EetEnvironment, alias: String): Boolean = CfObor().use { cf ->
        val m = api.smaz(dotazMetadat(cf, prostredi, alias))
        if (m != OsStatus.USPECH && m != OsStatus.NENALEZENO) return false
        val k = api.smaz(dotazKlice(cf, alias, null, jenPrivatni = false))
        k == OsStatus.USPECH || k == OsStatus.NENALEZENO
    }

    /** `Ano` jen s metadaty (se shodnou instalací, je-li zadaná) **i** klíčem (kap. 4.3, bz d7). */
    override fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu =
        CfObor().use { cf ->
            val q = dotazMetadat(cf, prostredi, alias)
            q.nastav(kSecReturnAttributes, kCFBooleanTrue)
            q.nastav(kSecMatchLimit, kSecMatchLimitOne)
            val m = api.najdi(q)
            cf.drz(m.hodnota)
            when (m.status) {
                OsStatus.USPECH -> Unit
                OsStatus.NENALEZENO -> return StavAliasu.Ne
                else -> return StavAliasu.Nedostupny(m.status.toLong())
            }
            if (instalace != null) {
                val atributy = slovnikZ(m.hodnota) ?: return StavAliasu.Ne
                val generic = jakoData(CFDictionaryGetValue(atributy, kSecAttrGeneric))
                if (generic == null || bajty(generic).decodeToString() != instalace) return StavAliasu.Ne
            }
            val k = dotazKlice(cf, alias, null, jenPrivatni = true)
            k.nastav(kSecMatchLimit, kSecMatchLimitOne)
            val kn = api.najdi(k)
            cf.drz(kn.hodnota)
            when (kn.status) {
                OsStatus.USPECH -> StavAliasu.Ano
                OsStatus.NENALEZENO -> StavAliasu.Ne
                else -> StavAliasu.Nedostupny(kn.status.toLong())
            }
        }

    override fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean =
        CfObor().use { cf ->
            val zmeny = cf.slovnik()
            zmeny.nastav(kSecAttrGeneric, cf.data(instalace.encodeToByteArray()))
            zakladniAtributy(zmeny)
            api.uprav(dotazMetadat(cf, prostredi, alias), zmeny) == OsStatus.USPECH
        }

    override fun seznam(prostredi: EetEnvironment): List<String> = CfObor().use { cf ->
        val q = cf.slovnik()
        q.nastav(kSecClass, kSecClassGenericPassword)
        q.nastav(kSecAttrService, cf.text(sluzbaMetadat(prostredi)))
        q.nastav(kSecReturnAttributes, kCFBooleanTrue)
        q.nastav(kSecMatchLimit, kSecMatchLimitAll)
        val n = api.najdi(q)
        cf.drz(n.hodnota)
        if (n.status != OsStatus.USPECH) return emptyList()
        polozkyPole(n.hodnota).mapNotNull { slovnikZ(it) }.mapNotNull { a ->
            CFDictionaryGetValue(a, kSecAttrAccount)?.let { CFBridgingRelease(CFRetain(it)) as? String }
        }
    }

    override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray? = CfObor().use { cf ->
        val q = dotazMetadat(cf, prostredi, alias)
        q.nastav(kSecReturnData, kCFBooleanTrue)
        q.nastav(kSecMatchLimit, kSecMatchLimitOne)
        val n = api.najdi(q)
        cf.drz(n.hodnota)
        if (n.status != OsStatus.USPECH) null else jakoData(n.hodnota)?.let { bajty(it) }
    }

    override fun smazAliasSpiku(): Boolean = true

    // --- zápis -------------------------------------------------------------------------------------------------

    /** Klíč: nejdřív `kSecValueRef`, při selhání `CFData` ([zapisKlicPresData]); vrací OSStatus. */
    private fun zapisKlic(cf: CfObor, alias: String, label: ByteArray, ref: SecKeyRef): Int {
        val a = cf.slovnik()
        a.nastav(kSecClass, kSecClassKey)
        a.nastav(kSecAttrKeyClass, kSecAttrKeyClassPrivate)
        a.nastav(kSecAttrKeyType, kSecAttrKeyTypeRSA)
        a.nastav(kSecAttrApplicationTag, cf.data(tagKlice(alias)))
        a.nastav(kSecAttrApplicationLabel, cf.data(label))
        a.nastav(kSecAttrLabel, cf.text(alias))
        a.nastav(kSecAttrIsPermanent, kCFBooleanTrue)
        zakladniAtributy(a)
        val vynucena = vynucenaVarianta
        if (vynucena != VariantaZapisu.DATA) {
            a.nastav(kSecValueRef, ref)
            val s = api.pridej(a)
            CFDictionaryRemoveValue(a, kSecValueRef)
            if (s == OsStatus.USPECH) posledniVarianta = VariantaZapisu.REF
            val konec = s == OsStatus.USPECH || vynucena == VariantaZapisu.REF ||
                s == OsStatus.NEDOSTUPNE || s == OsStatus.DUPLICITA
            if (konec) return s
        }
        val s = zapisKlicPresData(api, a, ref)
        if (s == OsStatus.USPECH) posledniVarianta = VariantaZapisu.DATA
        return s
    }

    @Suppress("LongParameterList", "ReturnCount") // kroky zápisu nad týmiž vstupy, každý s vlastním výsledkem
    private fun metadataAAtributy(
        cf: CfObor,
        p: EetEnvironment,
        alias: String,
        label: ByteArray,
        der: ByteArray,
        instalace: String,
    ): ZapisKlice {
        val m = ulozMetadata(cf, p, alias, der, instalace)
        if (m == OsStatus.NEDOSTUPNE) return ZapisKlice.Nedostupne(m.toLong())
        if (m != OsStatus.USPECH) return ZapisKlice.Chyba("metadata")
        return if (opravAtributy(cf, p, alias, label)) ZapisKlice.Ok else ZapisKlice.Chyba("atributy")
    }

    /** Metadata: přidat, existují-li, přepsat DER a instalaci (atributy přes [zakladniAtributy]). */
    private fun ulozMetadata(cf: CfObor, p: EetEnvironment, alias: String, der: ByteArray, instalace: String): Int {
        val generic = cf.data(instalace.encodeToByteArray())
        val data = cf.data(der)
        val a = dotazMetadat(cf, p, alias)
        a.nastav(kSecAttrGeneric, generic)
        a.nastav(kSecValueData, data)
        zakladniAtributy(a)
        val s = api.pridej(a)
        if (s != OsStatus.DUPLICITA) return s
        val zmeny = cf.slovnik()
        zmeny.nastav(kSecAttrGeneric, generic)
        zmeny.nastav(kSecValueData, data)
        zakladniAtributy(zmeny)
        return api.uprav(dotazMetadat(cf, p, alias), zmeny)
    }

    /**
     * Zpětné čtení atributů klíče (tag + label) i metadat; jiná dostupnost nebo synchronizace → `SecItemUpdate`
     * přes [zakladniAtributy] a nové čtení (bz D4). false = oprava selhala.
     */
    private fun opravAtributy(cf: CfObor, p: EetEnvironment, alias: String, label: ByteArray): Boolean {
        val dotazy = listOf<() -> CFMutableDictionaryRef>(
            { dotazKlice(cf, alias, label, jenPrivatni = true) },
            { dotazMetadat(cf, p, alias) },
        )
        return dotazy.all { dotaz ->
            when (atributyOk(cf, dotaz())) {
                true -> true

                false -> {
                    val zmeny = cf.slovnik()
                    zakladniAtributy(zmeny)
                    api.uprav(dotaz(), zmeny) == OsStatus.USPECH && atributyOk(cf, dotaz()) == true
                }

                null -> false
            }
        }
    }

    /** true = všechny položky dotazu mají správné atributy; false = některá ne; null = čtení selhalo / nic. */
    @Suppress("ReturnCount") // chyba čtení a prázdný výsledek před kontrolou položek
    private fun atributyOk(cf: CfObor, dotaz: CFMutableDictionaryRef): Boolean? {
        dotaz.nastav(kSecReturnAttributes, kCFBooleanTrue)
        dotaz.nastav(kSecMatchLimit, kSecMatchLimitAll)
        val n = api.najdi(dotaz)
        cf.drz(n.hodnota)
        if (n.status != OsStatus.USPECH) return null
        val polozky = polozkyPole(n.hodnota).mapNotNull { slovnikZ(it) }
        if (polozky.isEmpty()) return null
        return polozky.all { spravneAtributy(it) }
    }

    // --- dotazy ------------------------------------------------------------------------------------------------

    private fun dotazKlice(cf: CfObor, alias: String, label: ByteArray?, jenPrivatni: Boolean): CFMutableDictionaryRef {
        val d = cf.slovnik()
        d.nastav(kSecClass, kSecClassKey)
        if (jenPrivatni) d.nastav(kSecAttrKeyClass, kSecAttrKeyClassPrivate)
        d.nastav(kSecAttrApplicationTag, cf.data(tagKlice(alias)))
        if (label != null) d.nastav(kSecAttrApplicationLabel, cf.data(label))
        return d
    }

    private fun dotazMetadat(cf: CfObor, p: EetEnvironment, alias: String): CFMutableDictionaryRef {
        val d = cf.slovnik()
        d.nastav(kSecClass, kSecClassGenericPassword)
        d.nastav(kSecAttrService, cf.text(sluzbaMetadat(p)))
        d.nastav(kSecAttrAccount, cf.text(alias))
        return d
    }

    private class Klice(val status: Int, val klice: List<SecKeyRef>)

    /** Privátní klíče pod tagem (a labelem, je-li zadaný); reference patří poli v [cf]. */
    private fun klice(cf: CfObor, alias: String, label: ByteArray?): Klice {
        val d = dotazKlice(cf, alias, label, jenPrivatni = true)
        d.nastav(kSecReturnRef, kCFBooleanTrue)
        d.nastav(kSecMatchLimit, kSecMatchLimitAll)
        val n = api.najdi(d)
        cf.drz(n.hodnota)
        if (n.status != OsStatus.USPECH) return Klice(n.status, emptyList())
        return Klice(
            n.status,
            polozkyPole(n.hodnota).map {
                val k: SecKeyRef = it.reinterpret()
                k
            },
        )
    }

    private fun verejnyZKlice(cf: CfObor, klic: SecKeyRef): CteniKlice {
        val pub = cf.drz(SecKeyCopyPublicKey(klic))
        val v = pub?.let { verejnyKlic(it) }?.let { RsaVerejny.zPkcs1(it) }
        return if (v == null) CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "verejny") else CteniKlice.Klic(v)
    }

    private fun chybaCteni(status: Int): CteniKlice =
        CteniKlice.Chyba(KlasifikacePodpisu.ios(status.toLong(), null), status.toLong(), "SecItemCopyMatching")

    private fun zapisChyba(status: Int, puvod: String): ZapisKlice = if (status == OsStatus.NEDOSTUPNE) {
        ZapisKlice.Nedostupne(status.toLong())
    } else {
        ZapisKlice.Chyba("$puvod$status")
    }
}

/** `ApplicationLabel` veřejného klíče z `RSAPublicKey` (`SecKeyCreateWithData` v paměti; kap. 4.3 bz d3). */
internal fun labelZPkcs1(cf: CfObor, pkcs1: ByteArray): ByteArray? =
    verejnyZPkcs1(cf, pkcs1)?.let { labelKlice(cf, it) }

/** `kSecAttrApplicationLabel` z atributů klíče [klic] (`SecKeyCopyAttributes`). */
internal fun labelKlice(cf: CfObor, klic: SecKeyRef): ByteArray? {
    val a: CFDictionaryRef = cf.drz(SecKeyCopyAttributes(klic)) ?: return null
    return jakoData(CFDictionaryGetValue(a, kSecAttrApplicationLabel))?.let { bajty(it) }
}

/** `AfterFirstUnlockThisDeviceOnly` a synchronizace chybí nebo je false. */
internal fun spravneAtributy(a: CFDictionaryRef): Boolean {
    val pristup = CFDictionaryGetValue(a, kSecAttrAccessible)
    val sync = CFDictionaryGetValue(a, kSecAttrSynchronizable)
    val pristupOk = cfRovno(pristup, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
    val syncOk = sync == null || (CFBridgingRelease(CFRetain(sync)) as? NSNumber)?.boolValue == false
    return pristupOk && syncOk
}

/** Prvky `CFArray` (vypůjčené); jiný typ než pole → prázdný seznam. */
internal fun polozkyPole(v: CFTypeRef?): List<CFTypeRef> {
    if (v == null || CFGetTypeID(v) != CFArrayGetTypeID()) return emptyList()
    val pole: CFArrayRef = v.reinterpret()
    return (0 until CFArrayGetCount(pole)).mapNotNull { CFArrayGetValueAtIndex(pole, it) }
}

internal fun slovnikZ(v: CFTypeRef?): CFDictionaryRef? =
    v?.takeIf { CFGetTypeID(it) == CFDictionaryGetTypeID() }?.reinterpret()

private val VYCHOZI_KEYCHAIN = IosKeychain(SystemovyKeychain)

internal actual fun vychoziPlatformaKlicu(): PlatformaKlicu = VYCHOZI_KEYCHAIN
