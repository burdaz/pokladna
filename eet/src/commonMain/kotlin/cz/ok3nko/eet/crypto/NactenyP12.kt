package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.X509Udaje

/**
 * API jen pro testy (docs/31 kap. 4.1, op D7): mimo testovací zdrojové sady zakázané (CI pravidlo 7).
 * Úroveň ERROR: bez výslovného `@OptIn` se nepřeloží.
 */
@RequiresOptIn(message = "Jen pro testy (docs/31 kap. 4.1)", level = RequiresOptIn.Level.ERROR)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
annotation class TestovaciApiEet

/**
 * Načtený `.p12` (docs/31 kap. 4.1): pokladní certifikát, ostatní certifikáty a privátní klíč v paměti procesu.
 *
 * - [certifikatDer] a [ostatniDer] vrací vždy kopie; [ostatniDer] je bez leaf a bez duplicit;
 * - klíč je dostupný jen uvnitř `eet` ([KlicoveUloziste.uloz], [P12Loader]); [close] ho zahodí (idempotentní);
 * - `toString()` nic neprozradí (subjekt, EIČ ani DER).
 */
class NactenyP12 internal constructor(
    klic: KlicVPameti?,
    certifikatDer: ByteArray,
    ostatniDer: List<ByteArray>,
    internal val jeTestovaci: Boolean = false,
) : AutoCloseable {

    private val cert: ByteArray = certifikatDer.copyOf()
    private val ostatni: List<ByteArray> = ostatniDer.map { it.copyOf() }

    // Čtení a zahození jen pod procesním zámkem klíčů: close() nesmí uvolnit klíč, se kterým právě pracuje uloz().
    private var klicPole: KlicVPameti? = klic

    /** Pokladní certifikát (leaf) v DER – kopie. */
    val certifikatDer: ByteArray get() = cert.copyOf()

    /** Ostatní certifikáty z `.p12` (SubCA, root) v DER – kopie, bez leaf a bez duplicit. */
    val ostatniDer: List<ByteArray> get() = ostatni.map { it.copyOf() }

    /** Interní pohled bez kopie (porovnání s leaf v [KlicoveUloziste.uloz]). */
    internal val certifikatSurovy: ByteArray get() = cert

    /** Klíč v paměti; null po [close] nebo u [testovaci]. Volat jen pod [ZAMEK_KLICU]. */
    internal val klic: KlicVPameti? get() = klicPole

    /** Zahodí klíč z paměti (idempotentní). Počká na případné rozběhnuté uložení klíče. */
    override fun close() {
        ZAMEK_KLICU.s {
            klicPole?.zahod()
            klicPole = null
        }
    }

    override fun toString(): String = "NactenyP12(***)"

    companion object {
        /** `.p12` bez klíče pro testy `core` (fake `SpravaKlicu`); [KlicoveUloziste.uloz] ho odmítne. */
        @TestovaciApiEet
        fun testovaci(certifikatDer: ByteArray, ostatniDer: List<ByteArray>): NactenyP12 =
            NactenyP12(null, certifikatDer, ostatniDer, jeTestovaci = true)
    }
}

/**
 * Privátní klíč z `.p12` v paměti procesu (platformní: JCA `PrivateKey`, iOS `SecKeyRef`). Nikdy neopustí `eet`.
 */
internal interface KlicVPameti {
    /**
     * Veřejná část (n, e) z privátního klíče; null = klíč není RSA → `Chyba("typKlice-verejny")`. Klíč bez
     * veřejného exponentu (Android 12: Conscrypt `OpenSSLRSAPrivateKey` z PKCS12 není `RSAPrivateCrtKey`) vezme
     * `e` z [leaf]; pár pak potvrdí shoda modulu a zkušební podpis ověřený veřejným klíčem certifikátu.
     */
    fun verejnyRsa(leaf: X509Udaje): RsaVerejny?

    /** SHA256withRSA (PKCS#1 v1.5). Hází jen [EetPodpisException]. */
    fun podepis(data: ByteArray): ByteArray

    /** Uvolní platformní prostředky (idempotentní). */
    fun zahod()
}
