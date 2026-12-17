package cz.ok3nko.pokladna.storno

import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.hotovoStorno
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Obrazovka Storna s novým ViewModelem a operací STORNO, kterou nespustila (návrat na obrazovku, otočení, jiný
 * ViewModel): nesmí uvíznout (oponent DŮL 2).
 */
class StornoViewModelPrevzetiTest {
    private fun jadro(): FakeJadro {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5), StavEetTrzby.Potvrzena("POK", 1, emptyList()))
        return j
    }

    private class S(val vm: StornoViewModel, val udalosti: MutableList<UdalostStorna>)

    private fun TestScope.sestav(j: FakeJadro, relace: ProdejRelace): S {
        val vm = StornoViewModel(5, FakeZdroj(j), relace, SestaveniInfo(overeneProTest(true)))
        val u = mutableListOf<UdalostStorna>()
        backgroundScope.launch { vm.udalosti.collect { u += it } }
        return S(vm, u)
    }

    private fun TestScope.relace(j: FakeJadro) = ProdejRelace(FakeZdroj(j), backgroundScope)

    @Test
    fun cizieUlozeneStornoUkazeKartuAOtevrePotvrzeniBezOdkazuNaPuvodni() = testVm {
        val j = jadro()
        val r = relace(j)
        r.storno(TrzbaId(7), Halere(1_000), ZpusobVraceni.HOTOVE)
        assertIs<StavProdeje.Hotovo>(r.stav.value)
        val s = sestav(j, r)
        assertEquals(9L, s.vm.uiState.value.ulozeno)
        assertFalse(s.vm.uiState.value.lzeVratit)
        assertTrue(s.udalosti.isEmpty())
        s.vm.otevriUlozene()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(9, null)), s.udalosti)
        assertNull(s.vm.uiState.value.ulozeno)
        // nic se nespouštělo znovu
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun cizieNejasneStornoMaFunkcniOverZnovuKteryVysledekPrevezme() = testVm {
        val j = jadro()
        val r = relace(j)
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.storno(TrzbaId(7), Halere(1_000), ZpusobVraceni.HOTOVE)
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
        val s = sestav(j, r)
        assertTrue(s.vm.uiState.value.nejasny)
        // storno se mezitím uložilo: Ověřit znovu ho najde a Storno obrazovka jde na Potvrzení
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(12, 1_000))
        s.vm.overZnovu()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(12, null)), s.udalosti)
        assertFalse(s.vm.uiState.value.nejasny)
    }

    @Test
    fun cizieNejasneStornoKteréSeNeuložiloUkazeHlasku() = testVm {
        val j = jadro()
        val r = relace(j)
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.storno(TrzbaId(7), Halere(1_000), ZpusobVraceni.HOTOVE)
        val s = sestav(j, r)
        // storno nevzniklo (žádná nová tržba): Selhal, hláška, stav relace se uvolní
        s.vm.overZnovu()
        assertTrue(s.udalosti.isEmpty())
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertEquals(ChybaStorna.CHYBA, s.vm.uiState.value.chyba)
    }

    @Test
    fun cizieBeziciStornoSePrevezmeAPoDokonceniJdeNaPotvrzeni() = testVm {
        val j = jadro()
        val r = relace(j)
        j.prodej.branaQr = CompletableDeferred()
        r.storno(TrzbaId(7), Halere(1_000), ZpusobVraceni.HOTOVE)
        val s = sestav(j, r)
        assertTrue(s.vm.uiState.value.ukladam)
        assertFalse(s.vm.uiState.value.lzeVratit)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(9, null)), s.udalosti)
        assertFalse(s.vm.uiState.value.ukladam)
    }

    @Test
    fun cizieBeziciStornoKtereSelheUkazeHlasku() = testVm {
        val j = jadro()
        val r = relace(j)
        j.prodej.branaQr = CompletableDeferred()
        j.prodej.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        r.storno(TrzbaId(7), Halere(1_000), ZpusobVraceni.HOTOVE)
        val s = sestav(j, r)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(ChybaStorna.PREVYSUJE_ZBYTEK, s.vm.uiState.value.chyba)
        assertEquals(StavProdeje.Volny, r.stav.value)
    }

    @Test
    fun vlastniStornoDalePredavaPuvodniTrzbu() = testVm {
        val j = jadro()
        val r = relace(j)
        val s = sestav(j, r)
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(9, 5)), s.udalosti)
        // po předání se karta „uloženo“ pro vlastní storno neukáže
        assertNull(s.vm.uiState.value.ulozeno)
    }
}
