@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.X509Udaje
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFArrayGetCount
import platform.CoreFoundation.CFArrayGetValueAtIndex
import platform.CoreFoundation.CFArrayRef
import platform.CoreFoundation.CFArrayRefVar
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFErrorRefVar
import platform.CoreFoundation.CFRelease
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import platform.Security.SecCertificateCopyData
import platform.Security.SecCertificateRef
import platform.Security.SecCertificateRefVar
import platform.Security.SecIdentityCopyCertificate
import platform.Security.SecIdentityCopyPrivateKey
import platform.Security.SecIdentityRef
import platform.Security.SecKeyCopyAttributes
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyCreateSignature
import platform.Security.SecKeyRef
import platform.Security.SecKeyRefVar
import platform.Security.SecPKCS12Import
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPrivate
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeRSA
import platform.Security.kSecImportExportPassphrase
import platform.Security.kSecImportItemCertChain
import platform.Security.kSecImportItemIdentity
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
import platform.posix.memcpy

/**
 * iOS: `SecPKCS12Import` (do Keychainu nezapisuje; docs/31 kap. 4.3). Klíč zůstane jako `SecKeyRef` v paměti
 * ([IosKlic]); trvalé uložení = [KlicoveUloziste]. Heslo musí projít jako `CFString` (nelze vynulovat – přijaté
 * zbytkové riziko „String z UI“, docs/31 kap. 9). Chyby: −25293/−25264 → [ChybaP12.HESLO_NEBO_SOUBOR],
 * −26275 → [ChybaP12.POSKOZENY].
 */
actual object P12Import {

    actual fun nacti(p12: ByteArray, heslo: CharArray): VysledekNacteni = try {
        if (p12.size > MAX_P12_B) {
            VysledekNacteni.Chyba(ChybaP12.PRILIS_VELKY, null, "velikost")
        } else {
            nactiIos(p12, heslo)
        }
    } finally {
        heslo.fill('\u0000')
    }

    private fun nactiIos(p12: ByteArray, heslo: CharArray): VysledekNacteni = CfObor().use { cf ->
        memScoped {
            val volby = cf.slovnik()
            volby.nastav(kSecImportExportPassphrase, cf.textZeZnaku(heslo))
            val polozky = alloc<CFArrayRefVar>()
            val status = SecPKCS12Import(cf.data(p12), volby, polozky.ptr)
            val pole = cf.drz(polozky.value)
            when {
                status == OsStatus.AUTENTIZACE || status == OsStatus.PKCS12_OVERENI ->
                    chyba(ChybaP12.HESLO_NEBO_SOUBOR, status)

                status == OsStatus.DEKODOVANI -> chyba(ChybaP12.POSKOZENY, status)

                status != OsStatus.USPECH -> chyba(ChybaP12.PLATFORMA, status)

                pole == null || CFArrayGetCount(pole) == 0L ->
                    VysledekNacteni.Chyba(ChybaP12.BEZ_KLICE, null, "bezIdentity")

                CFArrayGetCount(pole) > 1L -> VysledekNacteni.Chyba(ChybaP12.VICE_KLICU, null, "viceIdentit")

                else -> rozloz(cf, CFArrayGetValueAtIndex(pole, 0)?.reinterpret())
            }
        }
    }

    private fun chyba(druh: ChybaP12, status: Int) = VysledekNacteni.Chyba(druh, status.toLong(), "SecPKCS12Import")

    private fun rozloz(cf: CfObor, polozka: CFDictionaryRef?): VysledekNacteni = memScoped {
        val identita: SecIdentityRef = CFDictionaryGetValue(polozka, kSecImportItemIdentity)?.reinterpret()
            ?: return VysledekNacteni.Chyba(ChybaP12.BEZ_KLICE, null, "bezIdentity")
        val certVar = alloc<SecCertificateRefVar>()
        val leafStatus = SecIdentityCopyCertificate(identita, certVar.ptr)
        val leafRef = cf.drz(certVar.value)
        val leaf = leafRef?.takeIf { leafStatus == OsStatus.USPECH }?.let { derCertifikatu(it) }
            ?: return VysledekNacteni.Chyba(ChybaP12.BEZ_CERTIFIKATU, leafStatus.toLong(), "SecIdentityCopyCertificate")

        // kSecImportItemCertChain obvykle obsahuje i leaf → ostatniBezLeaf ho vyřadí
        val retez: CFArrayRef? = CFDictionaryGetValue(polozka, kSecImportItemCertChain)?.reinterpret()
        val vsechny = ArrayList<ByteArray>()
        if (retez != null) {
            for (i in 0 until CFArrayGetCount(retez)) {
                val c: SecCertificateRef? = CFArrayGetValueAtIndex(retez, i)?.reinterpret()
                c?.let { derCertifikatu(it) }?.let { vsechny += it }
            }
        }

        val klicVar = alloc<SecKeyRefVar>()
        val klicStatus = SecIdentityCopyPrivateKey(identita, klicVar.ptr)
        val klic = klicVar.value
        if (klicStatus != OsStatus.USPECH || klic == null) {
            klic?.let { CFRelease(it) }
            return VysledekNacteni.Chyba(ChybaP12.BEZ_KLICE, klicStatus.toLong(), "SecIdentityCopyPrivateKey")
        }
        VysledekNacteni.Ok(NactenyP12(IosKlic(klic), leaf, ostatniBezLeaf(leaf, vsechny)))
    }

    private fun derCertifikatu(c: SecCertificateRef): ByteArray? {
        val d: CFDataRef = SecCertificateCopyData(c) ?: return null
        return try {
            bajty(d)
        } finally {
            CFRelease(d)
        }
    }
}

