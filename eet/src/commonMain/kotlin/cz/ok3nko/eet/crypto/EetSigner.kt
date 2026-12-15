package cz.ok3nko.eet.crypto

/**
 * Podepisování kanonického `<ds:SignedInfo>` algoritmem RSA-SHA256 (PKCS#1 v1.5).
 *
 * Implementace:
 *  - [KlicoveUloziste.podepisovac]: uložený klíč (Android AndroidKeyStore, iOS Keychain, JVM procesní mapa),
 *  - [P12Loader]: klíč z `.p12` v paměti (testy, diagnostika).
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

/** Výsledek [P12Loader.load] (testy a diagnostika). */
class LoadedCertificate internal constructor(
    val signer: EetSigner,
    /** Čitelný popis subjektu (`JmenoX500.zobrazeni()`, typicky obsahuje EIČ – nelogovat). */
    val subject: String,
    /** EIČ z CN certifikátu (parser DER), pokud CN je EIČ. */
    val eic: String?,
    /** Konec platnosti jako text (`2027-05-14T…+02:00`), pokud se certifikát podařilo přečíst. */
    val notAfter: String?,
    /** Kde je klíč (pro diagnostiku). */
    val storage: String,
    /** Konec platnosti, s od epochy UTC (parser DER); null, když certifikát nejde přečíst. */
    val platnyDo: Long? = null,
)
