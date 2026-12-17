@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.cas.VypocetCasu
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * docs/37 kap. 8.2, 8.3, 10.3: PRODUKCE s bránou B-2 otevřenou jen v testu (`NastaveniFronty.branaB2OtevrenaTest`).
 * Odpověď „PRODUKCE“ (bez `test`, POK bez `-ff`) vyrábí fake odesílač; `Overen` z PRODUKCE `core` vyrobit nemůže
 * (konstruktor `internal` v `eet`, kotva PRODUKCE), proto kladná cesta jde přes fake zdroj `{ true }` a záporné přes
 * skutečný zdroj `zdrojOvereniPro(PRODUKCE)`.
 */
class FrontaPodpisProdukceTest {
    private fun nastaveni(zdroj: ZdrojOvereniPodpisu? = null, brana: Boolean = true) =
        NastaveniFronty(pasivni = true, branaB2OtevrenaTest = brana, zdrojOvereni = zdroj)

    private fun PokladnaCore.pokusyPodpis() = driver.radky(
        "SELECT stav, duvod, text, podpis_overen, odchylka_casu_s FROM pokus_odeslani ORDER BY id",
        5,
    )

    private fun PokladnaCore.datPrijOvereny(): Long? = driver.dotazLong(
        "SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND odchylka_casu_s IS NOT NULL " +
            "AND abs(odchylka_casu_s) <= ${VypocetCasu.MEZ_DB_S} AND podpis_overen IS 1 " +
            "ORDER BY dat_prij DESC LIMIT 1",
    )

    /** Odpověď PRODUKCE se shodným UUID, `dat_prij` = hodiny zařízení, a podpisem [podpis]. */
    private fun FrontaTest.prijatoProd(podpis: PodpisOdpovedi? = null): (PripravenaZprava) -> EetResult = { z ->
        val r = odesilac.prijato(z, datPrij = hodiny.cas).result as EetResult.Prijato
        if (podpis == null) r else r.copy(podpis = podpis)
    }

