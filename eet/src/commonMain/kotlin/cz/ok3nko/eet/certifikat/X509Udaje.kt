package cz.ok3nko.eet.certifikat

/** Bity keyUsage (RFC 5280 kap. 4.2.1.3) v pořadí named bit list. */
enum class KeyUsage {
    DIGITAL_SIGNATURE,
    NON_REPUDIATION,
    KEY_ENCIPHERMENT,
    DATA_ENCIPHERMENT,
    KEY_AGREEMENT,
    KEY_CERT_SIGN,
    CRL_SIGN,
    ENCIPHER_ONLY,
    DECIPHER_ONLY,
}

/** Přečtená pole certifikátu (vnitřní, bez kopií; ne `data class` – `toString`/`copy` by vynesly subjekt a DER). */
@Suppress("LongParameterList") // jeden nosič polí parseru, plní ho jen CteniX509
internal class PoleX509(
    val der: ByteArray,
    val otisk: String,
    val serioveCislo: String,
    val vydavatel: JmenoX500,
    val subjekt: JmenoX500,
    val platnyOd: Long,
    val platnyDo: Long,
    val algoritmusKlice: String,
    val spki: ByteArray,
    val rsa: RsaKlic?,
    val rozsireni: Rozsireni,
    val podpis: PodpisX509,
)

/**
 * Podpis certifikátu vydavatelem (docs/37 kap. 6.2): [tbs] = celý TLV `tbsCertificate` (podepsaná data),
 * [algoritmus] = OID `signatureAlgorithm` (vnější = vnitřní, kontroluje [CteniX509]), [parametry] = tag
 * parametrů (−1 = chybí), [hodnota] = obsah `signatureValue` bez bajtu nevyužitých bitů.
 */
internal class PodpisX509(val tbs: ByteArray, val algoritmus: String, val parametry: Int, val hodnota: ByteArray)

/** Veřejný klíč RSA: modul a exponent bez úvodních nul, `RSAPublicKey` (PKCS#1) celý. */
internal class RsaKlic(val modul: ByteArray, val exponent: ByteArray, val pkcs1: ByteArray) {
    /** Délka modulu v bitech (první bajt modulu je nenulový – bez úvodních nul). */
    val bitu: Int
        get() {
            val prvni = modul[0].toInt() and DerCtecka.BAJT
            return (modul.size - 1) * DerCtecka.BITU_V_BAJTU + (Int.SIZE_BITS - prvni.countLeadingZeroBits())
        }
}

/**
 * Údaje certifikátu z [DerCteni] (docs/31 kap. 2.1). Pole s `ByteArray` vrací vždy KOPII.
 * `toString()` je bez subjektu a EIČ (docs/31 kap. 2.4).
 */
class X509Udaje internal constructor(private val p: PoleX509) {

    /** Celý certifikát v DER (kopie). */
    val der: ByteArray get() = p.der.copyOf()

    /** SHA-256 DER, 64 znaků malé hex (shodně s `certifikat.otisk_sha256`). */
    val otiskSha256: String get() = p.otisk

    /** Sériové číslo, obsah INTEGER jako malá hex. */
    val serioveCislo: String get() = p.serioveCislo
    val vydavatel: JmenoX500 get() = p.vydavatel
    val subjekt: JmenoX500 get() = p.subjekt

    /** notBefore, s od epochy UTC. */
    val platnyOd: Long get() = p.platnyOd

    /** notAfter, s od epochy UTC (vždy > [platnyOd]). */
    val platnyDo: Long get() = p.platnyDo

    /** OID algoritmu veřejného klíče (RSA = [OID_RSA]). */
    val algoritmusKlice: String get() = p.algoritmusKlice

    /** Modul RSA bez úvodních nul (kopie); null u jiného klíče než RSA. */
    val rsaModul: ByteArray? get() = p.rsa?.modul?.copyOf()

    /** Veřejný exponent RSA bez úvodních nul (kopie); null u jiného klíče než RSA. */
    val rsaExponent: ByteArray? get() = p.rsa?.exponent?.copyOf()

    /** `RSAPublicKey` (obsah BIT STRING, PKCS#1) – pro iOS `SecKeyCreateWithData` (kopie). */
    val rsaPkcs1: ByteArray? get() = p.rsa?.pkcs1?.copyOf()

    /** Délka modulu v bitech; null u jiného klíče než RSA. */
    val rsaBitu: Int? get() = p.rsa?.bitu

    /** Celé SubjectPublicKeyInfo v DER (kopie). */
    val spki: ByteArray get() = p.spki.copyOf()

    /** subjectKeyIdentifier (kopie); null, když chybí nebo je prázdný. */
    val ski: ByteArray? get() = p.rozsireni.ski?.copyOf()

    /** authorityKeyIdentifier – jen keyIdentifier `[0]` (kopie); null, když chybí nebo je prázdný. */
    val aki: ByteArray? get() = p.rozsireni.aki?.copyOf()

    // Kolekce jsou nemodifikovatelné kopie: nejdou změnit ani přetypováním na Mutable* (po N-4 se nemění).

    /** OID politik (certificatePolicies); kvalifikátory se nečtou. */
    val politiky: List<String> = NemennySeznam(p.rozsireni.politiky)

    /** keyUsage; null, když rozšíření chybí. */
    val keyUsage: Set<KeyUsage>? = p.rozsireni.keyUsage?.let { NemennaMnozina(it) }

    /** basicConstraints `cA`; null, když rozšíření chybí. */
    val jeCa: Boolean? get() = p.rozsireni.jeCa

    /** OID neznámých kritických rozšíření (posuzuje [KontrolaLeaf]). */
    val kritickaNeznama: List<String> = NemennySeznam(p.rozsireni.kritickaNeznama)

    /**
     * EIČ = CN subjektu, jen když celé odpovídá `CZ[0-9]{8,10}`.
     * **Osobní údaj (může být RČ) – nelogovat**, k zobrazení `subjekt.zobrazeni()`.
     */
    val eic: String? get() = p.subjekt.cn?.takeIf { EIC.matches(it) }

    /** Subjekt a vydavatel jsou bajtově shodné (podpis se neověřuje). */
    val jeSelfSigned: Boolean get() = p.subjekt.derSurove.contentEquals(p.vydavatel.derSurove)

    internal val derSurove: ByteArray get() = p.der
    internal val skiSurove: ByteArray? get() = p.rozsireni.ski
    internal val akiSurove: ByteArray? get() = p.rozsireni.aki
    internal val rsaSurovy: RsaKlic? get() = p.rsa
    internal val spkiSurove: ByteArray get() = p.spki

    /** Podpis certifikátu vydavatelem (bez kopií, jen pro [KontrolaCertifikatuFs]). */
    internal val podpisVydavatele: PodpisX509 get() = p.podpis

    override fun toString(): String = "X509Udaje(otisk=${p.otisk.take(OTISK_VE_VYPISU)}…, platnyDo=${p.platnyDo})"

    companion object {
        /** rsaEncryption. */
        const val OID_RSA = "1.2.840.113549.1.1.1"
        private const val OTISK_VE_VYPISU = 16
        private val EIC = Regex("CZ[0-9]{8,10}")
    }
}
