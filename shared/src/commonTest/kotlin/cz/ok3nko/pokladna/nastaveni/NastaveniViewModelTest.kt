package cz.ok3nko.pokladna.nastaveni

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.NastaveniProdejeDocasne
import cz.ok3nko.pokladna.prodej.NastaveniProdejeJadro
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NastaveniViewModelTest {
    private fun vm(ladici: Boolean = true, nastaveni: NastaveniProdeje = NastaveniProdejeDocasne()) =
        NastaveniViewModel(SestaveniInfo(overeneProTest(ladici = ladici)), nastaveni)

    private class Sestava(val jadro: FakeJadro, val nastaveni: NastaveniProdejeJadro, val vm: NastaveniViewModel)

    private fun TestScope.sestav(limit: Halere = Halere(100_000L)): Sestava {
        val jadro = FakeJadro().also { it.nastaveni.limitVratky = limit }
        val n = NastaveniProdejeJadro(FakeZdroj(jadro), backgroundScope)
        return Sestava(jadro, n, vm(nastaveni = n))
    }

    @Test
    fun diagnostikaDostupnaJenVLadicimSestaveni() = testVm {
        assertTrue(vm(ladici = true).uiState.value.diagnostikaDostupna)
        assertFalse(vm(ladici = false).uiState.value.diagnostikaDostupna)
    }

    @Test
    fun limitSeNactePriOtevreniJadra() = testVm {
        val s = sestav(Halere(250_000L))
        assertEquals(Halere(250_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun neotevreneJadroDavaVychoziLimit() = testVm {
        val n = NastaveniProdejeJadro(FakeZdroj(StavJadra.Neotevreno), backgroundScope)
        assertEquals(NastaveniProdeje.VYCHOZI_LIMIT_VRATKY, vm(nastaveni = n).uiState.value.limitVratky)
        assertEquals(ProdejVysledek.Nenakonfigurovano, n.nastavLimitVratkyBezDokladu(Halere(200_000L)))
    }

    @Test
    fun editaceZacneSAktualnimiKcAUlozi() = testVm {
        val s = sestav(Halere(250_000L))
        s.vm.zacniEditaciLimitu()
        assertEquals("2500", s.vm.uiState.value.editaceLimitu?.text)
        s.vm.zmenText("3 0a00")
        assertEquals("3000", s.vm.uiState.value.editaceLimitu?.text)
        s.vm.ulozLimit()
        assertEquals(listOf(Halere(300_000L)), s.jadro.nastaveni.ulozeneLimity)
        assertNull(s.vm.uiState.value.editaceLimitu)
        assertEquals(Halere(300_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun zruseniEditaceNicNeuklada() = testVm {
        val s = sestav()
        s.vm.zacniEditaciLimitu()
        s.vm.zmenText("5")
        s.vm.zrusEditaci()
        assertNull(s.vm.uiState.value.editaceLimitu)
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        assertEquals(Halere(100_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun prazdnePoleJeNeplatne() = testVm {
        val s = sestav()
        s.vm.zacniEditaciLimitu()
        s.vm.zmenText("")
        s.vm.ulozLimit()
        assertEquals(ChybaLimitu.NEPLATNE, s.vm.uiState.value.editaceLimitu?.chyba)
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        s.vm.zmenText("1")
        assertNull(s.vm.uiState.value.editaceLimitu?.chyba)
    }

    @Test
    fun mimoRozsahSeNeulozi() = testVm {
        val s = sestav()
        for (t in listOf("0", "1000001")) {
            s.vm.zacniEditaciLimitu()
            s.vm.zmenText(t)
            s.vm.ulozLimit()
            assertEquals(ChybaLimitu.MIMO_ROZSAH, s.vm.uiState.value.editaceLimitu?.chyba, t)
        }
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        assertEquals(Halere(100_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun hranicniHodnotyJsouPlatne() = testVm {
        val s = sestav()
        for (t in listOf("1", "1000000")) {
            s.vm.zacniEditaciLimitu()
            s.vm.zmenText(t)
            s.vm.ulozLimit()
            assertNull(s.vm.uiState.value.editaceLimitu, t)
        }
        assertEquals(listOf(Halere(100L), Halere(100_000_000L)), s.jadro.nastaveni.ulozeneLimity)
    }

    @Test
    fun chybaCoreZustaneVEditaci() = testVm {
        val s = sestav()
        s.jadro.nastaveni.nastavLimitVysledek = ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        s.vm.zacniEditaciLimitu()
        s.vm.ulozLimit()
        assertEquals(ChybaLimitu.MIMO_ROZSAH, s.vm.uiState.value.editaceLimitu?.chyba)
        s.jadro.nastaveni.nastavLimitVysledek = ProdejVysledek.JenOvereni
        s.vm.ulozLimit()
        val e = s.vm.uiState.value.editaceLimitu
        assertEquals(ChybaLimitu.ULOZENI, e?.chyba)
        assertFalse(e?.uklada ?: true)
        assertEquals(Halere(100_000L), s.vm.uiState.value.limitVratky)
    }
}