    /**
     * Ověřený podpis (zdroj `true`) → `POTVRZENA` přes trigger `trzba_potvrzeni_podpis`, `podpis_overen = 1`; hlídání
     * času v PRODUKCI změří (`odchylka_casu_s = 0`), `datPrijOvereny` = `dat_prij` a `casFs` se posune na `dat_prij`
     * (v paměti i v trezoru).
     */
    @Test
    fun overenyPodpisPotvrdiAZapiseCasFs() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni(ZdrojOvereniPodpisu { true }))
        val pred = f.o.trezor.casyFs[PRODUKCE]
        assertEquals(f.hodiny.cas - 60, pred)
        f.odesilac.skript(f.prijatoProd())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("PRIJATO|∅|∅|1|0"), c.pokusyPodpis())
        assertEquals(f.hodiny.cas, c.datPrijOvereny())
        assertEquals(f.hodiny.cas, c.stavRady.casFs)
        cekejNa { f.o.trezor.casyFs[PRODUKCE] == f.hodiny.cas }
        c.stavRady.dokonci()
    }

    /**
     * Neověřený podpis ze skutečného zdroje → `CEKA`, `PODPIS_NEOVEREN` s textem, backoff tržby (`dalsi_pokus_po`),
     * bez blokace; hlídání času měření zahodí (`odchylka_casu_s` NULL) a `casFs` ani `datPrijOvereny` se nemění.
     */
    @Test
    fun neoverenyCekaBezMereniCasu() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni())
        val casFsPred = f.o.trezor.casyFs[PRODUKCE]
        f.odesilac.skript(f.prijatoProd(PodpisOdpovedi.Neoveren(DuvodNeovereni.PLATNOST, "notAfter")))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertEquals(listOf("NEPLATNA_ODPOVED|PODPIS_NEOVEREN|podpis: PLATNOST notAfter|∅|∅"), c.pokusyPodpis())
        assertEquals(1L, c.pocet("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL"))
        assertTrue(c.fronta.stav.value.blokace.isEmpty())
        assertNull(c.datPrijOvereny())
        assertTrue(c.stavRady.casFs != f.hodiny.cas, "casFs z neověřené odpovědi")
        assertEquals(casFsPred, f.o.trezor.casyFs[PRODUKCE])
        assertTrue(f.log.text().contains("Warn Fronta Podpis odpovědi FS neověřen: PLATNOST notAfter"), f.log.text())
    }

    /**
     * `Overen` z jiné (skutečné PG) odpovědi přenesený do `Prijato` PRODUKCE (bod 4) – skutečný zdroj nesouhlas hodnot
     * odmítne: `PODPIS_NEOVEREN` s textem `podpis: NESOUHLAS`; 2× po sobě → konec dávky, globální backoff (O4 B),
     * třetí tržba neodešla, audit `NEPLATNA_ODPOVED` 1×/24 h (i po dalším backoffu v okně), po 24 h znovu.
     */
    @Test
    fun overenZJineOdpovedi2xBackoffAAudit() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 3, nastaveni = nastaveni())
        f.odesilac.skript(f.prijatoProd(OdpovedPgVektor.overen))
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, f.odesilac.pocet)
        assertEquals(listOf("CEKA", "CEKA", "CEKA"), c.stavyTrzeb())
        val nesouhlas = "NEPLATNA_ODPOVED|PODPIS_NEOVEREN|podpis: NESOUHLAS|∅|∅"
        assertEquals(listOf(nesouhlas, nesouhlas), c.pokusyPodpis())
        assertEquals(listOf("duvod=PODPIS_NEOVEREN"), c.udalostiTypu("NEPLATNA_ODPOVED"))
        assertTrue(c.fronta.stav.value.blokace.isEmpty())
        // globální backoff respektuje plán; ruční spouštěč ho obchází a dva další neověřené → backoff bez 2. auditu
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(2, f.odesilac.pocet)
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(4, f.odesilac.pocet)
        assertEquals(listOf("duvod=PODPIS_NEOVEREN"), c.udalostiTypu("NEPLATNA_ODPOVED"))
        f.hodiny.posun(86_400)
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(List(2) { "duvod=PODPIS_NEOVEREN" }, c.udalostiTypu("NEPLATNA_ODPOVED"))
        // op 6: podpis_overen jen u PRIJATO, u neplatné odpovědi NULL
        assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE podpis_overen IS NOT NULL"))
    }

    /**
     * Skutečná odpověď PG (celá, parser s prostředím PRODUKCE → `JineProstredi`) v PRODUKCI: `TEST_PRIZNAK`, kritická,
     * blokace `ODPOVED_PROSTREDI`; další tržby se neodešlou žádným spouštěčem ani po znovuotevření (blokace z DB).
     */
    @Test
    fun odpovedPgVProdukciBlokujeAJinaTrzbaNeodejde() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        var i = 0
        val uuidy = listOf(OdpovedPgVektor.UUID, "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b")
        val n = NastaveniFronty(pasivni = true, branaB2OtevrenaTest = true, uuid = { uuidy[minOf(i++, 1)] })
        val c = f.otevri(trzeb = 3, nastaveni = n)
        val r = EetResponseParser.parse(200, OdpovedPgVektor.telo, "tx", PRODUKCE)
        assertIs<PodpisOdpovedi.JineProstredi>(assertIs<EetResult.Prijato>(r).podpis)
        f.odesilac.skript({ r })
        val blok = VysledekDavky.Blokovano(Blokace.ODPOVED_PROSTREDI)
        assertEquals(blok, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
        assertEquals(listOf("NEPLATNA_ODPOVED|TEST_PRIZNAK"), c.pokusy().map { it.substringBeforeLast("||") })
        assertTrue(f.log.text().contains("Warn Fronta Podpis odpovědi FS: certifikát prostředí PLAYGROUND"))
        for (s in Spoustec.entries) assertEquals(blok, realne { c.fronta.zpracuj(s) }, "$s")
        assertEquals(1, f.odesilac.pocet)
        c.zavri()
        val c2 = f.o.prod()
        assertEquals(blok, realne { c2.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
        assertEquals(listOf("CEKA", "CEKA", "CEKA"), c2.stavyTrzeb())
    }

    /**
     * Tripwire (bod 6): bez `branaB2OtevrenaTest` se v PRODUKCI nic neodešle ani nepotvrdí – i se zdrojem `{ true }`
     * a odesílačem, který by vrátil platné přijetí. Konstanty B-2 jsou `false`, výchozí nastavení fronty i produkční
     * volání `vyhodnot` bránu zavřou; otevřená testovací brána neotevře jiný režim než `PLNY`.
     */
    @Test
    fun bezTestovaciBranyNicNeodesleANepotvrdi() = sCore { a ->
        assertFalse(OVERENI_PODPISU_ODPOVEDI)
        assertFalse(PolitikaProstredi.OSTRY_PROVOZ_CORE)
        assertFalse(NastaveniFronty().branaB2OtevrenaTest)
        assertEquals(Blokace.PROSTREDI_NEPOVOLENO, PolitikaProstredi.vyhodnot(PRODUKCE, RezimDb.PLNY))
        assertNull(PolitikaProstredi.vyhodnot(PLAYGROUND, RezimDb.PLNY))
        for (r in RezimDb.entries.filter { it != RezimDb.PLNY }) {
            assertEquals(Blokace.PROSTREDI_NEPOVOLENO, PolitikaProstredi.vyhodnot(PRODUKCE, r, otevrenaTest = true))
        }
        assertNull(PolitikaProstredi.vyhodnot(PRODUKCE, RezimDb.PLNY, otevrenaTest = true))

        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 2, nastaveni = nastaveni(ZdrojOvereniPodpisu { true }, brana = false))
        f.odesilac.skript(f.prijatoProd())
        for (s in Spoustec.entries) {
            assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), realne { c.fronta.zpracuj(s) }, "$s")
        }
        assertEquals(0, f.odesilac.pocet)
        assertEquals(0, f.eet.tovarna.vytvoreni.load())
        assertEquals(0, f.eet.klice.podpisu.load())
        assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani"))
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
    }

    /**
     * Otevřená brána, ale výchozí podpis odpovědi (`NEPROVEDENO`, ověření v `eet` neproběhlo) → skutečný zdroj `false`
     * → nic se nepotvrdí (fail-closed i bez fake zdroje).
     */
    @Test
    fun otevrenaBranaBezOvereniNepotvrdi() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni())
        f.odesilac.skript(f.prijatoProd())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertEquals(listOf("NEPLATNA_ODPOVED|PODPIS_NEOVEREN|podpis: NEPROVEDENO|∅|∅"), c.pokusyPodpis())
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba WHERE stav_eet = 'POTVRZENA'"))
    }
}
