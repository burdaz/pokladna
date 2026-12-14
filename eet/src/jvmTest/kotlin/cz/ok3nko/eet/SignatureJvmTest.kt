package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetXml
import java.io.ByteArrayInputStream
import java.io.File
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Podpisové testy na JVM:
 *  - SignatureValue ze vzorů FS musí sedět na náš kanonický SignedInfo (ověření veřejným klíčem ze vzoru),
 *  - podpis testovacím .p12 musí být bajtově shodný se vzorem (RSA PKCS#1 v1.5 je deterministický).
 *    .p12 nejsou v gitu (docs/zdroje/ je v .gitignore); cestu předává Gradle v EET_P12_DIR,
 *    bez adresáře Gradle tento test vynechá (viz eet/build.gradle.kts).
 */
class SignatureJvmTest {

    @Test
    fun podpisVzoruSediNaNasSignedInfo() {
        FsVzory.ALL.forEach { v ->
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(
                    ByteArrayInputStream(Base64.getDecoder().decode(v.certificateBase64)),
                ) as X509Certificate
            val ok = Signature.getInstance("SHA256withRSA").run {
                initVerify(cert.publicKey)
                update(EetXml.signedInfo(v.bodyId, v.digestValue).encodeToByteArray())
                verify(Base64.getDecoder().decode(v.signatureValue))
            }
            assertTrue(ok, "SignatureValue vzoru ${v.eic} neověřuje náš SignedInfo")
        }
    }

    @Test
    fun podpisTestovacimP12JeShodnySeVzorem() {
        val dir = File(PodpisTestovacimP12.adresar(System.getenv(PodpisTestovacimP12.P12_DIR_ENV)))
        val password = readFile(File(dir, PodpisTestovacimP12.PASSWORD_FILE)).decodeToString().trim()
        PodpisTestovacimP12.overVsechnyVzory { v ->
            P12Loader.load(readFile(File(dir, PodpisTestovacimP12.p12FileName(v.eic))), password)
        }
        println("OVĚŘENO: JVM PKCS12 + SHA256withRSA, ${FsVzory.ALL.size} vzory FS bajtově shodné")
    }

    /** Chybějící soubor = selhání, ne přeskočení. */
    private fun readFile(file: File): ByteArray {
        if (!file.isFile) fail("Chybí soubor $file")
        return file.readBytes()
    }
}
