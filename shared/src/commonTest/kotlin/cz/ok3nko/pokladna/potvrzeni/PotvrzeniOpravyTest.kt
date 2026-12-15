package cz.ok3nko.pokladna.potvrzeni

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Opravy po review: Odeslat nyní jen u čekání bez blokace (K8), varování FS 4 a 5, sdílený cooldown (O4). */
class PotvrzeniOpravyTest {
    private fun ceka(pokusu: Int = 2, lhuta: Lhuta = Lhuta.OK) =
        StavEetTrzby.Ceka(pokusu, null, null, null, false, null, lhuta, false)

    private fun TestScope.sestav(j: FakeJadro = FakeJadro()): Pair<PotvrzeniViewModel, FakeJadro> {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        j.prodej.prodej = ProdejVysledek.Ok(hotova(1))
        relace.prodejHotove(listOf(polozka(450)), Halere(45_000))
        runCurrent()
        val rucne = RucniOdeslani(zdroj, backgroundScope)
        return PotvrzeniViewModel(1, zdroj, relace, SestaveniInfo(overeneProTest(true)), rucne) to j
    }

    @Test
    fun odeslatNyniJenBezBlokaceAMimo48h() = testVm {
        val (vm, j) = sestav()
        j.fronta.trzba(1).value = ceka()
        assertTrue(vm.uiState.value.odeslatNyniDostupne)
        j.fronta.trzba(1).value = ceka(lhuta = Lhuta.VAROVANI_24H)
        assertTrue(vm.uiState.value.odeslatNyniDostupne)
        j.fronta.trzba(1).value = ceka(lhuta = Lhuta.KRITICKE_48H)
        assertFalse(vm.uiState.value.odeslatNyniDostupne)
        j.fronta.trzba(1).value = ceka()
        j.fronta.stavFlow.value = StavFronty.POCATECNI.copy(blokace = setOf(Blokace.PODPIS))
        assertFalse(vm.uiState.value.odeslatNyniDostupne)
    }

    @Test
    fun varovaniFsKod4A5SeDostanouDoStavuABranAutoZavreni() = testVm {
        val (vm, j) = sestav()
        j.fronta.trzba(1).value = StavEetTrzby.Potvrzena(
            "ab12",
            1,
            listOf(VarovaniFs(4, "napřed"), VarovaniFs(5, "datum")),
        )
        assertEquals(listOf(4, 5), vm.uiState.value.varovaniFs.map { it.kod })
        assertNull(vm.uiState.value.zbyvaS)
    }

    @Test
    fun playgroundOznacenVeStavu() = testVm {
        val (vm, _) = sestav()
        assertTrue(vm.uiState.value.test)
    }
}
