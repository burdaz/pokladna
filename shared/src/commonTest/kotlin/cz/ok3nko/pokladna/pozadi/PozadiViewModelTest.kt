package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeFronta
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pruh v Prodeji, karta a přepínač displeje (docs/52 kap. 4.6, 4.6a; Q8 A, Q22 A). */
@OptIn(JenProTesty::class)
class PozadiViewModelTest {
    private class FakeStav(pocatek: StavPozadi = StavPozadi.DOSTUPNE) : StavPozadiPlatformy {
        val flow = MutableStateFlow(pocatek)
        override val stav: StateFlow<StavPozadi> = flow
    }

    private class FakeNezhasinani(override val dostupne: Boolean = true, var uspech: Boolean = true) :
        NezhasinaniDispleje {
        val flow = MutableStateFlow(false)
        val volani = mutableListOf<Boolean>()
        override val zapnuto: StateFlow<Boolean> = flow

        override suspend fun nastav(zapnuto: Boolean): Boolean {
            volani += zapnuto
            if (uspech) flow.value = zapnuto
            return uspech
        }
    }

    private object Predvolby : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(emptyList(), true))
    }

    private fun TestScope.prodej(fronta: FakeFronta, stav: StavPozadiPlatformy): ProdejViewModel {
        val zdroj = FakeZdroj(FakeJadro(fronta = fronta))
        return ProdejViewModel(
            zdroj,
            ProdejRelace(zdroj, backgroundScope),
            Predvolby,
            object : NastaveniProdeje {},
            stavPozadi = stav,
        )
    }

    private fun cekajici(n: Int): StavFronty = TestovaciTovarny.stavFronty { it.copy(cekajici = n) }

    @Test
    fun pruhJenPriOmezenemPozadiAProCekajiciTrzby() = testVm {
        val stav = FakeStav()
        val fronta = FakeFronta(cekajici(0))
        val vm = prodej(fronta, stav)
        assertFalse(vm.uiState.value.pruhPozadi)
        stav.flow.value = StavPozadi.OMEZENE
        assertFalse(vm.uiState.value.pruhPozadi, "omezené pozadí, ale nic nečeká")
        fronta.stavFlow.value = cekajici(2)
        assertTrue(vm.uiState.value.pruhPozadi)
        stav.flow.value = StavPozadi.DOSTUPNE
        assertFalse(vm.uiState.value.pruhPozadi, "pozadí dostupné")
    }

    @Test
    fun naAndroiduSePruhNikdyNeukaze() = testVm {
        val vm = prodej(FakeFronta(cekajici(5)), StavPozadiVzdyDostupne)
        assertFalse(vm.uiState.value.pruhPozadi)
        assertEquals(5, vm.uiState.value.cekajici)
    }

    /** Zavřená nebo neotevřená DB: o čekajících se neví, pruh se neukáže ani při omezeném pozadí. */
    @Test
    fun pruhBezOtevreneDbNeukaze() = testVm {
        val stav = FakeStav(StavPozadi.OMEZENE)
        val fronta = FakeFronta(cekajici(2))
        val zdroj = FakeZdroj()
        val vm = ProdejViewModel(
            zdroj,
            ProdejRelace(zdroj, backgroundScope),
            Predvolby,
            object : NastaveniProdeje {},
            stavPozadi = stav,
        )
        assertFalse(vm.uiState.value.pruhPozadi)
        assertEquals(0, vm.uiState.value.cekajici)
        zdroj.stavFlow.value = StavJadra.Otevreno(FakeJadro(fronta = fronta))
        assertTrue(vm.uiState.value.pruhPozadi)
        assertEquals(2, vm.uiState.value.cekajici)
        zdroj.stavFlow.value = StavJadra.Neotevreno
        assertFalse(vm.uiState.value.pruhPozadi, "po zavření DB pruh zmizí")
    }

    /** Pruh sleduje počet čekajících: po odeslání poslední tržby zmizí. */
    @Test
    fun pruhZmiziPoOdeslaniPosledni() = testVm {
        val fronta = FakeFronta(cekajici(1))
        val vm = prodej(fronta, FakeStav(StavPozadi.OMEZENE))
        assertTrue(vm.uiState.value.pruhPozadi)
        fronta.stavFlow.value = cekajici(0)
        assertFalse(vm.uiState.value.pruhPozadi)
    }

    @Test
    fun androidNicNeukazeKartaAniPrepinac() = testVm {
        val vm = PozadiViewModel(StavPozadiVzdyDostupne, NezhasinaniNedostupne, FakeZdroj(FakeJadro()))
        assertEquals(PozadiUiState(), vm.uiState.value)
        vm.nastavNezhasinani(true)
        assertFalse(vm.uiState.value.nezhasinaniZapnuto)
        assertFalse(vm.uiState.value.chybaUlozeni)
    }

    @Test
    fun iosKartaAPrepinacJsouVidetVychoziVypnuto() = testVm {
        val vm = PozadiViewModel(FakeStav(), FakeNezhasinani(), FakeZdroj(FakeJadro()))
        val s = vm.uiState.value
        assertTrue(s.karta)
        assertFalse(s.omezene)
        assertTrue(s.nezhasinaniDostupne)
        assertFalse(s.nezhasinaniZapnuto)
    }

    @Test
    fun kartaSeZvyraznujePriOmezenemPozadi() = testVm {
        val stav = FakeStav()
        val vm = PozadiViewModel(stav, FakeNezhasinani(), FakeZdroj(FakeJadro()))
        stav.flow.value = StavPozadi.OMEZENE
        assertTrue(vm.uiState.value.omezene)
        assertTrue(vm.uiState.value.karta)
    }

    @Test
    fun volbaSeUlozi() = testVm {
        val nez = FakeNezhasinani()
        val vm = PozadiViewModel(FakeStav(), nez, FakeZdroj(FakeJadro()))
        vm.nastavNezhasinani(true)
        assertEquals(listOf(true), nez.volani)
        assertTrue(vm.uiState.value.nezhasinaniZapnuto)
        assertFalse(vm.uiState.value.chybaUlozeni)
        vm.nastavNezhasinani(false)
        assertFalse(vm.uiState.value.nezhasinaniZapnuto)
    }

    @Test
    fun chybaUlozeniUkazeHlaseniAPriDalsiZmeneZmizi() = testVm {
        val nez = FakeNezhasinani(uspech = false)
        val vm = PozadiViewModel(FakeStav(), nez, FakeZdroj(FakeJadro()))
        vm.nastavNezhasinani(true)
        assertTrue(vm.uiState.value.chybaUlozeni)
        assertFalse(vm.uiState.value.nezhasinaniZapnuto, "volba se nezměnila")
        nez.uspech = true
        vm.nastavNezhasinani(true)
        assertFalse(vm.uiState.value.chybaUlozeni)
        assertTrue(vm.uiState.value.nezhasinaniZapnuto)
    }

    @Test
    fun bezPlatformniVolbyNeniCoUkladat() = testVm {
        val nez = FakeNezhasinani(dostupne = false)
        val vm = PozadiViewModel(FakeStav(), nez, FakeZdroj(FakeJadro()))
        vm.nastavNezhasinani(true)
        assertTrue(nez.volani.isEmpty())
        assertFalse(vm.uiState.value.nezhasinaniDostupne)
    }

    /** docs/54 Q13 A: bez otevřené evidence ani karta, ani přepínač (i s omezeným pozadím); po zavření zmizí. */
    @Test
    fun kartaAPrepinacJenSOtevrenouEvidenci() = testVm {
        val zdroj = FakeZdroj()
        val vm = PozadiViewModel(FakeStav(StavPozadi.OMEZENE), FakeNezhasinani(), zdroj)
        val zavreno = listOf(
            StavJadra.Neotevreno,
            StavJadra.Otevira,
            StavJadra.ZadnaDb(false),
            StavJadra.Chyba(OtevreniVysledek.NedostupnaDoOdemceni),
        )
        for (stav in zavreno) {
            zdroj.stavFlow.value = StavJadra.Otevreno(FakeJadro())
            assertTrue(vm.uiState.value.karta)
            assertTrue(vm.uiState.value.nezhasinaniDostupne)
            zdroj.stavFlow.value = stav
            assertFalse(vm.uiState.value.karta, "$stav")
            assertFalse(vm.uiState.value.nezhasinaniDostupne, "$stav")
        }
    }
}
