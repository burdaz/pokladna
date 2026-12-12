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

/**
 * Podpisové testy na JVM:
 *  - SignatureValue ze vzorů FS musí sedět na náš kanonický SignedInfo (ověření veřejným klíčem ze vzoru),
 *  - podpis testovacím .p12 musí být bajtově shodný se vzorem (RSA PKCS#1 v1.5 je deterministický).
 *    .p12 nejsou v gitu (docs/zdroje/ je v .gitignore) – bez nich se tato část přeskočí.
 */
class SignatureJvmTest {

    private val p12Dir = File("../docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1")

    @Test
    fun podpisVzoruSediNaNasSignedInfo() {
        FsVzory.ALL.forEach { v ->
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(Base64.getDecoder().decode(v.certificateBase64))) as X509Certificate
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
        val pwFile = File(p12Dir, PodpisTestovacimP12.PASSWORD_FILE)
        if (!pwFile.exists()) {
            println("PŘESKOČENO: chybí $p12Dir (docs/zdroje není v gitu)")
            return
        }
        val password = pwFile.readText().trim()
        PodpisTestovacimP12.overVsechnyVzory { v ->
            P12Loader.load(File(p12Dir, PodpisTestovacimP12.p12FileName(v.eic)).readBytes(), password)
        }
    }
}
