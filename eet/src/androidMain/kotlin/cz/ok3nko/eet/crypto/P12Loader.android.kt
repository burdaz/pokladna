package cz.ok3nko.eet.crypto

import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import java.io.ByteArrayInputStream
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.X509Certificate

/**
 * Android: .p12 se otevře systémovým PKCS12 KeyStore a klíč se přesune do AndroidKeyStore
 * (nevyexportovatelný, pokud možno v hardwaru). Soubor ani heslo se neukládají.
 *
 * SPIKE: ověřujeme, že Android 12+ otevře legacy PKCS#12 od CA EET (RC2-40 + 3DES).
 * Pokud ne, chyba se zobrazí v diagnostice a řešením bude vlastní parser / Bouncy Castle.
 */
actual object P12Loader {

    const val KEY_ALIAS = "eet-pokladni-certifikat"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    actual fun load(p12: ByteArray, password: String): LoadedCertificate {
        val pw = password.toCharArray()
        val pkcs12 = try {
            KeyStore.getInstance("PKCS12").apply { load(ByteArrayInputStream(p12), pw) }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // KeyStore.load hází různé typy (IOException, NoSuchAlgorithmException…); každá = nečitelný .p12
            throw IllegalStateException(
                "Android neotevřel .p12 (legacy RC2/3DES?): ${e::class.simpleName}: ${e.message}",
                e,
            )
        }
        val alias = pkcs12.aliases().toList().firstOrNull { pkcs12.isKeyEntry(it) }
            ?: error("PKCS#12 neobsahuje privátní klíč")
        val key = pkcs12.getKey(alias, pw) as PrivateKey
        val chain = pkcs12.getCertificateChain(alias)
        val cert = chain.first() as X509Certificate

        val aks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        aks.setEntry(
            KEY_ALIAS,
            KeyStore.PrivateKeyEntry(key, chain),
            KeyProtection.Builder(KeyProperties.PURPOSE_SIGN)
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .build(),
        )

        val storedKey = aks.getKey(KEY_ALIAS, null) as PrivateKey

        @Suppress("DEPRECATION")
        val hardware = runCatching {
            KeyFactory.getInstance(storedKey.algorithm, ANDROID_KEYSTORE)
                .getKeySpec(storedKey, KeyInfo::class.java).isInsideSecureHardware
        }.getOrNull()

        val signer = object : EetSigner {
            override val certificateDer: ByteArray = cert.encoded

            // Chyby jen jako EetPodpisException (docs/20 kap. 3.3); klasifikace v PodpisChyby.android.kt.
            override fun sign(data: ByteArray): ByteArray {
                val klic = try {
                    aks.getKey(KEY_ALIAS, null)
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    // každá chyba Keystore → EetPodpisException, druh určí chybaPodpisuAndroid
                    throw chybaPodpisuAndroid(e)
                } ?: throw chybaKlicNenalezenAndroid()
                val k = klic as? PrivateKey
                    ?: throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, klic::class.simpleName ?: "Key")
                return try {
                    Signature.getInstance("SHA256withRSA").run {
                        initSign(k)
                        update(data)
                        sign()
                    }
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    // každá chyba Signature → EetPodpisException, druh určí chybaPodpisuAndroid
                    throw chybaPodpisuAndroid(e)
                }
            }
        }
        val subject = cert.subjectX500Principal.name
        val storage = "AndroidKeyStore, hardware: " + when (hardware) {
            true -> "ano"
            false -> "ne"
            null -> "nezjištěno"
        }
        return LoadedCertificate(signer, subject, eicFromSubject(subject), cert.notAfter.toString(), storage)
    }
}
