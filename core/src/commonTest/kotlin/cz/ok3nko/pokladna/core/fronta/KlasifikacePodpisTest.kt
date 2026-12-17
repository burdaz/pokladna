package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.pokladna.core.fronta.OdpovedPgVektor.vysledek
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** docs/37 kap. 8.2, 8.3, 10.3: klasifikace podpisu odpovědi – `JineProstredi` (krok 2), `PODPIS_NEOVEREN` (krok 4). */
class KlasifikacePodpisTest {
    private val pg = OdpovedPgVektor.prijato(PLAYGROUND)

    /** Táž odpověď PG ověřená, jako by šla do PRODUKCE: podpis certifikátem PG → `JineProstredi(PLAYGROUND)`. */
    private val jine = OdpovedPgVektor.prijato(PRODUKCE).podpis as PodpisOdpovedi.JineProstredi

    /** Hodnoty jako z PRODUKCE (bez `test`, bez `-ff`) – krok 2 podle příznaků projde. */
    private val prod = pg.copy(pok = "c05178b7-6039-489e-ad5f-986a62bc1b91-01", test = false)

    private fun v(r: EetResult, p: EetEnvironment, overeno: Boolean?, uuid: String = OdpovedPgVektor.UUID) =
        Klasifikace.vyhodnot(vysledek(r), uuid, p, overeno)

    private fun neplatna(x: Vysledek, d: DuvodPokusu, kriticka: Boolean): Vysledek.Neplatna {
        val n = assertIs<Vysledek.Neplatna>(x)
        assertEquals(d, n.duvod)
        assertEquals(kriticka, n.kriticka)
        return n
    }

    @Test
    fun jineProstrediJeKritickeVObouProstredich() {
        assertEquals(PLAYGROUND, jine.prostrediCertifikatu)
        // PG: příznaky test a -ff sedí, rozhodne podpis
        val n = neplatna(v(pg.copy(podpis = jine), PLAYGROUND, false), DuvodPokusu.TEST_PRIZNAK, true)
        assertEquals("podpis: JINE_PROSTREDI PLAYGROUND pok=${pg.pok}", n.text)
        // PRODUKCE: krok 2 má přednost i před kladným zdrojem (o ověření rozhoduje zdroj, o prostředí i podpis)
        for (overeno in listOf(true, false, null)) {
            neplatna(v(prod.copy(podpis = jine), PRODUKCE, overeno), DuvodPokusu.TEST_PRIZNAK, true)
        }
    }

    @Test
    fun podpisNeoverenSTextem() {
        val r = prod.copy(podpis = PodpisOdpovedi.Neoveren(DuvodNeovereni.VYDAVATEL, "CN=Cizi CA"))
        for (overeno in listOf(false, null)) {
            val n = neplatna(v(r, PRODUKCE, overeno), DuvodPokusu.PODPIS_NEOVEREN, false)
            assertEquals("podpis: VYDAVATEL CN=Cizi CA", n.text)
        }
        val bez = prod.copy(podpis = PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO, null))
        assertEquals("podpis: NEPROVEDENO", neplatna(v(bez, PRODUKCE, false), DuvodPokusu.PODPIS_NEOVEREN, false).text)
        // Overen, které zdroj nepřijal (nesouhlas hodnot, dat_prij)
        val nesouhlas = prod.copy(podpis = OdpovedPgVektor.overen)
        assertEquals(
            "podpis: NESOUHLAS",
            neplatna(v(nesouhlas, PRODUKCE, false), DuvodPokusu.PODPIS_NEOVEREN, false).text,
        )
        // ořez na 300 znaků (detail je v eet očištěný a ≤ 120, ořez je pojistka)
        val dlouhy = prod.copy(podpis = PodpisOdpovedi.Neoveren(DuvodNeovereni.SUBJEKT, "x".repeat(400)))
        assertEquals(Klasifikace.MAX_TEXT, v(dlouhy, PRODUKCE, false).let { (it as Vysledek.Neplatna).text!!.length })
        // ověřený zdroj → přijato
        assertIs<Vysledek.Prijato>(v(prod, PRODUKCE, true))
    }

    /** Q1 A (kap. 8.3): v PG se tržba potvrdí i bez ověřeného podpisu (`podpis_overen = 0`). */
    @Test
    fun playgroundPotvrdiINeovereny() {
        val r = pg.copy(podpis = PodpisOdpovedi.Neoveren(DuvodNeovereni.DIGEST, null))
        for (overeno in listOf(true, false, null)) assertIs<Vysledek.Prijato>(v(r, PLAYGROUND, overeno))
        assertIs<Vysledek.Prijato>(v(pg, PLAYGROUND, true))
    }

    /** Pořadí F11 beze změny: (1) cizí UUID > (2) prostředí vč. podpisu > (3) UUID chybí > (4) podpis. */
    @Test
    fun poradiF11() {
        // (1) před (2): odpověď jiné zprávy s podpisem jiného prostředí → nekritická
        neplatna(
            v(pg.copy(podpis = jine), PLAYGROUND, true, uuid = "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b"),
            DuvodPokusu.UUID_NESOUHLASI,
            false,
        )
        // (2) před (3): JineProstredi bez UUID → kritická
        neplatna(v(prod.copy(podpis = jine, uuidZpravy = null), PRODUKCE, true), DuvodPokusu.TEST_PRIZNAK, true)
        // (3) před (4): bez UUID a neověřený → UUID_NESOUHLASI
        neplatna(v(prod.copy(uuidZpravy = null), PRODUKCE, false), DuvodPokusu.UUID_NESOUHLASI, false)
    }
}
