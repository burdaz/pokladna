package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.VysledekDer

/** Hash podpisu RSA PKCS#1 v1.5 (docs/37 kap. 6.2, 7). PSS se nepodporuje. */
internal enum class HashRsa { SHA256, SHA384, SHA512 }

/**
 * Ověření podpisu RSA PKCS#1 v1.5 (docs/31 kap. 4.1, 4.1.1 bz d1; docs/37 kap. 7).
 * [over] (SHA-256 z DER certifikátu) slouží zkušebnímu podpisu při ukládání klíče, ověření uloženého klíče
 * a podpisu `SignedInfo` odpovědi FS; [overKlicem] s volitelným hashem podpisu certifikátu FS vydavatelem.
 */
object OvereniPodpisuRsa {

    /** SHA256withRSA; true jen pro platný podpis; neplatný DER, jiný klíč než RSA nebo chyba platformy → false. */
    fun over(certifikatDer: ByteArray, data: ByteArray, podpis: ByteArray): Boolean {
        val u = (DerCteni.certifikat(certifikatDer, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje
        val pkcs1 = u?.rsaPkcs1
        return u != null && pkcs1 != null && overKlicem(HashRsa.SHA256, u.spki, pkcs1, data, podpis)
    }

    /** Podpis [hash]withRSA klíčem ([spki], [pkcs1]); každá chyba platformy = false (fail-closed). */
    internal fun overKlicem(hash: HashRsa, spki: ByteArray, pkcs1: ByteArray, data: ByteArray, podpis: ByteArray) =
        try {
            overRsa(hash, spki, pkcs1, data, podpis)
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
            // každá chyba platformního ověření = neplatný podpis (fail-closed)
            false
        }
}

/**
 * Platformní ověření RSA PKCS#1 v1.5 s [hash]: JVM/Android z [spki] (`X509EncodedKeySpec`), iOS z [pkcs1]
 * (`SecKeyCreateWithData`). Smí házet; [OvereniPodpisuRsa.overKlicem] to převede na false.
 */
internal expect fun overRsa(
    hash: HashRsa,
    spki: ByteArray,
    pkcs1: ByteArray,
    data: ByteArray,
    podpis: ByteArray,
): Boolean
