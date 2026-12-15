package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.VysledekDer

/**
 * Ověření podpisu SHA256withRSA (PKCS#1 v1.5) veřejným klíčem z certifikátu (docs/31 kap. 4.1, 4.1.1 bz d1).
 * Slouží zkušebnímu podpisu při ukládání klíče a ověření uloženého klíče, ne ověření odpovědi FS.
 */
object OvereniPodpisuRsa {

    /** true jen pro platný podpis; neplatný DER, jiný klíč než RSA nebo chyba platformy → false. */
    fun over(certifikatDer: ByteArray, data: ByteArray, podpis: ByteArray): Boolean {
        val u = (DerCteni.certifikat(certifikatDer, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje
        val pkcs1 = u?.rsaPkcs1
        return u != null && pkcs1 != null && overPlatformou(u.spki, pkcs1, data, podpis)
    }

    private fun overPlatformou(spki: ByteArray, pkcs1: ByteArray, data: ByteArray, podpis: ByteArray): Boolean = try {
        overRsaSha256(spki, pkcs1, data, podpis)
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
        // každá chyba platformního ověření = neplatný podpis (fail-closed)
        false
    }
}

/**
 * Platformní ověření: JVM/Android z [spki] (`X509EncodedKeySpec`), iOS z [pkcs1] (`SecKeyCreateWithData`).
 * Smí házet; [OvereniPodpisuRsa.over] to převede na false.
 */
internal expect fun overRsaSha256(spki: ByteArray, pkcs1: ByteArray, data: ByteArray, podpis: ByteArray): Boolean
