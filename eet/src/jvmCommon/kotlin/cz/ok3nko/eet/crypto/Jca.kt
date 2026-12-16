package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.X509Udaje
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPrivateCrtKey
import java.security.interfaces.RSAPrivateKey
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.locks.ReentrantLock
import javax.security.auth.DestroyFailedException
import kotlin.concurrent.withLock

/** Privátní klíč z `.p12` v paměti (JCA). Na Androidu zůstane v haldě do GC (docs/31 kap. 4.2, přijato). */
internal class JcaKlic(klic: PrivateKey) : KlicVPameti {

    @Volatile
    private var klicPole: PrivateKey? = klic

    /** Pro zápis do úložiště (Android `setEntry`, JVM kopie); null po [zahod]. */
    val privatni: PrivateKey? get() = klicPole

    /**
     * CRT klíč: (n, e) z klíče. Jen `RSAPrivateKey` (Android 12: Conscrypt `OpenSSLRSAPrivateKey` z PKCS12, ani
     * `KeyFactory` ho na CRT nepřevede) nebo CRT bez e (pojistka pro jiné poskytovatele): n z klíče, e z [leaf].
     * Pár ověří zkušební podpis (KlicoveUloziste).
     */
    override fun verejnyRsa(leaf: X509Udaje): RsaVerejny? {
        val k = klicPole as? RSAPrivateKey ?: return null
        val n = k.modulus.toByteArray()
        val crt = (k as? RSAPrivateCrtKey)?.publicExponent?.let { RsaVerejny.z(n, it.toByteArray()) }
        return crt ?: leaf.rsaExponent?.let { RsaVerejny.z(n, it) }
    }

    override fun podepis(data: ByteArray): ByteArray {
        val k = klicPole ?: throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, "zahozeny")
        return podepisJca(k, data)
    }

    override fun zahod() {
        val k = klicPole
        klicPole = null
        try {
            k?.destroy()
        } catch (@Suppress("SwallowedException") _: DestroyFailedException) {
            // JDK/Android RSA klíče destroy() neumí; klíč zahodí GC (přijato, kap. 4.2)
        }
    }

    override fun toString(): String = "JcaKlic(***)"
}

/** SHA256withRSA klíčem [k]; každá chyba JCA = PODPIS bez message (docs/20 kap. 3.3). */
internal fun podepisJca(k: PrivateKey, data: ByteArray): ByteArray = try {
    Signature.getInstance("SHA256withRSA").run {
        initSign(k)
        update(data)
        sign()
    }
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    // každá chyba JCA = PODPIS (viz KDoc)
    throw EetPodpisException(DruhChybyPodpisu.PODPIS, null, PuvodChyby.z(e))
}

internal actual fun overRsa(
    hash: HashRsa,
    spki: ByteArray,
    pkcs1: ByteArray,
    data: ByteArray,
    podpis: ByteArray,
): Boolean {
    val verejny = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(spki))
    val algoritmus = when (hash) {
        HashRsa.SHA256 -> "SHA256withRSA"
        HashRsa.SHA384 -> "SHA384withRSA"
        HashRsa.SHA512 -> "SHA512withRSA"
    }
    return Signature.getInstance(algoritmus).run {
        initVerify(verejny)
        update(data)
        verify(podpis)
    }
}

internal actual class ZamekKlicu actual constructor() {
    private val zamek = ReentrantLock()

    actual fun <T> s(blok: () -> T): T = zamek.withLock(blok)
}
