package cz.ok3nko.eet.crypto

import java.io.ByteArrayInputStream
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/**
 * JVM a Android (společný adresář `src/jvmCommon`): `KeyStore("PKCS12")` – JDK 11+ i Android 12+ otevřou legacy
 * RC2-40/3DES od CA EET. Android/JVM nerozliší špatné heslo od jiného souboru → [ChybaP12.HESLO_NEBO_SOUBOR] [D].
 */
actual object P12Import {

    actual fun nacti(p12: ByteArray, heslo: CharArray): VysledekNacteni = try {
        if (p12.size > MAX_P12_B) {
            VysledekNacteni.Chyba(ChybaP12.PRILIS_VELKY, null, "velikost")
        } else {
            nactiJca(p12, heslo)
        }
    } finally {
        heslo.fill('\u0000')
    }

    private fun nactiJca(p12: ByteArray, heslo: CharArray): VysledekNacteni {
        val ks = try {
            KeyStore.getInstance("PKCS12").apply { load(ByteArrayInputStream(p12), heslo) }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // KeyStore.load hází IOException (MAC/heslo, formát), NoSuchAlgorithmException, … → bez message
            return VysledekNacteni.Chyba(ChybaP12.HESLO_NEBO_SOUBOR, null, PuvodChyby.z(e))
        }
        return try {
            rozloz(ks, heslo)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // neočekávaná chyba poskytovatele při čtení položek
            VysledekNacteni.Chyba(ChybaP12.PLATFORMA, null, PuvodChyby.z(e))
        }
    }

    @Suppress("ReturnCount") // každá vada obsahu .p12 má vlastní druh chyby (docs/31 kap. 7)
    private fun rozloz(ks: KeyStore, heslo: CharArray): VysledekNacteni {
        val aliasy = ks.aliases().toList()
        val klicove = aliasy.filter { ks.isKeyEntry(it) }
        if (klicove.isEmpty()) return VysledekNacteni.Chyba(ChybaP12.BEZ_KLICE, null, "bezKlice")
        if (klicove.size > 1) return VysledekNacteni.Chyba(ChybaP12.VICE_KLICU, null, "viceKlicu")
        val alias = klicove.single()
        val klic = try {
            ks.getKey(alias, heslo)
        } catch (e: GeneralSecurityException) {
            // UnrecoverableKeyException = jiné heslo klíče než souboru
            return VysledekNacteni.Chyba(ChybaP12.HESLO_NEBO_SOUBOR, null, PuvodChyby.z(e))
        } as? PrivateKey ?: return VysledekNacteni.Chyba(ChybaP12.BEZ_KLICE, null, "neniPrivateKey")
        val leaf = (ks.getCertificate(alias) as? X509Certificate)?.encoded
            ?: return VysledekNacteni.Chyba(ChybaP12.BEZ_CERTIFIKATU, null, "bezCertifikatu")
        val retez = ks.getCertificateChain(alias).orEmpty().map { it.encoded }
        val duveryhodne = aliasy.filter { ks.isCertificateEntry(it) }.mapNotNull { ks.getCertificate(it)?.encoded }
        return VysledekNacteni.Ok(NactenyP12(JcaKlic(klic), leaf, ostatniBezLeaf(leaf, retez + duveryhodne)))
    }
}
