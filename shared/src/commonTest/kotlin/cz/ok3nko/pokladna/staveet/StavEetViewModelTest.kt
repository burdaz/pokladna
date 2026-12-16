@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.staveet

import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.NapovedaCasu
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StavEetViewModelTest {
    private val klid = TestovaciTovarny.stavFronty { it.copy(posledniPrijeti = 100) }

    private fun TestScope.vm(j: FakeJadro): StavEetViewModel {
        val z = FakeZdroj(j)
        return StavEetViewModel(
            z,
            SestaveniInfo(overeneProTest(true)),
            RucniOdeslani(z, backgroundScope),
            relace = ProdejRelace(z, backgroundScope),
        )
    }

    @Test
    fun akcePodleBlokace() {
        assertEquals(listOf(AkceBlokace.SDILET_LOG), akceBlokace(Blokace.PROSTREDI_NEPOVOLENO))
        assertEquals(listOf(AkceBlokace.IMPORTOVAT_CERTIFIKAT), akceBlokace(Blokace.CERT_NEPOUZITELNY))
        assertEquals(
            listOf(AkceBlokace.ZKUSIT_ZNOVU, AkceBlokace.IMPORTOVAT_CERTIFIKAT),
            akceBlokace(Blokace.PODPIS),
        )
        assertEquals(
            listOf(AkceBlokace.ZKUSIT_ZNOVU, AkceBlokace.IMPORTOVAT_CERTIFIKAT, AkceBlokace.AKTUALIZOVAT_APLIKACI),
            akceBlokace(Blokace.CERTIFIKAT_ODMITNUT),
        )
        assertEquals(
            listOf(AkceBlokace.AKTUALIZOVAT_APLIKACI, AkceBlokace.ZKUSIT_ZNOVU),
            akceBlokace(Blokace.ODPOVED_PROSTREDI),
        )
        assertTrue(AkceBlokace.SDILET_LOG in akceBlokace(Blokace.SYSTEMOVA))
        assertEquals(listOf(AkceBlokace.ZKUSIT_ZNOVU), akceBlokace(Blokace.EIC))
    }

    @Test
    fun blokaceSeRadiPodlePrioritySTextem() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = klid.copy(
            blokace = setOf(Blokace.EIC, Blokace.PODPIS),
            podpisAutomatPo = 1_800_000_000,
        )
        val st = vm(j).uiState.value
        assertEquals(listOf(Blokace.PODPIS, Blokace.EIC), st.blokace.map { it.blokace })
        assertEquals(ChipFronty.ZasahNutny, st.chip)
        assertEquals(1_800_000_000L, st.blokace.first().podpisAutomatPo)
    }

    @Test
    fun odeslatNyniPravidla() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        assertFalse(v.uiState.value.odeslatNyni) // nic nečeká
        j.fronta.stavFlow.value = klid.copy(cekajici = 2)
        assertTrue(v.uiState.value.odeslatNyni)
        j.fronta.stavFlow.value = klid.copy(cekajici = 2, aktivni = AktivitaFronty.Bezi)
        assertFalse(v.uiState.value.odeslatNyni)
        j.fronta.stavFlow.value = klid.copy(cekajici = 2, opakovana8 = 1)
        assertFalse(v.uiState.value.odeslatNyni)
    }

    @Test
    fun odeslatNyniVolaRucneACooldown() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = klid.copy(cekajici = 1)
        val v = vm(j)
        v.odeslatNyni()
        assertEquals(listOf(Spoustec.RUCNE), j.fronta.zpracuj)
        assertFalse(v.uiState.value.odeslatNyni)
        testScheduler.advanceTimeBy(30_500)
        assertTrue(v.uiState.value.odeslatNyni)
    }

    @Test
    fun zasahVolaUvolnitBlokaci() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = klid.copy(blokace = setOf(Blokace.PODPIS))
        val v = vm(j)
        v.zkusitZnovu(Blokace.PODPIS)
        assertEquals(listOf(Blokace.PODPIS), j.fronta.uvolnene)
        assertEquals(VysledekAkce.ZASAH_OK, v.uiState.value.akce.vysledek)
    }

    @Test
    fun vBudoucnostiAHodiny() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = klid.copy(vBudoucnosti = 3)
        j.casFlow.value = StavCasu(PasmoCasu.VAROVANI, 3_600, 5, true, false, false, null, emptySet())
        val st = vm(j).uiState.value
        assertEquals(3, st.fronta?.vBudoucnosti)
        assertEquals(NapovedaCasu.CeleHodiny(1), st.napovedaCasu)
    }

    @Test
    fun bezJadraPrazdnyStav() = testVm {
        val z = FakeZdroj()
        val v = StavEetViewModel(
            z,
            SestaveniInfo(overeneProTest(true)),
            RucniOdeslani(z, backgroundScope),
            relace = ProdejRelace(z, backgroundScope),
        )
        assertNull(v.uiState.value.fronta)
        assertEquals(ChipFronty.Neznamy, v.uiState.value.chip)
    }
}
