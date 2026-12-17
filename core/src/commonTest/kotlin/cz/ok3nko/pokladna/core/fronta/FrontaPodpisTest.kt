package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/37 kap. 8.2, 8.3, 10.3: fronta s ověřením podpisu odpovědi. PRODUKCE s bránou B-2 otevřenou i testovacím
 * háčkem (`NastaveniFronty.branaB2OtevrenaTest`; od fáze 5 jsou konstanty `true`, háček platí pro případ zavření);
 * PG podle Q1 A.
 */
class FrontaPodpisTest {
    private val sOtevrenouBranou = NastaveniFronty(pasivni = true, branaB2OtevrenaTest = true)

    private fun FrontaTest.neoveren(duvod: DuvodNeovereni, detail: String?): (PripravenaZprava) -> EetResult = { z ->
        (odesilac.prijato(z).result as EetResult.Prijato).copy(podpis = PodpisOdpovedi.Neoveren(duvod, detail))
    }

    private fun pokusyPodpis(c: cz.ok3nko.pokladna.core.PokladnaCore) =
        c.driver.radky("SELECT stav, duvod, text, podpis_overen FROM pokus_odeslani ORDER BY id", 4)

    /** PRODUKCE, zdroj `true` → `POTVRZENA`, `podpis_overen = 1`; trigger `trzba_potvrzeni_podpis` projde. */
    @Test
    fun produkceOverenyPodpisPotvrdi() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(
            trzeb = 1,
            nastaveni = NastaveniFronty(
                pasivni = true,
                branaB2OtevrenaTest = true,
                zdrojOvereni = ZdrojOvereniPodpisu { true },
            ),
        )
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("PRIJATO|∅|∅|1"), pokusyPodpis(c))
    }

    /**
     * PRODUKCE, zdroj `false` → `PODPIS_NEOVEREN`, tržba `CEKA`, bez blokace; 2× po sobě → konec dávky a globální
     * backoff s auditem (O4 B).
     */
    @Test
    fun produkceNeoverenyCekaA2xBackoff() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(
            trzeb = 3,
            nastaveni = NastaveniFronty(
                pasivni = true,
                branaB2OtevrenaTest = true,
                zdrojOvereni = ZdrojOvereniPodpisu { false },
            ),
        )
        f.odesilac.skript(f.neoveren(DuvodNeovereni.VYDAVATEL, "CN=Cizi CA"))
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, f.odesilac.pocet) // třetí tržba už neodešla
        assertEquals(listOf("CEKA", "CEKA", "CEKA"), c.stavyTrzeb())
        val neoveren = "NEPLATNA_ODPOVED|PODPIS_NEOVEREN|podpis: VYDAVATEL CN=Cizi CA|∅" // op 6: NULL mimo PRIJATO
        assertEquals(listOf(neoveren, neoveren), pokusyPodpis(c))
        assertEquals(listOf("duvod=PODPIS_NEOVEREN"), c.udalostiTypu("NEPLATNA_ODPOVED"))
        assertTrue(c.fronta.stav.value.blokace.isEmpty())
        // globální backoff: plánovaný spouštěč ho respektuje
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(2, f.odesilac.pocet)
    }

    /** PRODUKCE se skutečným zdrojem: `Neoveren` z `eet` → `PODPIS_NEOVEREN` s důvodem, log W bez POK. */
    @Test
    fun produkceSkutecnyZdrojNeoveren() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = sOtevrenouBranou)
        assertSame(ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE), c.frontaImpl.pouzityZdrojOvereni)
        f.odesilac.skript(f.neoveren(DuvodNeovereni.DIGEST, null))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertEquals(listOf("NEPLATNA_ODPOVED|PODPIS_NEOVEREN|podpis: DIGEST|∅"), pokusyPodpis(c))
        val log = f.log.text()
        assertTrue(log.contains("Warn Fronta Podpis odpovědi FS neověřen: DIGEST"), log)
        val pok = c.driver.radky("SELECT uuid_zpravy FROM pokus_odeslani", 1).single()
        assertFalse(log.contains(pok), "log nesmí nést UUID/POK")
    }

    /** PRODUKCE: `JineProstredi` → `TEST_PRIZNAK`, kritická, blokace `ODPOVED_PROSTREDI` (kap. 8.3). */
    @Test
    fun produkceJineProstrediBlokuje() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 2, nastaveni = sOtevrenouBranou)
        val jine = OdpovedPgVektor.prijato(PRODUKCE).podpis
        assertIs<PodpisOdpovedi.JineProstredi>(jine)
        f.odesilac.skript({ z -> (f.odesilac.prijato(z).result as EetResult.Prijato).copy(podpis = jine) })
        assertEquals(
            VysledekDavky.Blokovano(Blokace.ODPOVED_PROSTREDI),
            realne { c.fronta.zpracuj(Spoustec.RUCNE) },
        )
        assertEquals(1, f.odesilac.pocet)
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
        assertEquals(listOf("NEPLATNA_ODPOVED|TEST_PRIZNAK"), c.pokusy().map { it.substringBeforeLast("||") })
    }

    /** PG (Q1 A): skutečný zdroj, odpověď bez ověřeného podpisu → `POTVRZENA`, `podpis_overen = 0`, log W. */
    @Test
    fun playgroundNeoverenyPotvrdiSPodpisOveren0() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        assertSame(ZdrojOvereniPodpisu.zdrojOvereniPro(PLAYGROUND), c.frontaImpl.pouzityZdrojOvereni)
        f.odesilac.skript(f.neoveren(DuvodNeovereni.VYDAVATEL, "CN=Cizi CA"))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("PRIJATO|∅|∅|0"), pokusyPodpis(c))
        assertTrue(f.log.text().contains("Warn Fronta Podpis odpovědi FS neověřen: VYDAVATEL CN=Cizi CA"))
    }

    /** PG: zdroj `true` → `podpis_overen = 1`. */
    @Test
    fun playgroundOverenyPodpisOveren1() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(
            trzeb = 1,
            nastaveni = NastaveniFronty(pasivni = true, zdrojOvereni = ZdrojOvereniPodpisu { true }),
        )
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("PRIJATO|∅|∅|1"), pokusyPodpis(c))
    }

    /** PG: `JineProstredi` blokuje i v PG (kap. 8.3 „totéž“). */
    @Test
    fun playgroundJineProstrediBlokuje() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        val jine = OdpovedPgVektor.prijato(PRODUKCE).podpis
        f.odesilac.skript({ z -> (f.odesilac.prijato(z).result as EetResult.Prijato).copy(podpis = jine) })
        assertEquals(
            VysledekDavky.Blokovano(Blokace.ODPOVED_PROSTREDI),
            realne { c.fronta.zpracuj(Spoustec.RUCNE) },
        )
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertTrue(f.log.text().contains("Warn Fronta Podpis odpovědi FS: certifikát prostředí PLAYGROUND"))
    }
}
