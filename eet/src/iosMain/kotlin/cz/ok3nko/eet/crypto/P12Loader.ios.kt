@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet.crypto

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFArrayGetCount
import platform.CoreFoundation.CFArrayGetValueAtIndex
import platform.CoreFoundation.CFArrayRefVar
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFErrorRefVar
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import platform.Security.SecCertificateCopyData
import platform.Security.SecCertificateCopySubjectSummary
import platform.Security.SecCertificateRefVar
import platform.Security.SecIdentityCopyCertificate
import platform.Security.SecIdentityCopyPrivateKey
import platform.Security.SecIdentityRef
import platform.Security.SecKeyCreateSignature
import platform.Security.SecKeyRef
import platform.Security.SecKeyRefVar
import platform.Security.SecPKCS12Import
import platform.Security.errSecSuccess
import platform.Security.kSecImportExportPassphrase
import platform.Security.kSecImportItemIdentity
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
import platform.posix.memcpy

/**
 * iOS: import .p12 přes SecPKCS12Import a podpis přes SecKeyCreateSignature
 * (RSA PKCS#1 v1.5 SHA-256). Secure Enclave RSA neumí – klíč je softwarový.
 *
 * SPIKE: klíč drží jen v paměti po dobu běhu aplikace. Trvalé uložení do Keychain
 * (kSecAttrAccessibleWhenUnlockedThisDeviceOnly) je další krok po ověření importu a podpisu.
 *
 * Pozn.: kód zatím nebyl zkompilován – Kotlin/Native interop se Security.framework
 * je nutné ověřit v Xcode/Gradle na Macu.
 */
actual object P12Loader {

    actual fun load(p12: ByteArray, password: String): LoadedCertificate = memScoped {
        val options =
            CFDictionaryCreateMutable(null, 1, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        val passRef = CFBridgingRetain(password)
        CFDictionaryAddValue(options, kSecImportExportPassphrase, passRef)

        @Suppress("UNCHECKED_CAST")
        val dataRef = CFBridgingRetain(p12.toNSData()) as CFDataRef?
        val items = alloc<CFArrayRefVar>()
        val status = SecPKCS12Import(dataRef, options, items.ptr)
        passRef?.let { CFRelease(it) }
        dataRef?.let { CFRelease(it) }
        options?.let { CFRelease(it) }
        check(status == errSecSuccess) {
            "SecPKCS12Import selhal, OSStatus=$status (-25264 = MAC/heslo, -26275 = formát)"
        }

        val array = items.value ?: error("SecPKCS12Import nevrátil položky")
        check(CFArrayGetCount(array) > 0) { "PKCS#12 neobsahuje identitu" }

        @Suppress("UNCHECKED_CAST")
        val dict = CFArrayGetValueAtIndex(array, 0) as CFDictionaryRef?

        @Suppress("UNCHECKED_CAST")
        val identity = CFDictionaryGetValue(dict, kSecImportItemIdentity) as SecIdentityRef?
            ?: error("PKCS#12 neobsahuje identitu (klíč + certifikát)")

        val keyVar = alloc<SecKeyRefVar>()
        check(SecIdentityCopyPrivateKey(identity, keyVar.ptr) == errSecSuccess) { "Nelze získat privátní klíč" }
        val key: SecKeyRef = keyVar.value ?: error("Privátní klíč je null")

        val certVar = alloc<SecCertificateRefVar>()
        check(SecIdentityCopyCertificate(identity, certVar.ptr) == errSecSuccess) { "Nelze získat certifikát" }
        val cert = certVar.value ?: error("Certifikát je null")

        val certDer = (CFBridgingRelease(SecCertificateCopyData(cert)) as NSData).toByteArray()
        val subject = (CFBridgingRelease(SecCertificateCopySubjectSummary(cert)) as? String).orEmpty()

        LoadedCertificate(
            signer = IosKeySigner(key, certDer),
            subject = subject,
            eic = eicFromSubject(subject),
            notAfter = null,
            storage = "iOS Security.framework (paměť, spike)",
        )
    }
}

private class IosKeySigner(private val key: SecKeyRef, override val certificateDer: ByteArray) : EetSigner {
    // Chyby jen jako EetPodpisException (docs/20 kap. 3.3); klasifikace v PodpisChyby.ios.kt.
    override fun sign(data: ByteArray): ByteArray = try {
        podepis(data)
    } catch (e: EetPodpisException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // jiná výjimka z podepis() než EetPodpisException → PODPIS (docs/20 kap. 3.3)
        throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, PuvodChyby.z(e))
    }

    private fun podepis(data: ByteArray): ByteArray = memScoped {
        val errVar = alloc<CFErrorRefVar>()

        @Suppress("UNCHECKED_CAST")
        val dataRef = CFBridgingRetain(data.toNSData()) as CFDataRef?
        val signature =
            SecKeyCreateSignature(key, kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256, dataRef, errVar.ptr)
        dataRef?.let { CFRelease(it) }
        if (signature == null) {
            val err = errVar.value?.let { CFBridgingRelease(it) } as? NSError
            throw chybaPodpisuIos(err, "SecKeyCreateSignature")
        }
        (CFBridgingRelease(signature) as NSData).toByteArray()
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
