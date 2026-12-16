package cz.ok3nko.pokladna.prodej

import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Opravy po ručním průchodu a review: volná částka jako řádek, jednorázová událost, zrušení VM během prodeje. */
class ProdejViewModelOpravyTest {
    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))
    private val popis = object : NastaveniProdeje {}

    private fun TestScope.sestav(j: FakeJadro = FakeJadro()): Triple<ProdejViewModel, ProdejRelace, FakeJadro> {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(zdroj, relace, Predvolby(med), popis, vychoziPopisZdroj = { "Zboží" })
        return Triple(vm, relace, j)
    }

    private fun ProdejViewModel.zadej(c: String) = c.forEach { cislice(it) }

    @Test
    fun volnaCastkaJeRadekSVychozimPopisem() = testVm {
        val (vm, _, _) = sestav()
        vm.pridejPredvolbu(med)
        vm.zadej("50")
        val radky = vm.uiState.value.kosik
        assertEquals(2, radky.size)
        assertTrue(radky.last().volna)
        assertEquals("Zboží", radky.last().nazev)
        assertEquals(Halere(23_000), vm.uiState.value.celkem)
        // odebrání volné částky smaže vstup, předvolba zůstane
        vm.odeberJednotku(1)
        assertEquals("", vm.uiState.value.vstup)
        assertEquals(1, vm.uiState.value.kosik.size)
    }

    @Test
    fun celkemJeSouctemPolozek() = testVm {
        val (vm, _, j) = sestav()
        vm.pridejPredvolbu(med)
        vm.zadej("20")
        vm.otevriHotove()
        vm.potvrditHotove()
        assertEquals(1, j.prodej.pocetProdeju)
        assertEquals(Halere(20_000), (vm.uiState.value.stavProdeje as StavProdeje.Hotovo).celkem)
    }

    @Test
    fun potvrzeniSeOtevreJednouPriPrechoduProbihaHotovo() = testVm {
        val (vm, relace, j) = sestav()
        val ids = mutableListOf<Long>()
        backgroundScope.launch { vm.otevreniPotvrzeni.collect { ids += it } }
        j.prodej.brana = CompletableDeferred()
        vm.zadej("100")
        vm.otevriHotove()
        vm.potvrditHotove()
        assertTrue(ids.isEmpty())
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L), ids)
        // po návratu do popředí se událost znovu nevyšle
        relace.novy()
        runCurrent()
        assertEquals(listOf(1L), ids)
    }

    @Test
    fun zruseniViewModeluBehemProbihaProdejNezrusi() = testVm {
        val (vm, relace, j) = sestav()
        j.prodej.brana = CompletableDeferred()
        vm.zadej("100")
        vm.otevriHotove()
        vm.potvrditHotove()
        assertEquals(StavProdeje.Probiha(), relace.stav.value)
        vm.viewModelScope.cancel() // zavření obrazovky
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        assertIs<StavProdeje.Hotovo>(relace.stav.value)
        assertEquals(1, j.prodej.pocetProdeju)
    }
}
