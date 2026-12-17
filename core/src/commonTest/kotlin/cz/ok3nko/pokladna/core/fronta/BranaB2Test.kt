@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** docs/28 kap. 10.3: B-2 jako 3. vrstva v core (BranaB2CoreTest), vazba na ověření podpisu (BranaB2VazbaTest). */
class BranaB2Test {
    private val uuid = "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b"
    private val prijatoProd = OdeslaniVysledek(
        EetResult.Prijato(
            "aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-01",
            uuid,
            1_800_000_000,
            false,
            emptyList(),
            false,
            200,
            null,
        ),
        10,
        100,
    )

    /**
     * Fáze 5 (docs/37 kap. 13): produkční DB bez testovacího háku brány – brána B-2 otevřená. Pasivní fronta (dávky
     * jen na výslovné `zpracuj`) se zdrojem `{ true }`, aby byl výsledek deterministický: první spouštěč odešle obě
     * čekající tržby a potvrdí je, každý spouštěč skončí `Hotovo` (žádný `PROSTREDI_NEPOVOLENO`). Skutečný zdroj
     * hlídá [produkcePrvniPokusSeSkutecnymZdrojem]; logiku zavřené brány `vyhodnotPro`/`overeniPovolenoPro`
     * s výslovnými hodnotami (`BackoffLhutyTest`, `OvereniSpojeniTest`).
     */
    @Test
    fun produkceOtevrenaProVsechnySpoustece() = sCore { a ->
        assertFalse(NastaveniFronty().branaB2OtevrenaTest)
        val f = FrontaTest(a, PRODUKCE)
        val n = NastaveniFronty(pasivni = true, zdrojOvereni = ZdrojOvereniPodpisu { true })
        val c = f.otevri(trzeb = 2, nastaveni = n) { t -> t.odmitni(t.trzba()) } // + jedna ODMITNUTA (fixture)
        assertEquals(null, c.frontaImpl.politika())
        val vysledky = Spoustec.entries.associateWith { s -> realne { c.fronta.zpracuj(s) } }
        assertEquals(Spoustec.entries.associateWith { VysledekDavky.Hotovo }, vysledky)
        assertEquals(2, f.odesilac.pocet) // obě CEKA v první dávce, další spouštěče nemají co odeslat
        assertEquals(1, f.eet.tovarna.vytvoreni.load())
        assertEquals(2L, c.pocet("SELECT count(*) FROM trzba WHERE stav_eet = 'POTVRZENA'"))
        // uvolnění PROSTREDI_NEPOVOLENO zásahem nejde ani po otevření (typ blokace, ne stav brány)
        assertEquals(ZasahVysledek.NelzeUvolnit, realne { c.fronta.uvolnitBlokaci(Blokace.PROSTREDI_NEPOVOLENO) })
        c.stavRady.dokonci()
    }

    /**
     * Výchozí nastavení fronty (bez háku, skutečný zdroj `zdrojOvereniPro(PRODUKCE)`): první pokus po prodeji není
     * blokovaný, odesílač i podepisovač vzniknou; fake odpověď bez ověřeného podpisu se nepotvrdí (fail-closed).
     */
    @Test
    fun produkcePrvniPokusSeSkutecnymZdrojem() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 0)
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.pocet("SELECT count(*) FROM pokus_odeslani WHERE duvod = 'PODPIS_NEOVEREN'") >= 1L }
        assertTrue(c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isEmpty())
        assertFalse(Blokace.PROSTREDI_NEPOVOLENO in c.fronta.stav.value.blokace)
        assertEquals(1, f.eet.tovarna.vytvoreni.load())
        assertTrue(f.eet.klice.podpisu.load() >= 1)
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba WHERE stav_eet = 'POTVRZENA'"))
    }

    /** Tripwire (a): výchozí zdroj je fail-closed – nahrazení `{ true }` test shodí. */
    @Test
    fun vychoziZdrojJeFailClosed() {
        val vstupy = listOf(
            prijatoProd,
            OdeslaniVysledek(EetResult.Nedoruceno(DuvodNedoruceni.SIT, "x", null, null), 0, 0),
            OdeslaniVysledek(EetResult.SoapFault(DruhFaultu.SERVER, "s", "x", 500, null), 0, 0),
        )
        for (o in vstupy) assertTrue(ZdrojOvereniPodpisu.VYCHOZI.overeno(o) != true)
        assertTrue(ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE).overeno(prijatoProd) != true)
    }

    /**
     * Tripwire (b), nepodmíněně (docs/37 kap. 8.2, kap. 13 bod 6): brána B-2 je otevřená (obě konstanty `true`) a
     * produkce dostane jiný než výchozí zdroj, který podvržený `Prijato` bez platného podpisu i `Overen` s jinými
     * hodnotami než `Prijato` odmítne.
     */
    @Test
    fun otevrenaBranaVyzadujeSkutecnyZdroj() {
        assertTrue(OVERENI_PODPISU_ODPOVEDI)
        assertTrue(PolitikaProstredi.OSTRY_PROVOZ_CORE)
        assertEquals(null, PolitikaProstredi.vyhodnot(PRODUKCE, RezimDb.PLNY))
        val z = ZdrojOvereniPodpisu.zdrojOvereniPro(PRODUKCE)
        assertNotSame(ZdrojOvereniPodpisu.VYCHOZI, z)
        assertEquals(false, z.overeno(prijatoProd)) // výchozí podpis (NEPROVEDENO)
        val r = prijatoProd.result as EetResult.Prijato
        val overenJinde = OdeslaniVysledek(r.copy(podpis = OdpovedPgVektor.overen), 10, 100)
        assertEquals(false, z.overeno(overenJinde))
        // kontrola (op 4): týž `Overen` se shodnými hodnotami zdroj přijme – `false` výše je jen nesouhlas hodnot
        val pravy = OdpovedPgVektor.prijato(PLAYGROUND)
        assertEquals(true, z.overeno(OdpovedPgVektor.vysledek(pravy)))
        assertEquals(true, z.overeno(OdpovedPgVektor.vysledek(pravy.copy(podpis = OdpovedPgVektor.overen))))
    }

    @Test
    fun klasifikaceVProdukciVyzadujeOverenyPodpis() {
        for (o in listOf(null, false)) {
            val v = assertIs<Vysledek.Neplatna>(Klasifikace.vyhodnot(prijatoProd, uuid, PRODUKCE, o))
            assertEquals(DuvodPokusu.PODPIS_NEOVEREN, v.duvod)
        }
        assertIs<Vysledek.Prijato>(Klasifikace.vyhodnot(prijatoProd, uuid, PRODUKCE, true))
    }

    /** ZdrojOvereniTest: hodnota zdroje dojde beze změny do klasifikace i do `pokus_odeslani.podpis_overen`. */
    private fun zdroj(hodnota: Boolean?, ocekavano: String) = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(zdrojOvereni = ZdrojOvereniPodpisu { hodnota }))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|$ocekavano"), c.driver.radky("SELECT stav, podpis_overen FROM pokus_odeslani", 2))
    }

    @Test
    fun zdrojOvereniTrue() = zdroj(true, "1")

    @Test
    fun zdrojOvereniFalse() = zdroj(false, "0")

    @Test
    fun zdrojOvereniNull() = zdroj(null, "∅")

    @Test
    fun pgPodpisNevyzaduje() {
        val o = OdeslaniVysledek(
            EetResult.Prijato("aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-ff", uuid, 1, true, emptyList(), false, 200, null),
            1,
            1,
        )
        assertIs<Vysledek.Prijato>(Klasifikace.vyhodnot(o, uuid, PLAYGROUND, null))
    }
}
