package cz.ok3nko.eet.crypto

import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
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
        assertFalse(info.isUnlockedDeviceRequired, "klíč nesmí vyžadovat odemčené zařízení")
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
}