/** Privátní klíč z `.p12` v paměti (`SecKeyRef`, +1); [zahod] ho uvolní. */
internal class IosKlic(klic: SecKeyRef) : KlicVPameti {

    private var refPole: SecKeyRef? = klic

    /** `SecKeyRef` pro zápis do Keychainu (jen pod zámkem klíčů); null po [zahod]. */
    val ref: SecKeyRef? get() = refPole

    /** iOS: `SecKeyCopyPublicKey` dá vždy (n, e); [leaf] se nepoužije. */
    override fun verejnyRsa(leaf: X509Udaje): RsaVerejny? {
        val pub = refPole?.takeIf { jeRsaPrivatni(it) }?.let { SecKeyCopyPublicKey(it) } ?: return null
        return try {
            verejnyKlic(pub)?.let { RsaVerejny.zPkcs1(it) }
        } finally {
            CFRelease(pub)
        }
    }

    override fun podepis(data: ByteArray): ByteArray =
        podepisSecKey(refPole ?: throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "zahozeny"), data)

    override fun zahod() {
        refPole?.let { CFRelease(it) }
        refPole = null
    }

    override fun toString(): String = "IosKlic(***)"
}

/** Typ a třída klíče z jeho atributů (RSA, privátní). */
internal fun jeRsaPrivatni(klic: SecKeyRef): Boolean = CfObor().use { cf ->
    val a: CFDictionaryRef = cf.drz(SecKeyCopyAttributes(klic)) ?: return false
    val typ = CFDictionaryGetValue(a, kSecAttrKeyType)
    val trida = CFDictionaryGetValue(a, kSecAttrKeyClass)
    cfRovno(typ, kSecAttrKeyTypeRSA) && cfRovno(trida, kSecAttrKeyClassPrivate)
}

/** SHA256withRSA PKCS#1 v1.5 (`SecKeyCreateSignature`); chyba → [EetPodpisException] podle OSStatus. */
internal fun podepisSecKey(klic: SecKeyRef, data: ByteArray): ByteArray = memScoped {
    val err = alloc<CFErrorRefVar>()

    @Suppress("UNCHECKED_CAST")
    val dataRef = CFBridgingRetain(data.toNSData()) as CFDataRef?
    val podpis = SecKeyCreateSignature(klic, kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256, dataRef, err.ptr)
    dataRef?.let { CFRelease(it) }
    if (podpis == null) {
        val e = err.value?.let { CFBridgingRelease(it) } as? NSError
        throw chybaPodpisuIos(e, "SecKeyCreateSignature")
    }
    try {
        bajty(podpis)
    } finally {
        CFRelease(podpis)
    }
}

internal fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
}

internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val out = ByteArray(size)
    out.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return out
}
