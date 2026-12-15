package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.odlozProdukci
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.provoz
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.zarizeni.ZarizeniNeovereneException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame

/**
 * K3r (docs/31 kap. 5.2, 8.3 `ImportKlonTest`): import certifikátu rozhodnutí o zařízení nemění – klon ani nová DB
 * se importem nevyřeší, prodej dál stojí, krok 7 ani audit zařízení se nemění. Import sám je povolený.
 */
class ImportKlonTest {

    private val vse = setOf(
        VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA,
        VarovaniCertifikatu.EIC_FRONTA_JINY,
        VarovaniCertifikatu.OID_NEZNAME,
    )

    private val prodP12 get() = p12(SyntetickeCertifikaty.LEAF_PROD, VerejneCa.PROD_SUB, VerejneCa.PROD_ROOT)

    private fun PokladnaCore.auditZarizeni() = driver.radky(
        "SELECT typ, detail FROM udalost WHERE typ IN ('KLON_INSTALACE', 'ROZHODNUTI_ZARIZENI', 'RESTART_RADY', " +
            "'ZMENA_POKLADNY') ORDER BY id",
        2,
    )

    private suspend fun overBezZmeny(c: PokladnaCore, duvod: DuvodRozhodnuti) {
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(duvod, r.duvod)
        val krok7 = c.krok7
        val audit = c.auditZarizeni()
        val v = assertIs<ImportVysledek.Aktivovan>(c.spravaCertifikatu(FakeSpravaKlicu()).importuj(prodP12, vse))
        assertEquals(ZmenaCertifikatu.NOVY, v.zmena)
        assertSame(r, c.rozhodnutiZarizeni.value, "rozhodnutí o zařízení se importem nemění")
        assertSame(krok7, c.krok7)
        assertEquals(audit, c.auditZarizeni())
        val e = assertFailsWith<ZarizeniNeovereneException> { c.overZarizeniProProdej() }
        assertEquals(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI, e.duvod)
    }

    @Test
    fun klonJinaInstalace() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        overBezZmeny(o.prod(), DuvodRozhodnuti.JINA_INSTALACE)
    }

    @Test
    fun novaDbVedleOdlozenych() = sCore { adresar ->
        odlozProdukci(adresar)
        overBezZmeny(Otevirac(adresar).prod(), DuvodRozhodnuti.NOVA_DB)
    }
}
