package cz.ok3nko.eet.crypto

import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.RSAPrivateCrtKeySpec

/** JVM a Android (`src/jvmCommonTest`): efemérní klíče přes JCA `KeyPairGenerator` (v paměti, ne AKS). */
internal actual object TestovaciKlice {

    actual fun rsa(): TestovaciPar {
        val par = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val k = par.private as RSAPrivateCrtKey
        return TestovaciPar(JcaKlic(k), k.modulus.toByteArray(), k.publicExponent.toByteArray())
    }

    actual fun poskozeny(par: TestovaciPar): KlicVPameti {
        val k = (par.klic as JcaKlic).privatni as RSAPrivateCrtKey
        val spec = RSAPrivateCrtKeySpec(
            k.modulus,
            k.publicExponent,
            k.privateExponent.add(BigInteger.valueOf(2)),
            k.primeP,
            k.primeQ,
            k.primeExponentP.add(BigInteger.ONE),
            k.primeExponentQ.add(BigInteger.ONE),
            k.crtCoefficient,
        )
        return JcaKlic(KeyFactory.getInstance("RSA").generatePrivate(spec))
    }

    actual fun ec(): KlicVPameti =
        JcaKlic(KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair().private)
}
