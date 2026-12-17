package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.HashRsa
import cz.ok3nko.eet.crypto.OvereniPodpisuRsa
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.xml.C14nVektory
import cz.ok3nko.eet.xml.OdpovediFsVektory
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kotva I.CA (docs/37 kap. 6.1, R1): otisk, SKI a platnost přepočtené vlastním parserem; mezilehlá řetězí ke kořeni
 * `I.CA Root CA/RSA 05/2022`, který uvádí FS (PG-CZ/PR-CZ kap. 3.3). Kontroly certifikátu nad DER (kap. 6.2).
 */
class KotvyFsTest {

    private val mezilehla = KotvyFs.VYCHOZI.kotvy.single()
    private val koren = assertIs<VysledekDer.Ok>(
        DerCteni.certifikat(Base64.decode(OdpovediFsVektory.KOREN_ICA_05_2022), MAX_DER_CA_B),
    ).udaje

    @Test
    fun mezilehlaICaPodlePinu() {
        assertEquals(KotvyFs.PIN_ICA_PUBLIC_RSA_06_2022, mezilehla.otiskSha256)
        assertEquals(KotvyFs.PIN_ICA_PUBLIC_RSA_06_2022, Sha256.digest(mezilehla.der).naHex())
        assertEquals("I.CA Public CA/RSA 06/2022", mezilehla.subjekt.cn)
        assertEquals("05f5e527", mezilehla.serioveCislo) // 100001063
        assertEquals("5f4aed55046fa9046f9010d3aace113da9795a0a", mezilehla.ski!!.naHex())
        assertEquals(1_655_726_422L, mezilehla.platnyOd) // 2022-06-20T12:00:22Z
        assertEquals(1_971_086_422L, mezilehla.platnyDo) // 2032-06-17T12:00:22Z
        assertEquals(true, mezilehla.jeCa)
        assertTrue(KotvyFs.VYCHOZI.zakazaneOtisky.isEmpty())
    }

    @Test
    fun mezilehlaRetziKeKoreni05_2022() {
        assertEquals("d279c01a12e8dd9a6230e459faa447ceb336998477338c2ee4135c96737418eb", koren.otiskSha256)
        assertEquals("I.CA Root CA/RSA 05/2022", koren.subjekt.cn)
        assertTrue(mezilehla.vydavatel.der.contentEquals(koren.subjekt.der))
        assertTrue(mezilehla.aki!!.contentEquals(koren.ski!!))
        val p = mezilehla.podpisVydavatele
        assertEquals("1.2.840.113549.1.1.11", p.algoritmus) // sha256WithRSAEncryption
        assertTrue(OvereniPodpisuRsa.overKlicem(HashRsa.SHA256, koren.spki, koren.rsaPkcs1!!, p.tbs, p.hodnota))
        // jiný hash = neplatný podpis (žádné tiché přepnutí)
        assertTrue(!OvereniPodpisuRsa.overKlicem(HashRsa.SHA512, koren.spki, koren.rsaPkcs1!!, p.tbs, p.hodnota))
    }

    @Test
    fun kontrolaCertifikatuNadDer() {
        // kotva sama není certifikát FS: vydavatel (kořen) mimo kotvy
        val k = KontrolaCertifikatuFs.over(mezilehla.der, mezilehla.platnyOd, KotvyFs.VYCHOZI)
        assertEquals(DuvodNeovereni.VYDAVATEL, assertIs<VysledekCertifikatuFs.Chyba>(k).duvod)
        val vadny = KontrolaCertifikatuFs.over(byteArrayOf(0x30, 0x03, 0x02, 0x01), 0, KotvyFs.VYCHOZI)
        val c = assertIs<VysledekCertifikatuFs.Chyba>(vadny)
        assertEquals(DuvodNeovereni.CERTIFIKAT, c.duvod)
        assertTrue(c.detail!!.startsWith("DER "))
    }

    @Test
    fun zakazaneOtiskyAPinyJsouMalaHex() {
        // KotvyFs porovnává otisky přesně (malá hex, docs/37 kap. 6.5): otisk zapsaný velkými písmeny nebo
        // s dvojtečkami (výstup openssl) by se v nouzové aktualizaci tiše minul – tripwire na konstanty
        val hex64 = Regex("[0-9a-f]{64}")
        assertTrue(hex64.matches(KotvyFs.PIN_ICA_PUBLIC_RSA_06_2022))
        for (o in KotvyFs.ZAKAZANE_OTISKY) assertTrue(hex64.matches(o), "ZAKAZANE_OTISKY: „$o“ není malá hex (64)")
        for (k in KotvyFs.VYCHOZI.kotvy) assertTrue(hex64.matches(k.otiskSha256))
    }

    @Test
    fun zakazaneOtiskyNormalizovaneAVadneOdmitnute() {
        // bz N3: velká písmena a dvojtečky (výstup openssl) se normalizují; jiný formát = výjimka, ne tiché minutí
        val otisk = "b810009edeaf22f6004fb5951e4a10a17ee71e41ab207f912c086ef4cafbf93b"
        val sDvojteckami = otisk.uppercase().chunked(2).joinToString(":")
        val k = KotvyFs(emptyList(), setOf(sDvojteckami))
        assertEquals(setOf(otisk), k.zakazaneOtisky.toSet())
        for (vadny in listOf("", "b810", otisk + "00", otisk.replaceFirst('b', 'g'), " $otisk", "$otisk-")) {
            assertFailsWith<IllegalArgumentException>(vadny) { KotvyFs(emptyList(), setOf(vadny)) }
        }
    }

    @Test
    fun subjektLeafPgBezAtributuFyzickeOsoby() {
        // bz N2: givenName, surname, pseudonym se odmítají; skutečný leaf PG je nemá a projde
        val a = Base64.decode(C14nVektory.ODPOVEDI.single { it.nazev == "a_prijato" }.b64).decodeToString()
        val b64 = Regex("<wsse:BinarySecurityToken [^>]*>([^<]+)<").find(a)!!.groupValues[1]
        val der = Base64.decode(b64)
        val leaf = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje
        for (oid in listOf("2.5.4.42", "2.5.4.4", "2.5.4.65")) assertTrue(!leaf.subjekt.obsahuje(oid), oid)
        assertTrue(leaf.subjekt.obsahuje("2.5.4.10"))
        val ok = assertIs<VysledekCertifikatuFs.Ok>(
            KontrolaCertifikatuFs.over(der, OdpovediFsVektory.DAT_PRIJ_A, KotvyFs.VYCHOZI),
        )
        assertEquals(EetEnvironment.PLAYGROUND, ok.prostredi)
    }

    @Test
    fun prostrediPodleCnPresne() {
        assertEquals(
            EetEnvironment.PLAYGROUND,
            KontrolaCertifikatuFs.prostrediPodleCn("NEOSTRE - playground prostredi EET"),
        )
        assertEquals(
            EetEnvironment.PRODUKCE,
            KontrolaCertifikatuFs.prostrediPodleCn("Spolecne technicke zarizeni spravce dane EET"),
        )
        assertNull(KontrolaCertifikatuFs.prostrediPodleCn("NEOSTRE - playground prostredi EET "))
        assertNull(KontrolaCertifikatuFs.prostrediPodleCn("neostre - playground prostredi eet"))
        assertNull(KontrolaCertifikatuFs.prostrediPodleCn(null))
    }
}
