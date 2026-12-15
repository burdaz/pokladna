package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** docs/29 kap. 1.1–1.2: vzorec, znaménko, zaokrouhlení, každý důvod zahození na hraně. */
class VypocetMereniTest {
    private fun zmer(p: PrijetiFs, instance: cz.ok3nko.eet.api.EetEnvironment = PLAYGROUND) =
        VypocetCasu.zmer(p, instance)

    private fun zahozeno(p: PrijetiFs, instance: cz.ok3nko.eet.api.EetEnvironment = PLAYGROUND): DuvodZahozeni =
        assertIs<Mereni.Zahozene>(zmer(p, instance)).duvod

    @Test
    fun znamenkoKladnaOdchylkaJeHodinyNapred() {
        // zařízení ukazuje TED, FS TED − 100 s → hodiny napřed o 100 s
        val m = assertIs<Mereni.Platne>(zmer(prijeti(datPrij = TED - 100)))
        assertEquals(100_000, m.odchylkaMs)
        assertEquals(1_000, m.nejistotaMs)
        // zařízení pozadu
        assertEquals(-100_000, assertIs<Mereni.Platne>(zmer(prijeti(datPrij = TED + 100))).odchylkaMs)
    }

    @Test
    fun stredPozadavkuZMonotonnichHodin() {
        // trvání 1 s: střed 500 ms za odesláním, nejistota 500 + 1 000 ms
        val m = assertIs<Mereni.Platne>(zmer(prijeti(datPrij = TED - 10, trvaniMs = 1_000)))
        assertEquals(10_500, m.odchylkaMs)
        assertEquals(1_500, m.nejistotaMs)
        assertEquals((TED - 10) * 1000 + 500, m.kotva.casFsMs)
        assertEquals(100_000 + 500, m.kotva.monoMs)
    }

    @Test
    fun vychodiBodJeTedOdeslaniNeDatOdesl() {
        // zpráva po `priprav` čekala 45 s: dat_odesl je starší, do výpočtu nevstupuje
        val a = assertIs<Mereni.Platne>(zmer(prijeti(datPrij = TED - 5)))
        val b = assertIs<Mereni.Platne>(zmer(prijeti(datPrij = TED - 5, datOdesl = TED - 45)))
        assertEquals(a.odchylkaMs, b.odchylkaMs)
    }

    @Test
    fun zaokrouhleniPolovinouOdNuly() {
        assertEquals(1, VypocetCasu.divZ(1, 2))
        assertEquals(-1, VypocetCasu.divZ(-1, 2))
        assertEquals(0, VypocetCasu.divZ(499, 1000))
        assertEquals(1, VypocetCasu.divZ(500, 1000))
        assertEquals(-1, VypocetCasu.divZ(-500, 1000))
        assertEquals(0, VypocetCasu.divZ(-499, 1000))
        assertEquals(0, VypocetCasu.divZ(0, 1000))
    }

    @Test
    fun trvani22000AHranice() {
        assertIs<Mereni.Platne>(zmer(prijeti(trvaniMs = 22_000, tedOdpovedi = TED + 22)))
        assertEquals(DuvodZahozeni.TRVANI, zahozeno(prijeti(trvaniMs = 22_001, tedOdpovedi = TED + 22)))
    }

    @Test
    fun skokBehemPozadavku2000AHranice() {
        // |(tedOdpovedi − tedOdeslani)·1000 − trvani| = 2 000 ještě platí, 2 001 ne
        assertIs<Mereni.Platne>(zmer(prijeti(trvaniMs = 1_000, tedOdpovedi = TED + 3)))
        assertEquals(DuvodZahozeni.SKOK_BEHEM_POZADAVKU, zahozeno(prijeti(trvaniMs = 999, tedOdpovedi = TED + 3)))
        // skok zpět
        assertEquals(DuvodZahozeni.SKOK_BEHEM_POZADAVKU, zahozeno(prijeti(trvaniMs = 0, tedOdpovedi = TED - 3)))
    }

    @Test
    fun monoZpet() {
        assertEquals(DuvodZahozeni.MONO_ZPET, zahozeno(prijeti(trvaniMs = -1)))
    }

    @Test
    fun rozsah() {
        assertEquals(DuvodZahozeni.ROZSAH, zahozeno(prijeti(datPrij = 0)))
        assertEquals(DuvodZahozeni.ROZSAH, zahozeno(prijeti(datPrij = VypocetCasu.ROZSAH_OD_S - 1)))
        assertIs<Mereni.Platne>(zmer(prijeti(datPrij = VypocetCasu.ROZSAH_OD_S)))
        assertEquals(DuvodZahozeni.ROZSAH, zahozeno(prijeti(datPrij = VypocetCasu.ROZSAH_DO_S)))
        assertEquals(DuvodZahozeni.ROZSAH, zahozeno(prijeti(tedOdeslani = 0, tedOdpovedi = 0)))
        assertEquals(DuvodZahozeni.ROZSAH, zahozeno(prijeti(monoOdeslani = -5)))
    }

    @Test
    fun opakovaniAProstredi() {
        assertEquals(DuvodZahozeni.OPAKOVANI, zahozeno(prijeti(prvni = false)))
        assertEquals(DuvodZahozeni.PROSTREDI, zahozeno(prijeti(prostredi = PLAYGROUND), instance = PRODUKCE))
        assertEquals(DuvodZahozeni.PROSTREDI, zahozeno(prijeti(prostredi = PRODUKCE), instance = PLAYGROUND))
    }

    @Test
    fun podpisJenVProdukciFailClosed() {
        assertEquals(DuvodZahozeni.PODPIS, zahozeno(prijeti(prostredi = PRODUKCE, podpis = null), PRODUKCE))
        assertEquals(DuvodZahozeni.PODPIS, zahozeno(prijeti(prostredi = PRODUKCE, podpis = false), PRODUKCE))
        assertIs<Mereni.Platne>(zmer(prijeti(prostredi = PRODUKCE, podpis = true), PRODUKCE))
        // PLAYGROUND podpis nevyžaduje (přijaté riziko)
        assertIs<Mereni.Platne>(zmer(prijeti(prostredi = PLAYGROUND, podpis = null)))
    }

    @Test
    fun konstantyVazbyNaLabelPravidla4() {
        assertEquals(12_000, VypocetCasu.MAX_NEJISTOTA_MS)
        assertEquals(287, VypocetCasu.MEZ_DB_S)
    }
}
