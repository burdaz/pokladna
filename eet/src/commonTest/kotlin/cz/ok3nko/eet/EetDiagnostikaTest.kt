package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.vzory.EetDiagnostika
import cz.ok3nko.eet.vzory.FsVzory
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Úzké veřejné API golden testu (docs/20 v2.3, bezpecak N1a). Shodu s pravým podpisem ověřuje
 * `PodpisTestovacimP12` (JVM, iOS) s testovacími `.p12`.
 */
class EetDiagnostikaTest {

    private class Signer(private val podpis: ByteArray, cert: String) : EetSigner {
        override val certificateDer: ByteArray = Base64.decode(cert)
        override fun sign(data: ByteArray): ByteArray = podpis
    }

    @Test
    fun neznameEicVratiNull() {
        val v = FsVzory.CZ00000019
        val s = Signer(ByteArray(256), v.certificateBase64)
        assertNull(EetDiagnostika.goldenTest(s, "CZ1234567890"))
        assertNull(EetDiagnostika.goldenTest(s, null))
    }

    @Test
    fun spatnyPodpisJeNeshoda() {
        val v = FsVzory.CZ00000019
        val r = assertNotNull(EetDiagnostika.goldenTest(Signer(ByteArray(256), v.certificateBase64), v.eic))
        assertTrue(r.digestOk, "digest nezávisí na klíči")
        assertFalse(r.podpisOk)
        assertFalse(r.shoda)
    }

    @Test
    fun podpisVzoruJeShoda() {
        // Signer vrátí přesně SignatureValue vzoru → shoda (ověřuje porovnání, ne kryptografii).
        FsVzory.ALL.forEach { v ->
            val r = assertNotNull(EetDiagnostika.goldenTest(Signer(Base64.decode(v.signatureValue), v.certificateBase64), v.eic))
            assertTrue(r.shoda, "${v.eic}: $r")
        }
    }
}
