package cz.ok3nko.pokladna.potvrzeni

import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.hotovoStorno
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Nadpis „Vratka bez dokladu“ a důvod na Potvrzení se odvozují z tržby (`historie.detail`), ne z trasy. */
class PotvrzeniVratkaTest {
    private fun TestScope.vm(j: FakeJadro): PotvrzeniViewModel {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        // storno už vzniklo: `Hotovo` v relaci (nebo po restartu `posledniTrzba`)
        relace.storno(TrzbaId(5), Halere(1_000), ZpusobVraceni.HOTOVE)
        return PotvrzeniViewModel(
            9,
            zdroj,
            relace,
            SestaveniInfo(overeneProTest(true)),
            RucniOdeslani(zdroj, backgroundScope),
        )
    }

    private fun FakeJadro.sTrzbou(bezVazby: Boolean, duvod: DuvodBezVazby?) {
        prodej.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(9, 1_000))
        val r = radek(9, celkem = 1_000, typ = TypTrzby.STORNO).copy(bezVazby = bezVazby)
        historie.detaily[9] = detail(r, StavEetTrzby.Potvrzena("POK", 1, emptyList()))
            .copy(duvodBezVazby = duvod)
    }

    @Test
    fun vratkaBezVazbyMaDuvodZTrzby() = testVm {
        val j = FakeJadro().also { it.sTrzbou(bezVazby = true, duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY) }
        val st = vm(j).uiState.value
        assertTrue(st.storno)
        assertEquals(DuvodBezVazby.PRODEJ_NEDOSTUPNY, st.duvodVratky)
    }

    @Test
    fun stornoSVazbouNemaDuvodVratky() = testVm {
        val j = FakeJadro().also { it.sTrzbou(bezVazby = false, duvod = null) }
        assertNull(vm(j).uiState.value.duvodVratky)
    }

    @Test
    fun detailNejdeNacistNadpisZustaneStornoBezDuvodu() = testVm {
        val j = FakeJadro().also { it.sTrzbou(bezVazby = true, duvod = DuvodBezVazby.JINE_ZARIZENI) }
        j.historie.vynucenyDetail = HistorieVysledek.Chyba("X")
        val st = vm(j).uiState.value
        assertTrue(st.storno)
        assertNull(st.duvodVratky)
    }
}
