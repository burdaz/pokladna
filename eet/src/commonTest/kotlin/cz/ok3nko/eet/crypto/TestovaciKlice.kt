package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.certifikat.CertDer
import cz.ok3nko.eet.certifikat.Der
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.MAX_DER_CERTIFIKATU_B
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.certifikat.VysledekDer
import kotlin.random.Random
import kotlin.test.fail

/**
 * Efemérní klíče platformy pro kontrakt úložiště (docs/31 kap. 8.1): generují se při běhu testu, nic tajného
 * v gitu. JVM/Android JCA `KeyPairGenerator`, iOS `SecKeyCreateRandomKey` (v paměti).
 */
internal expect object TestovaciKlice {
    /** Nový pár RSA 2048 v paměti. */
    fun rsa(): TestovaciPar

    /** Klíč se stejným (n, e) jako [par], ale chybným `d` a CRT parametry – platně nepodepíše (bz d1). */
    fun poskozeny(par: TestovaciPar): KlicVPameti

    /** Klíč jiného typu než RSA (EC P-256). */
    fun ec(): KlicVPameti

    /**
     * Klíč [par] jen jako `RSAPrivateKey` bez veřejného exponentu, s úplným PKCS#8 (jako Conscrypt
     * `OpenSSLRSAPrivateKey` z PKCS12 na Androidu 12); null = platforma takový klíč nemá (iOS).
     */
    fun bezVerejnehoExponentu(par: TestovaciPar): KlicVPameti?
}

/** Efemérní pár: privátní klíč v paměti a veřejná část (n, e) bez úvodních nul. */
internal class TestovaciPar(val klic: KlicVPameti, val modul: ByteArray, val exponent: ByteArray)

/** Syntetický leaf k veřejnému klíči (DerStavitel; fiktivní EIČ, náhodné sériové číslo → jiný otisk). */
internal fun certifikatPro(modul: ByteArray, exponent: ByteArray): ByteArray {
    // INTEGER v minimálním tvaru: bez úvodních nul, s jednou nulou jen před bajtem ≥ 0x80
    fun integer(b: ByteArray): ByteArray {
        val bez = b.dropWhile { it == 0.toByte() }.toByteArray()
        return Der.tlv(0x02, if (bez[0] < 0) byteArrayOf(0) + bez else bez)
    }
    val rsaPub = Der.seq(integer(modul), integer(exponent))
    val spki = Der.seq(Der.alg(Der.OID_RSA), Der.bitString(0, rsaPub))
    val serio = Random.nextBytes(8).also { it[0] = ((it[0].toInt() and 0x3F) or 0x10).toByte() }
    return CertDer(serio = Der.tlv(0x02, serio), subjekt = Der.jmenoCn("CZ9900000001"), spki = spki).der()
}

/** [OverenyCertifikat] k DER (testy `eet` smí interní konstruktor; v produkci jen ze `Shoda` N-4). */
internal fun overeny(prostredi: EetEnvironment, der: ByteArray): OverenyCertifikat {
    val udaje = (DerCteni.certifikat(der, MAX_DER_CERTIFIKATU_B) as? VysledekDer.Ok)?.udaje
        ?: fail("syntetický certifikát nejde přečíst")
    return OverenyCertifikat(prostredi, udaje, AliasKlice.pro(prostredi, udaje.otiskSha256))
}
