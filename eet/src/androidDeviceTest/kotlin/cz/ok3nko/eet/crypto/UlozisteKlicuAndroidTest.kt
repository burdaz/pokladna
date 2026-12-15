package cz.ok3nko.eet.crypto

import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import java.io.ByteArrayInputStream
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.CertificateFactory
import java.security.interfaces.RSAKey
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Kontrakt nad AndroidKeyStore na zařízení (docs/31 kap. 8.2) – `:eet:connectedAndroidDeviceTest`
 * ([MERGE] emulátor API 31 + moto g06). Navíc: klíč bez autentizace, modul z `RSAKey`, výměna `setEntry`.
 */
internal class UlozisteKlicuAndroidTest : UlozisteKlicuKontrakt() {

    private fun aks(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    @Test
    fun klicBezAutentizaceAModulZRsaKey() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        val klic = aks().getKey(c.alias, null) as PrivateKey

        @Suppress("DEPRECATION") // isInsideSecureHardware jen do výpisu; securityLevel je od API 31 taky
        val info = KeyFactory.getInstance(klic.algorithm, "AndroidKeyStore").getKeySpec(klic, KeyInfo::class.java)
        assertFalse(info.isUserAuthenticationRequired, "klíč nesmí vyžadovat autentizaci")
        // KeyInfo.isUnlockedDeviceRequired je jen v novějším SDK, než má část zařízení: na API 31 (emulátor) i
        // API 35 (moto g06) NoSuchMethodError. Volá se proto reflexí jen tam, kde metoda je; jinak tuto vlastnost
        // hlídá CI pravidlo K1 (setUnlockedDeviceRequired v *Main zakázané) a pevná ochrana() v AndroidKlice.
        val odemceni = runCatching { KeyInfo::class.java.getMethod("isUnlockedDeviceRequired") }.getOrNull()
        if (odemceni != null) {
            assertFalse(odemceni.invoke(info) as Boolean, "klíč nesmí vyžadovat odemčené zařízení")
        }
        // review 4b (bz d5): jen podpis SHA-256 (ne šifrování, wrap ani agree)
        assertEquals(KeyProperties.PURPOSE_SIGN, info.purposes, "účel klíče jen PURPOSE_SIGN")
        assertTrue(KeyProperties.DIGEST_SHA256 in info.digests, "digests ${info.digests.toList()}")
        println("AndroidKeyStore: securityLevel=${info.securityLevel}, hardware=${info.isInsideSecureHardware}")
        val modul = (klic as RSAKey).modulus.toByteArray().dropWhile { it == 0.toByte() }
        assertContentEquals(c.par.modul.dropWhile { it == 0.toByte() }, modul)
    }

    @Test
    fun vymenaSetEntryNaTentyzAlias() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(ZapisKlice.Ok, vlozPrimo(c.alias, c.par.klic, c.der))
        assertTrue(aks().containsAlias(c.alias))
        assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(PLAYGROUND, c.alias, c.der))
        overPodpis(c.der, uloziste.podepisovac(PLAYGROUND, c.alias, c.der))
    }

    /**
     * KeyMint klíč s poškozenými CRT parametry neimportuje (keystore2 `importKey` → `ErrorCode(-1000)`, API 31).
     * Realistický klíč téhož páru, který náš podpis neudělá: platný klíč s ochranou jen pro SHA-512 (např. klíč
     * jiné verze aplikace) – AKS ho přijme, SHA256withRSA odmítne (`INCOMPATIBLE_DIGEST`, nepřechodná chyba).
     */
    override fun vlozNepodepisujici(c: Pripad): ZapisKlice {
        val klic = (c.par.klic as JcaKlic).privatni ?: return ZapisKlice.Chyba("zahozeny")
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(c.der))
        val jenSha512 = KeyProtection.Builder(KeyProperties.PURPOSE_SIGN)
            .setDigests(KeyProperties.DIGEST_SHA512)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .build()
        aks().setEntry(c.alias, KeyStore.PrivateKeyEntry(klic, arrayOf(cert)), jenSha512)
        return ZapisKlice.Ok
    }

    /** Výměna nahradí celou ochranu klíče: po `uloz` je uložený klíč jen pro podpis, jen SHA-256, bez autentizace. */
    @Test
    fun vymenaObnoviOchranuKlice() {
        val c = Pripad()
        assertEquals(ZapisKlice.Ok, vlozNepodepisujici(c))
        assertEquals(UlozeniKlice.Ulozeno(novy = true, vymenen = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        val klic = aks().getKey(c.alias, null) as PrivateKey
        val info = KeyFactory.getInstance(klic.algorithm, "AndroidKeyStore").getKeySpec(klic, KeyInfo::class.java)
        assertEquals(setOf(KeyProperties.DIGEST_SHA256), info.digests.toSet(), "digests")
        assertEquals(KeyProperties.PURPOSE_SIGN, info.purposes, "purposes")
        assertTrue(!info.isUserAuthenticationRequired, "autentizace")
    }
}
