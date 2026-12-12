@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetXml
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFErrorRefVar
import platform.CoreFoundation.CFRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Security.SecCertificateCopyKey
import platform.Security.SecCertificateCreateWithData
import platform.Security.SecKeyVerifySignature
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
import platform.posix.getenv
import platform.posix.memcpy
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
 * Adresář s `.p12` předává Gradle v proměnné [PodpisTestovacimP12.P12_DIR_ENV] (jen když existuje,
 * viz eet/build.gradle.kts). Bez ní (CI) se druhý test viditelně přeskočí; je-li nastavená
 * a soubor chybí nebo import selže, test selže.
 */
class SignatureIosTest {

    @Test
    fun podpisVzoruSediNaNasSignedInfo() {
        FsVzory.ALL.forEach { v ->
            val ok = memScoped {
                val certData = cfData(Base64.decode(v.certificateBase64))
                val cert = SecCertificateCreateWithData(null, certData)
                    ?: fail("${v.eic}: certifikát vzoru nejde načíst")
                val key = SecCertificateCopyKey(cert)
                    ?: fail("${v.eic}: z certifikátu vzoru nejde získat veřejný klíč")
                val signedData = cfData(EetXml.signedInfo(v.bodyId, v.digestValue).encodeToByteArray())
                val signature = cfData(Base64.decode(v.signatureValue))
                val err = alloc<CFErrorRefVar>()
                val result = SecKeyVerifySignature(
                    key,
                    kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256,
                    signedData,
                    signature,
                    err.ptr,
                )
                err.value?.let { CFRelease(it) }
                listOf(certData, signedData, signature, cert, key).forEach { CFRelease(it) }
                result
            }
            assertTrue(ok, "SignatureValue vzoru ${v.eic} neověřuje náš SignedInfo")
        }
    }

    @Test
    fun podpisTestovacimP12JeShodnySeVzorem() {
        val dir = getenv(PodpisTestovacimP12.P12_DIR_ENV)?.toKString()
        if (dir.isNullOrEmpty()) {
            println("PŘESKOČENO: není nastavena ${PodpisTestovacimP12.P12_DIR_ENV} (docs/zdroje není v gitu)")
            return
        }
        val password = readFile("$dir/${PodpisTestovacimP12.PASSWORD_FILE}").decodeToString().trim()
        PodpisTestovacimP12.overVsechnyVzory { v ->
            P12Loader.load(readFile("$dir/${PodpisTestovacimP12.p12FileName(v.eic)}"), password)
        }
        println("OVĚŘENO: SecPKCS12Import + SecKeyCreateSignature, ${FsVzory.ALL.size} vzory FS bajtově shodné")
    }

    /** Soubor hostitele (simulátor vidí absolutní cesty Macu). Chybějící soubor = selhání, ne přeskočení. */
    private fun readFile(path: String): ByteArray {
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) fail("Chybí soubor $path")
        val data = NSData.dataWithContentsOfFile(path) ?: fail("Soubor $path nejde přečíst")
        val size = data.length.toInt()
        val out = ByteArray(size)
        if (size > 0) out.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        return out
    }

    @Suppress("UNCHECKED_CAST")
    private fun cfData(bytes: ByteArray): CFDataRef {
        val ns = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        return CFBridgingRetain(ns) as CFDataRef
    }
}
