package cz.ok3nko.pokladna.start

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class StartViewModelTest {
    private fun vm(z: FakeZdroj, ladici: Boolean = true) = StartViewModel(z, SestaveniInfo(overeneProTest(ladici)))

    @Test
    fun neotevrenoJeNacitamVPgIVProdukci() = testVm {
        assertEquals(StartStav.Nacitam, vm(FakeZdroj()).stav.value)
        assertEquals(StartStav.Nacitam, vm(FakeZdroj(), ladici = false).stav.value)
        assertEquals(StartStav.Nacitam, vm(FakeZdroj(StavJadra.Otevira)).stav.value)
    }

    @Test
    fun produkceBezDbJeOnboarding() = testVm {
        assertEquals(StartStav.Onboarding, vm(FakeZdroj(StavJadra.ZadnaDb), ladici = false).stav.value)
    }

    @Test
    fun produkceSDbBezPokladnyJeOnboardingSPokladnouProdej() = testVm {
        val bez = FakeJadro().also { it.cteniPokladny = CtenaPokladna.Zadna }
        assertEquals(StartStav.Onboarding, vm(FakeZdroj(bez), ladici = false).stav.value)
        assertEquals(StartStav.Prodej, vm(FakeZdroj(FakeJadro()), ladici = false).stav.value)
    }

    @Test
    fun produkceChybaOtevreniJeKartaEvidenceNikdyOnboarding() = testVm {
        val chyba = FakeZdroj(StavJadra.Chyba(OtevreniVysledek.ChybaIo(1)))
        assertEquals(StartStav.Evidence(DruhChybyEvidence.CHYBA_IO, "1"), vm(chyba, ladici = false).stav.value)
        val nedostupna = FakeJadro().also { it.cteniPokladny = CtenaPokladna.Nedostupna }
        assertEquals(StartStav.BlokaceDb, vm(FakeZdroj(nedostupna), ladici = false).stav.value)
    }

    @Test
    fun zadnaDbVPgJeFailClosedKartaNeOnboarding() = testVm {
        assertEquals(
            StartStav.Evidence(DruhChybyEvidence.OBECNA, "Chybi"),
            vm(FakeZdroj(StavJadra.ZadnaDb), ladici = true).stav.value,
        )
    }

    @Test
    fun otevrenoBezPokladnyJeOnboarding() = testVm {
        val j = FakeJadro().also { it.cteniPokladny = CtenaPokladna.Zadna }
        assertEquals(StartStav.Onboarding, vm(FakeZdroj(j)).stav.value)
    }

    @Test
    fun otevrenoSPokladnouJeProdej() = testVm {
        assertEquals(StartStav.Prodej, vm(FakeZdroj(FakeJadro())).stav.value)
    }

    @Test
    fun chybaCteniNeniOnboarding() = testVm {
        val j = FakeJadro().also { it.cteniPokladny = CtenaPokladna.Nedostupna }
        assertEquals(StartStav.BlokaceDb, vm(FakeZdroj(j)).stav.value)
    }

    @Test
    fun chybaEvidenceMapovani() = testVm {
        fun druh(v: OtevreniVysledek) = assertIs<StartStav.Evidence>(vm(FakeZdroj(StavJadra.Chyba(v))).stav.value).druh
        assertEquals(DruhChybyEvidence.NEDOSTUPNA_DO_ODEMCENI, druh(OtevreniVysledek.NedostupnaDoOdemceni))
        assertEquals(DruhChybyEvidence.POSKOZENA, druh(OtevreniVysledek.Poskozena("x", true)))
        assertEquals(DruhChybyEvidence.CHYBA_IO, druh(OtevreniVysledek.ChybaIo(5)))
        assertEquals(DruhChybyEvidence.NOVEJSI_SCHEMA, druh(OtevreniVysledek.NovejsiSchema(9)))
        assertEquals(DruhChybyEvidence.MIGRACE_SELHALA, druh(OtevreniVysledek.MigraceSelhala(1, 2)))
        assertEquals(DruhChybyEvidence.OBECNA, druh(OtevreniVysledek.NeocekavanaChyba("X")))
    }

    @Test
    fun chybaIoMaKodAPoskozenaNemaCestu() = testVm {
        val io = assertIs<StartStav.Evidence>(vm(FakeZdroj(StavJadra.Chyba(OtevreniVysledek.ChybaIo(7)))).stav.value)
        assertEquals("7", io.kod)
        val p = assertIs<StartStav.Evidence>(
            vm(FakeZdroj(StavJadra.Chyba(OtevreniVysledek.Poskozena("/cesta/soubor.db", true)))).stav.value,
        )
        assertEquals(null, p.kod)
    }

    @Test
    fun reakceNaZmenuStavu() = testVm {
        val z = FakeZdroj()
        val v = vm(z)
        assertEquals(StartStav.Nacitam, v.stav.value)
        z.stavFlow.value = StavJadra.Otevreno(FakeJadro())
        assertEquals(StartStav.Prodej, v.stav.value)
    }
}
