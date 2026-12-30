package cz.ok3nko.pokladna.start

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.zkouska.SouboryProdukce
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class StartViewModelTest {
    private fun vm(z: FakeZdroj, soubory: SouboryProdukce = SouboryProdukce { error("dotaz na soubory") }) =
        StartViewModel(z, soubory)

    @Test
    fun neotevrenoJeNacitam() = testVm {
        assertEquals(StartStav.Nacitam, vm(FakeZdroj()).stav.value)
        assertEquals(StartStav.Nacitam, vm(FakeZdroj(StavJadra.Otevira)).stav.value)
    }

    @Test
    fun produkceBezDbJeOnboarding() = testVm {
        assertEquals(StartStav.Onboarding, vm(FakeZdroj(StavJadra.ZadnaDb())).stav.value)
        assertEquals(StartStav.Onboarding, vm(FakeZdroj(StavJadra.ZadnaDb(odlozene = true))).stav.value)
    }

    @Test
    fun produkceChybaOtevreniJeKartaEvidenceNikdyOnboarding() = testVm {
        val chyba = FakeZdroj(StavJadra.Chyba(OtevreniVysledek.ChybaIo(1)))
        assertEquals(StartStav.Evidence(DruhChybyEvidence.CHYBA_IO, "1"), vm(chyba).stav.value)
    }

    @Test
    fun nepovolenaDbJeKartaOstryProvozNedostupnyNeNacitam() = testVm {
        val z = FakeZdroj(StavJadra.Chyba(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb")))
        assertEquals(StartStav.JenZkouska, vm(z) { false }.stav.value)
        // zbylé produkční soubory nebo nejistota: klidná nabídka zkoušky by zakryla neodeslané tržby
        for (jsou in listOf(true, null)) {
            val stav = vm(z) { jsou }.stav.value
            assertEquals(StartStav.Evidence(DruhChybyEvidence.OSTRY_PROVOZ_NEDOSTUPNY, null), stav, "$jsou")
        }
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

    /** Pokladnu založí nastavení beze změny DB: [StartViewModel.stav] zůstane, čerstvé čtení ji vidí. */
    @Test
    fun pokladnaZalozenaNastavenimSeNajdeCerstvymCtenim() = testVm {
        val j = FakeJadro().also { it.cteniPokladny = CtenaPokladna.Zadna }
        val v = vm(FakeZdroj(j))
        assertEquals(false, v.pokladnaExistuje())
        j.cteniPokladny = FakeJadro().cteniPokladny
        assertEquals(StartStav.Onboarding, v.stav.value)
        assertEquals(true, v.pokladnaExistuje())
        assertEquals(false, vm(FakeZdroj(StavJadra.ZadnaDb())).pokladnaExistuje())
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
