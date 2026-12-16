package cz.ok3nko.eet.crypto

import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import cz.ok3nko.eet.api.EetEnvironment
import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.interfaces.RSAKey
import java.security.interfaces.RSAPublicKey

/**
 * Android: AndroidKeyStore (docs/31 kap. 4.2). Klíč je neexportovatelný; **bez** `setUnlockedDeviceRequired`,
 * `setUserAuthenticationRequired`, `setIsStrongBoxBacked` a `setUserConfirmationRequired` (podpis musí jít
 * i se zamčeným telefonem; CI pravidlo 1). Shoda klíče: modul z `(getKey(alias) as RSAKey)`, exponent
 * z `getCertificate(alias)`. Chyby přes [chybaPodpisuAndroid] (API 33+ `isTransientFailure`, API 31–32 `PODPIS`).
 * AndroidKeyStore nemá prostředí ani instalaci (smaže se s aplikací): [prostredi] jen filtruje [seznam].
 */
@Suppress("TooManyFunctions") // implementace rozhraní PlatformaKlicu (= metody veřejného API úložiště)
internal object AndroidKlice : PlatformaKlicu {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    /** Alias spiku (`P12Loader` před PR 4b); smaže ho diagnostika ([KlicoveUloziste.smazAliasSpiku]). */
    private const val ALIAS_SPIKU = "eet-pokladni-certifikat"

    private fun aks(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    override fun cti(prostredi: EetEnvironment, alias: String, verejnyPkcs1: ByteArray): CteniKlice = try {
        val ks = aks()
        val k = if (ks.containsAlias(alias)) ks.getKey(alias, null) else null
        when {
            k == null -> CteniKlice.Zadny

            k !is RSAKey -> CteniKlice.Chyba(DruhChybyPodpisu.PODPIS, null, "typKlice")

            else -> {
                val e = (ks.getCertificate(alias)?.publicKey as? RSAPublicKey)?.publicExponent
                val v = e?.let { RsaVerejny.z(k.modulus.toByteArray(), it.toByteArray()) }
                // review 4b (ke d3, docs/31 kap. 4.1): klíč bez certifikátu (n, e nejde ověřit) = KLIC_CHYBI
                if (v == null) {
                    CteniKlice.Chyba(DruhChybyPodpisu.KLIC_CHYBI, null, "bezCertifikatu")
                } else {
                    CteniKlice.Klic(v)
                }
            }
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // každá chyba AndroidKeyStore → druh podle chybaPodpisuAndroid (bez message)
        val x = chybaPodpisuAndroid(e)
        CteniKlice.Chyba(x.druh, x.platformniKod, x.puvod)
    }

    override fun zapis(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = nastav(alias, klic, certifikatDer)

    /** Řízená výměna téhož páru: `setEntry` na tentýž alias nahradí položku atomicky (kap. 4.1.1). */
    override fun vymen(
        prostredi: EetEnvironment,
        alias: String,
        klic: KlicVPameti,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = nastav(alias, klic, certifikatDer)

    private fun nastav(alias: String, klic: KlicVPameti, certifikatDer: ByteArray): ZapisKlice {
        val k: PrivateKey = (klic as? JcaKlic)?.privatni ?: return ZapisKlice.Chyba("typKlice-jca")
        return try {
            val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(certifikatDer))
            aks().setEntry(alias, KeyStore.PrivateKeyEntry(k, arrayOf(cert)), ochrana())
            ZapisKlice.Ok
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // chyba zápisu: přechodná (API 33+) → Nedostupne, jinak Chyba bez message
            val x = chybaPodpisuAndroid(e)
            if (x.druh == DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY) {
                ZapisKlice.Nedostupne(x.platformniKod)
            } else {
                ZapisKlice.Chyba(x.puvod)
            }
        }
    }

    /** Jen podpis SHA-256 PKCS#1; žádné vazby na zámek obrazovky ani autentizaci (kap. 4.2 „zakázáno“). */
    private fun ochrana(): KeyProtection = KeyProtection.Builder(KeyProperties.PURPOSE_SIGN)
        .setDigests(KeyProperties.DIGEST_SHA256)
        .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
        .build()

    override fun dopln(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        certifikatDer: ByteArray,
        instalace: String,
    ): ZapisKlice = ZapisKlice.Ok

    @Suppress("ThrowsCount") // klíč chybí / jiný typ / chyba Keystore – každé s vlastním druhem (docs/20 kap. 3.3)
    override fun podepis(
        prostredi: EetEnvironment,
        alias: String,
        verejnyPkcs1: ByteArray,
        data: ByteArray,
    ): ByteArray {
        val klic = try {
            aks().getKey(alias, null)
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

    override fun smaz(prostredi: EetEnvironment, alias: String): Boolean = smazAlias(alias)

    private fun smazAlias(alias: String): Boolean = try {
        val ks = aks()
        if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        true
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception) {
        // mazání selhalo (Keystore) → false, volající zaloguje bez aliasu
        false
    }

    override fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu = try {
        val ks = aks()
        if (ks.containsAlias(alias) && ks.isKeyEntry(alias)) StavAliasu.Ano else StavAliasu.Ne
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // Keystore nedostupný → Nedostupny s kódem (API 33+)
        StavAliasu.Nedostupny(chybaPodpisuAndroid(e).platformniKod)
    }

    override fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean =
        existuje(prostredi, alias, null) == StavAliasu.Ano

    override fun seznam(prostredi: EetEnvironment): List<String> = aks().aliases().toList()

    override fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray? =
        aks().getCertificate(alias)?.encoded

    override fun smazAliasSpiku(): Boolean = smazAlias(ALIAS_SPIKU)
}

internal actual fun vychoziPlatformaKlicu(): PlatformaKlicu = AndroidKlice
