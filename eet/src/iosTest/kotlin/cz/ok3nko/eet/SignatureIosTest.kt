@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.crypto.toByteArray
import cz.ok3nko.eet.crypto.toNSData
import cz.ok3nko.eet.vzory.FsVzor
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetXml
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFErrorRefVar
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.Security.SecCertificateCopyKey
import platform.Security.SecCertificateCreateWithData
import platform.Security.SecCertificateRef
import platform.Security.SecKeyRef
import platform.Security.SecKeyVerifySignature
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
import platform.posix.getenv
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Podpisové testy na iOS (simulátor) – obdoba [SignatureJvmTest] přes Security.framework:
 *  - SignatureValue ze vzorů FS musí sedět na náš kanonický SignedInfo
 *    (SecKeyVerifySignature, veřejný klíč ze vzoru),
 *  - S2/S3: import testovacích `.p12` přes SecPKCS12Import ([P12Loader]) a bajtová shoda podpisu se vzory FS.
 *
 * Adresář s `.p12` předává Gradle v proměnné [PodpisTestovacimP12.P12_DIR_ENV] (jen když existuje);
 * bez adresáře Gradle test s `.p12` vynechá (viz eet/build.gradle.kts). Chybějící soubor = selhání.
 */
class SignatureIosTest {

    @Test
    fun podpisVzoruSediNaNasSignedInfo() {
        FsVzory.ALL.forEach { v ->
            assertTrue(overPodpisVzoru(v), "SignatureValue vzoru ${v.eic} neověřuje náš SignedInfo")
        }
    }

    @Test
    fun podpisTestovacimP12JeShodnySeVzorem() {
        val dir = PodpisTestovacimP12.adresar(getenv(PodpisTestovacimP12.P12_DIR_ENV)?.toKString())
        val password = readFile("$dir/${PodpisTestovacimP12.PASSWORD_FILE}").decodeToString().trim()
        PodpisTestovacimP12.overVsechnyVzory { v ->
            P12Loader.load(readFile("$dir/${PodpisTestovacimP12.p12FileName(v.eic)}"), password)
        }
        println("OVĚŘENO: SecPKCS12Import + SecKeyCreateSignature, ${FsVzory.ALL.size} vzory FS bajtově shodné")
    }

    private fun overPodpisVzoru(v: FsVzor): Boolean = memScoped {
        var certData: CFDataRef? = null
        var signedData: CFDataRef? = null
        var signature: CFDataRef? = null
        var cert: SecCertificateRef? = null
        var key: SecKeyRef? = null
        val err = alloc<CFErrorRefVar>()
        try {
            certData = cfData(Base64.decode(v.certificateBase64))
            signedData = cfData(EetXml.signedInfo(v.bodyId, v.digestValue).encodeToByteArray())
            signature = cfData(Base64.decode(v.signatureValue))
            cert = SecCertificateCreateWithData(null, certData)
                ?: fail("${v.eic}: certifikát vzoru nejde načíst")
            key = SecCertificateCopyKey(cert)
                ?: fail("${v.eic}: z certifikátu vzoru nejde získat veřejný klíč")
            SecKeyVerifySignature(
                key,
                kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256,
                signedData,
                signature,
                err.ptr,
            )
        } finally {
            listOfNotNull<CFTypeRef>(certData, signedData, signature, cert, key, err.value).forEach { CFRelease(it) }
        }
    }

    /** Soubor hostitele (simulátor vidí absolutní cesty Macu). Chybějící soubor = selhání, ne přeskočení. */
    private fun readFile(path: String): ByteArray =
        NSData.dataWithContentsOfFile(path)?.toByteArray() ?: fail("Chybí nebo nejde přečíst soubor $path")

    @Suppress("UNCHECKED_CAST")
    private fun cfData(bytes: ByteArray): CFDataRef = CFBridgingRetain(bytes.toNSData()) as CFDataRef
}
