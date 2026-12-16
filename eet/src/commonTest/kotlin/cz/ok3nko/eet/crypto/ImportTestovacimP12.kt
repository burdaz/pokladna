package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.MAX_DER_CERTIFIKATU_B
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VerejneCa
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.certifikat.X509Udaje
import cz.ok3nko.eet.certifikat.ZdrojUrceni
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetXml
import kotlin.io.encoding.Base64
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Import tří testovacích `.p12` z CAEET_Playground_2026_v1 přes [P12Import] (docs/31 kap. 8.2): parser, N-4
 * v obou prostředích, přibalené CA, uložení klíče a podpis vzoru FS. Platformní testy (JVM, iOS) jen načtou
 * soubory (cestu předá Gradle, `.p12` ani hesla nejsou v gitu).
 */
internal object ImportTestovacimP12 {

    /** Otisk PG rootu `EETv2 NCA Root CA RSA PG 09/2026` (docs/02 kap. 2.1). */
    const val PG_ROOT_OTISK = "61c1e3c7229e9d3289f56d5293db2d7909b849ffce871b5ea01c690a7c604619"

    fun overVsechny(heslo: String, nacti: (eic: String) -> ByteArray) {
        val uloziste = KlicoveUloziste()
        FsVzory.ALL.forEach { v ->
            val bajty = nacti(v.eic)
            val spatneHeslo = P12Import.nacti(bajty, "spatne-heslo".toCharArray())
            assertIs<VysledekNacteni.Chyba>(spatneHeslo, "${v.eic}: špatné heslo")
            assertEquals(ChybaP12.HESLO_NEBO_SOUBOR, spatneHeslo.druh, "${v.eic}: špatné heslo")

            val h = heslo.toCharArray()
            val ok = assertIs<VysledekNacteni.Ok>(P12Import.nacti(bajty, h), "${v.eic}: import")
            assertTrue(h.all { it == '\u0000' }, "${v.eic}: heslo po importu nevynulováno")
            ok.p12.use { p12 -> overJeden(v.eic, p12, uloziste) }
        }
    }

    private fun overJeden(eic: String, p12: NactenyP12, uloziste: KlicoveUloziste) {
        val leaf = cti(p12.certifikatDer, MAX_DER_CERTIFIKATU_B)
        assertEquals(eic, leaf.eic, "EIČ z CN")
        val ostatni = p12.ostatniDer
        val ca = ostatni.map { cti(it, MAX_DER_CA_B) }

        // ostatní bez leaf a bez duplicit; přibalené CA bajtově = veřejné CA playgroundu (docs/02 kap. 2.1)
        assertTrue(ostatni.none { it.contentEquals(p12.certifikatDer) }, "$eic: leaf mezi ostatními")
        assertEquals(ostatni.size, ostatni.map { it.toList() }.toSet().size, "$eic: duplicity mezi ostatními")
        val znamePg = listOf(VerejneCa.PG_SUB, VerejneCa.PG_ROOT)
        assertTrue(ostatni.all { o -> znamePg.any { it.contentEquals(o) } }, "$eic: neznámá CA v .p12")
        assertEquals(2, ostatni.size, "$eic: .p12 má nést SubCA i root (počet ${ostatni.size})")

        val pg = assertIs<VerdiktProstredi.Shoda>(
            KontrolaProstrediCertifikatu.vyhodnot(leaf, ca, EetEnvironment.PLAYGROUND),
            "$eic: N-4 v PLAYGROUND",
        )
        assertEquals(ZdrojUrceni.ROOT, pg.zdroj)
        assertEquals(PG_ROOT_OTISK, pg.rootOtisk)
        assertEquals(
            VerdiktProstredi.Odmitnuto(DuvodOdmitnuti.ZNAK_TESTU),
            KontrolaProstrediCertifikatu.vyhodnot(leaf, ca, EetEnvironment.PRODUKCE),
            "$eic: N-4 v PRODUKCE",
        )

        // uložení klíče a podpis vzoru FS uloženým klíčem (bajtová shoda, RSA PKCS#1 v1.5 je deterministický)
        val ov = pg.overeny
        try {
            val ulozeni = uloziste.uloz(ov, p12, "instalace-p12")
            assertIs<UlozeniKlice.Ulozeno>(ulozeni, "$eic: uloz → $ulozeni")
            assertEquals(OvereniKlice.Ok, uloziste.overUlozeny(ov.prostredi, ov.alias, leaf.der), "$eic: overUlozeny")
            val vzor = FsVzory.ALL.single { it.eic == eic }
            val signer = uloziste.podepisovac(ov.prostredi, ov.alias, leaf.der)
            val podpis = signer.sign(EetXml.signedInfo(vzor.bodyId, vzor.digestValue).encodeToByteArray())
            assertEquals(vzor.signatureValue, Base64.encode(podpis), "$eic: podpis uloženým klíčem ≠ vzor FS")
        } finally {
            uloziste.smaz(ov.prostredi, ov.alias)
        }
    }

    private fun cti(der: ByteArray, max: Int): X509Udaje = when (val v = DerCteni.certifikat(der, max)) {
        is VysledekDer.Ok -> v.udaje
        is VysledekDer.Chyba -> fail("certifikát z .p12 nejde přečíst: ${v.duvod}")
    }
}
