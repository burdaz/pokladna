package cz.ok3nko.eet.crypto

/**
 * Podepisování kanonického `<ds:SignedInfo>` algoritmem RSA-SHA256 (PKCS#1 v1.5).
 *
 * Implementace:
 *  - Android: klíč v AndroidKeyStore (nevyexportovatelný),
 *  - iOS: SecKey z Security.framework (import přes SecPKCS12Import),
 *  - JVM: klíč z PKCS#12 v paměti (testy, nástroje).
 */
interface EetSigner {
    /** X.509 certifikát v DER pro `wsse:BinarySecurityToken`. */
    val certificateDer: ByteArray

    /**
     * Podpis dat (zprávu si hashuje implementace: SHA256withRSA). BLOKUJÍCÍ (AndroidKeyStore = IPC).
     * Vyhazuje jen [EetPodpisException] (docs/20 kap. 2); jinou výjimku převede `ChranenySigner` na `PODPIS`.
     */
    @Throws(EetPodpisException::class)
    fun sign(data: ByteArray): ByteArray
}

/** Výsledek importu pokladního certifikátu. */
class LoadedCertificate internal constructor(
    val signer: EetSigner,
    /** Čitelný popis subjektu (typicky obsahuje EIČ). */
    val subject: String,
    /** EIČ z CN certifikátu, pokud se podařilo zjistit. */
    val eic: String?,
    /** Konec platnosti (text), pokud je platforma umí snadno zjistit. */
    val notAfter: String?,
    /** Kde je klíč uložen (pro diagnostiku). */
    val storage: String,
)

/**
 * Načtení pokladního certifikátu z `.p12` (CA EET vydává legacy PKCS#12: RC2-40 + 3DES).
 * Vyhazuje výjimku s popisem, pokud platforma soubor neotevře.
 */
expect object P12Loader {
    fun load(p12: ByteArray, password: String): LoadedCertificate
}

/**
 * EIČ z textu subjektu: první samostatný token `CZ` + 8–10 číslic ASCII. Token nesmí pokračovat další
 * číslicí ani začínat uprostřed slova – `CZ12345678901` (11 číslic) se nezkrátí na 10 (dříve `\d` + `find`).
 */
internal fun eicFromSubject(subject: String): String? =
    Regex("CZ[0-9]+").findAll(subject).firstOrNull { m ->
        val pred = m.range.first - 1
        m.value.length in 10..12 && (pred < 0 || !subject[pred].isLetterOrDigit())
    }?.value
