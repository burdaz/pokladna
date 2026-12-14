package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.PodpisTestovacimP12
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.odesilani.Pripravky.dataEl
import cz.ok3nko.eet.odesilani.Pripravky.dataVObalce
import cz.ok3nko.eet.odesilani.Pripravky.hlavicka
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Test 6.1/8: příprava s testovacím `.p12` (přes Gradle, `EET_P12_DIR`; bez `docs/zdroje` se vynechá filtrem
 * `*podpisTestovacimP12*`). Obálku zapíše do `build/eet-verify/obalka.xml` pro
 * `tools/eet-verify/verify_envelope.py` (nezávislé ověření c14n, digestu a podpisu přes lxml).
 */
class EetPripravaJvmTest {

    @Test
    fun podpisTestovacimP12PripravaOverenaVerejnymKlicem() {
        val dir = File(PodpisTestovacimP12.adresar(System.getenv(PodpisTestovacimP12.P12_DIR_ENV)))
        val heslo = File(dir, PodpisTestovacimP12.PASSWORD_FILE).also {
            if (!it.isFile) fail("Chybí $it")
        }.readText().trim()
        val p12 = File(dir, PodpisTestovacimP12.p12FileName("CZ00000019")).also { if (!it.isFile) fail("Chybí $it") }
        val signer = P12Loader.load(p12.readBytes(), heslo).signer

        val z = assertIs<Priprava.Ok>(EetPriprava.priprav(EetEnvironment.PLAYGROUND, signer, hlavicka(), dataEl)).zprava
        val xml = z.bytes.decodeToString()
        assertEquals(dataEl, dataVObalce(xml))

        // Body a SignedInfo jsou v obálce přímo v kanonickém tvaru (EetXml) → podepsané bajty = podřetězce.
        val body = xml.substring(
            xml.indexOf("<soapenv:Body "),
            xml.indexOf("</soapenv:Body>") + "</soapenv:Body>".length,
        )
        val signedInfo = xml.substring(
            xml.indexOf("<ds:SignedInfo "),
            xml.indexOf("</ds:SignedInfo>") + "</ds:SignedInfo>".length,
        )
        val digest = xml.substringAfter("<ds:DigestValue>").substringBefore("</ds:DigestValue>")
        assertEquals(
            Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(body.toByteArray())),
            digest,
        )
        val certB64 = xml.substringAfter(
            "ValueType=\"http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-x509-token-profile-1.0#X509v3\" wsu:Id=\"",
        )
            .substringAfter("\">").substringBefore("</wsse:BinarySecurityToken>")
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(Base64.getDecoder().decode(certB64))) as X509Certificate
        val sig = Base64.getDecoder().decode(
            xml.substringAfter("<ds:SignatureValue>").substringBefore("</ds:SignatureValue>"),
        )
        val ok = Signature.getInstance("SHA256withRSA").run {
            initVerify(cert.publicKey)
            update(signedInfo.toByteArray())
            verify(sig)
        }
        assertTrue(ok, "podpis SignedInfo neověřen veřejným klíčem certifikátu")

        val vystup = File("build/eet-verify/obalka.xml")
        vystup.parentFile.mkdirs()
        vystup.writeBytes(z.bytes)
        println("OVĚŘENO: příprava s .p12 (podpis i digest); obálka pro verify_envelope.py: ${vystup.absolutePath}")
    }
}
