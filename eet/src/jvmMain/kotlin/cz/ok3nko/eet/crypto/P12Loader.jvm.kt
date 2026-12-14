package cz.ok3nko.eet.crypto

import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.X509Certificate

/** JVM: klíč z PKCS#12 v paměti (testy, nástroje). JDK 11+ otevře i legacy RC2-40/3DES. */
actual object P12Loader {
    actual fun load(p12: ByteArray, password: String): LoadedCertificate {
        val pw = password.toCharArray()
        val ks = KeyStore.getInstance("PKCS12")
        ks.load(ByteArrayInputStream(p12), pw)
        val alias = ks.aliases().toList().firstOrNull { ks.isKeyEntry(it) }
            ?: error("PKCS#12 neobsahuje privátní klíč")
        val key = ks.getKey(alias, pw) as PrivateKey
        val cert = ks.getCertificate(alias) as X509Certificate
        val signer = object : EetSigner {
            override val certificateDer: ByteArray = cert.encoded

            // JVM: každá chyba = PODPIS (docs/20 kap. 3.3), bez message a cause.
            override fun sign(data: ByteArray): ByteArray = try {
                Signature.getInstance("SHA256withRSA").run {
                    initSign(key)
                    update(data)
                    sign()
                }
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // každá chyba JCA = PODPIS (viz komentář výše)
                throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, PuvodChyby.z(e))
            }
        }
        val subject = cert.subjectX500Principal.name
        return LoadedCertificate(signer, subject, eicFromSubject(subject), cert.notAfter.toString(), "JVM (paměť)")
    }
}
