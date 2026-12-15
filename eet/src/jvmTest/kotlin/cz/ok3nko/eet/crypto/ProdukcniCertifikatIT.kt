package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaLeaf
import cz.ok3nko.eet.certifikat.KontrolaProstrediCertifikatu
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.MAX_DER_CERTIFIKATU_B
import cz.ok3nko.eet.certifikat.VerdiktProstredi
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.format.PragueTime
import java.io.File
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.fail

/**
 * S6 (docs/31 kap. 6.2, 8.4; bz d10): skutečný produkční `.p12` mimo aplikaci. Gradle předá jen **cesty**
 * (`EET_PROD_P12`, `EET_PROD_P12_HESLO` = soubor s heslem), soubory se čtou za běhu, úloha se nekešuje;
 * bez proměnných se test vynechá (eet/build.gradle.kts).
 *
 * Výstup jde do XML výsledků testů v `build/test-results`: **bez subjektu, EIČ a aliasu** – jen verdikty,
 * zdroj, OID a platnost.
 * Klíč se nikam neukládá; `.p12` se po verdiktu zavře.
 */
class ProdukcniCertifikatIT {

    @Test
    fun produkcniCertifikat() {
        val p12 = soubor("EET_PROD_P12")
        val heslo = soubor("EET_PROD_P12_HESLO").decodeToString().trim().toCharArray()
        val nacteny = when (val v = P12Import.nacti(p12, heslo)) {
            is VysledekNacteni.Ok -> v.p12
            is VysledekNacteni.Chyba -> fail("S6: P12Import ${v.druh}, kód ${v.platformniKod ?: "-"}, ${v.puvod}")
        }
        nacteny.use { n ->
            val leaf = when (val v = DerCteni.certifikat(n.certifikatDer, MAX_DER_CERTIFIKATU_B)) {
                is VysledekDer.Ok -> v.udaje
                is VysledekDer.Chyba -> fail("S6: parser leaf ${v.duvod} @${v.offset}")
            }
            val ca = n.ostatniDer.mapIndexed { i, der ->
                when (val v = DerCteni.certifikat(der, MAX_DER_CA_B)) {
                    is VysledekDer.Ok -> v.udaje
                    is VysledekDer.Chyba -> fail("S6: parser CA[$i] ${v.duvod} @${v.offset}")
                }
            }
            println("S6: leaf ${leaf.der.size} B, RSA ${leaf.rsaBitu ?: "-"} b, CA v .p12: ${ca.size}")
            println("S6: platnost ${PragueTime.format(leaf.platnyOd)} – ${PragueTime.format(leaf.platnyDo)}")
            println("S6: OID politik ${leaf.politiky}, kritická neznámá ${leaf.kritickaNeznama}, KU ${leaf.keyUsage}")
            println("S6: KontrolaLeaf ${KontrolaLeaf.over(leaf) ?: "OK"}")
            val prod = KontrolaProstrediCertifikatu.vyhodnot(leaf, ca, EetEnvironment.PRODUKCE)
            val pg = KontrolaProstrediCertifikatu.vyhodnot(leaf, ca, EetEnvironment.PLAYGROUND)
            println("S6: N-4 PRODUKCE ${popis(prod)}; PLAYGROUND ${popis(pg)}")
            assertIs<VerdiktProstredi.Shoda>(prod, "S6: produkční certifikát neprošel N-4 v PRODUKCE")
        }
    }

    /** Verdikt bez subjektu a EIČ (`Shoda.toString` obsahuje jen otisk16 a platnost – i ty vynecháme). */
    private fun popis(v: VerdiktProstredi): String = when (v) {
        is VerdiktProstredi.Shoda -> "Shoda(zdroj=${v.zdroj}, varovani=${v.varovani}, root=${v.rootOtisk?.take(16)})"
        is VerdiktProstredi.Odmitnuto -> "Odmitnuto(${v.duvod})"
    }

    private fun soubor(promenna: String): ByteArray {
        val cesta = System.getenv(promenna)?.takeIf { it.isNotEmpty() } ?: fail("Není nastavena $promenna")
        val f = File(cesta)
        if (!f.isFile) fail("$promenna neukazuje na soubor")
        return f.readBytes()
    }
}
