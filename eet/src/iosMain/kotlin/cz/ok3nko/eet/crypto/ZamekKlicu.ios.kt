@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet.crypto

import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFDictionaryRef
import platform.Foundation.NSRecursiveLock
import platform.Security.SecKeyCreateWithData
import platform.Security.SecKeyRef
import platform.Security.SecKeyVerifySignature
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPublic
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeRSA
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA384
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA512

internal actual class ZamekKlicu actual constructor() {
    // review 4b (bz d7): reentrantní jako ReentrantLock na JVM/Androidu (vnořené `s` ve stejném vlákně neuvázne)
    private val zamek = NSRecursiveLock()

    actual fun <T> s(blok: () -> T): T {
        zamek.lock()
        try {
            return blok()
        } finally {
            zamek.unlock()
        }
    }
}

/** Veřejný `SecKey` z `RSAPublicKey` (PKCS#1) v paměti – ne v Keychainu (docs/31 kap. 4.3 bz d3). Vlastní ho [cf]. */
internal fun verejnyZPkcs1(cf: CfObor, pkcs1: ByteArray): SecKeyRef? {
    val a = cf.slovnik()
    a.nastav(kSecAttrKeyType, kSecAttrKeyTypeRSA)
    a.nastav(kSecAttrKeyClass, kSecAttrKeyClassPublic)
    val atributy: CFDictionaryRef = a
    return cf.drz(SecKeyCreateWithData(cf.data(pkcs1), atributy, null))
}

internal actual fun overRsa(
    hash: HashRsa,
    spki: ByteArray,
    pkcs1: ByteArray,
    data: ByteArray,
    podpis: ByteArray,
): Boolean =
    CfObor().use { cf ->
        val pub = verejnyZPkcs1(cf, pkcs1) ?: return false
        SecKeyVerifySignature(
            pub,
            when (hash) {
                HashRsa.SHA256 -> kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
                HashRsa.SHA384 -> kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA384
                HashRsa.SHA512 -> kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA512
            },
            cf.data(data),
            cf.data(podpis),
            null,
        )
    }
