package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.pokladna.core.fronta.OdpovedPgVektor.DAT_PRIJ
import cz.ok3nko.pokladna.core.fronta.OdpovedPgVektor.vysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

/** docs/37 kap. 8.2, 10.3: zdroj `Z_EET` nad skutečnou podepsanou odpovědí PG (vektor `a_prijato`). */
class ZdrojOvereniTest {
    private val z = ZdrojOvereniPodpisu.zdrojOvereniPro(PLAYGROUND)
    private val prijato = OdpovedPgVektor.prijato(PLAYGROUND)

    private fun k(r: EetResult) = vysledek(r)

    private fun over(r: EetResult) = z.overeno(k(r))

    @Test
    fun stabilniInstanceProObeProstrediJinaNezVychozi() {
        assertSame(z, ZdrojOvereniPodpisu.zdrojOvereniPro(PLAYGROUND))
        assertSame(ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE), ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE))
        assertNotSame(ZdrojOvereniPodpisu.VYCHOZI, z)
        assertNotSame(ZdrojOvereniPodpisu.VYCHOZI, ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE))
    }

    @Test
    fun skutecnaOdpovedPgJeOverena() {
        assertIs<PodpisOdpovedi.Overen>(prijato.podpis)
        assertEquals(OdpovedPgVektor.UUID, prijato.uuidZpravy)
        assertEquals(OdpovedPgVektor.POK, prijato.pok)
        assertEquals(DAT_PRIJ, prijato.datPrij)
        assertEquals(true, over(prijato))
        // rozdíl PG × PRODUKCE dělá klasifikace, zdroj je týž
        assertEquals(true, ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE).overeno(k(prijato)))
    }

    /** Podvržené `Prijato` (MITM změní hodnotu mimo podepsané bajty): každá ze čtyř hodnot rozhoduje. */
    @Test
    fun podvrzenePrijatoNeniOvereno() {
        val podvrzena = listOf(
            prijato.copy(pok = "00000000-0000-0000-0000-000000000000-ff"),
            prijato.copy(uuidZpravy = "33a4de19-0289-4734-a38d-aa8fc698cce6"),
            prijato.copy(uuidZpravy = OdpovedPgVektor.UUID.uppercase()),
            prijato.copy(uuidZpravy = null),
            prijato.copy(datPrij = DAT_PRIJ + 1),
            prijato.copy(test = false),
        )
        for (r in podvrzena) assertEquals(false, over(r), "$r")
    }

    /** `Overen` z jiné odpovědi (XSW: podepsané Body jiné zprávy) – hodnoty nesouhlasí s `Prijato`. */
    @Test
    fun overenZJineOdpovediNeniOvereno() {
        val jina = EetResult.Prijato(
            "aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-ff",
            "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b",
            DAT_PRIJ + 60,
            true,
            emptyList(),
            false,
            200,
            null,
            podpis = OdpovedPgVektor.overen,
        )
        assertEquals(false, over(jina))
    }

    @Test
    fun neoverenyAJineProstrediNejsouOverene() {
        assertEquals(false, over(prijato.copy(podpis = PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO, null))))
        assertEquals(false, over(prijato.copy(podpis = PodpisOdpovedi.Neoveren(DuvodNeovereni.DIGEST, null))))
        assertEquals(false, over(prijato.copy(podpis = OdpovedPgVektor.prijato(null).podpis)))
        val jine = OdpovedPgVektor.prijato(PRODUKCE)
        assertIs<PodpisOdpovedi.JineProstredi>(jine.podpis)
        assertEquals(false, over(jine))
    }

    @Test
    fun jineVysledkyNull() {
        val jine = listOf(
            EetResult.OverenoOk(true, OdpovedPgVektor.UUID, emptyList(), false, 200, null),
            EetResult.DocasnaChyba(-1, "x", OdpovedPgVektor.UUID, true, 200, null),
            EetResult.Odmitnuto(3, "x", OdpovedPgVektor.UUID, true, 200, null),
            EetResult.SoapFault(DruhFaultu.SERVER, "s", "x", 500, null),
            EetResult.NeplatnaOdpoved(DuvodNeplatnosti.STRUKTURA, null, null, "x", 200, null),
            EetResult.Nedoruceno(DuvodNedoruceni.SIT, "x", null, null),
        )
        for (r in jine) {
            assertNull(over(r), "$r")
            assertNull(ZdrojOvereniPodpisu.VYCHOZI.overeno(k(r)))
        }
        assertNull(ZdrojOvereniPodpisu.VYCHOZI.overeno(k(prijato)))
    }
}
