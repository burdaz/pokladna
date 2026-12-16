package cz.ok3nko.pokladna.cas

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import cz.ok3nko.pokladna.staveet.StavEetViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NastaveniCasuTest {
    private class FakeSpousteci(
        override val lzeOtevrit: Boolean = true,
        override val navod: NavodCasu = NavodCasu.ANDROID,
        private val vysledek: Boolean = true,
    ) : SpousteciNastaveni {
        var otevreno = 0

        override fun otevriNastaveniCasu(): Boolean {
            otevreno++
            return vysledek
        }
    }

    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<List<Predvolba>> = MutableStateFlow(p.toList())
    }

    private fun TestScope.prodej(s: SpousteciNastaveni?, predvolby: List<Predvolba> = emptyList()): ProdejViewModel {
        val zdroj = FakeZdroj(FakeJadro())
        return ProdejViewModel(
            zdroj,
            ProdejRelace(zdroj, backgroundScope),
            Predvolby(*predvolby.toTypedArray()),
            object : NastaveniProdeje {
                override val vychoziPopis = "Zboží"
            },
            spoustec = s,
        )
    }

    @Test
    fun androidMaTlacitkoABezNavodu() {
        val o = OvladaniNastaveniCasu(FakeSpousteci())
        assertEquals(NastaveniCasuUi(tlacitko = true, navod = null), o.ui.value)
    }

    @Test
    fun tlacitkoVolaOtevreniAPriUspechuNavodNeukaze() {
        val f = FakeSpousteci()
        val o = OvladaniNastaveniCasu(f)
        o.otevri()
        assertEquals(1, f.otevreno)
        assertEquals(NastaveniCasuUi(tlacitko = true, navod = null), o.ui.value)
    }

    @Test
    fun priNeuspechuSeUkazeNavodATlacitkoZustane() {
        val f = FakeSpousteci(vysledek = false)
        val o = OvladaniNastaveniCasu(f)
        o.otevri()
        assertEquals(1, f.otevreno)
        assertEquals(NastaveniCasuUi(tlacitko = true, navod = NavodCasu.ANDROID), o.ui.value)
    }

    @Test
    fun iosJenNavodBezTlacitka() {
        val o = OvladaniNastaveniCasu(FakeSpousteci(lzeOtevrit = false, navod = NavodCasu.IOS, vysledek = false))
        assertEquals(NastaveniCasuUi(tlacitko = false, navod = NavodCasu.IOS), o.ui.value)
    }

    @Test
    fun bezLauncheruJenNavod() {
        val o = OvladaniNastaveniCasu(null)
        assertFalse(o.ui.value.tlacitko)
        assertEquals(NavodCasu.ANDROID, o.ui.value.navod)
    }

    @Test
    fun prodejViewModelPredaAkciALaunchera() = testVm {
        val f = FakeSpousteci(vysledek = false)
        val vm = prodej(f)
        assertTrue(vm.uiState.value.nastaveniCasu.tlacitko)
        vm.nastavitCas()
        assertEquals(1, f.otevreno)
        assertEquals(NavodCasu.ANDROID, vm.uiState.value.nastaveniCasu.navod)
    }

    @Test
    fun stavEetViewModelPredaAkciALaunchera() = testVm {
        val f = FakeSpousteci(vysledek = false)
        val z = FakeZdroj(FakeJadro())
        val vm = StavEetViewModel(z, SestaveniInfo(overeneProTest(true)), RucniOdeslani(z, backgroundScope), f)
        assertTrue(vm.uiState.value.nastaveniCasu.tlacitko)
        vm.nastavitCas()
        assertEquals(1, f.otevreno)
        assertEquals(NavodCasu.ANDROID, vm.uiState.value.nastaveniCasu.navod)
    }

    @Test
    fun predvolbySheetSeOtevreAZavre() = testVm {
        val med = Predvolba(1, "Med", Halere(18_000))
        val vm = prodej(null, listOf(med))
        assertFalse(vm.uiState.value.predvolbyVse)
        vm.otevriPredvolby()
        assertTrue(vm.uiState.value.predvolbyVse)
        vm.zavriPredvolby()
        assertFalse(vm.uiState.value.predvolbyVse)
    }

    @Test
    fun tuknutiNaPredvolbuZavreSheet() = testVm {
        val med = Predvolba(1, "Med", Halere(18_000))
        val vm = prodej(null, listOf(med))
        vm.otevriPredvolby()
        vm.pridejPredvolbu(med)
        assertFalse(vm.uiState.value.predvolbyVse)
        assertEquals(1, vm.uiState.value.kosik.size)
    }
}
