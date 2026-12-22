package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `odesilaniBezi` řídí odstavec o opakované chybě 8 („zkouší odeslat dál sama“), docs/49 kap. 3.2. */
class DetailOdesilaniBeziTest {
    private val ceka = StavEetTrzby.Ceka(1, null, null, 8, false, null, Lhuta.OK, true)
    private val bezici = StavFronty.POCATECNI.copy(prepocteno = true)

    private fun jadro(): FakeJadro {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5), ceka)
        j.fronta.trzba(5).value = ceka
        j.fronta.stavFlow.value = bezici
        return j
    }

    private fun vm(zdroj: FakeZdroj) = DetailViewModel(5, zdroj, SestaveniInfo(overeneProTest(true)))

    @Test
    fun bezJadraSeStarymSnimkemNetvrdiOdesilani() = testVm {
        val zdroj = FakeZdroj(jadro())
        val v = vm(zdroj)
        assertTrue(v.uiState.value.odesilaniBezi)

        zdroj.stavFlow.value = StavJadra.Otevira

        assertEquals(ceka, v.uiState.value.eet)
        assertFalse(v.uiState.value.odesilaniBezi)
    }

    @Test
    fun predPrvnimPrepoctemNebezi() = testVm {
        val j = jadro()
        j.fronta.stavFlow.value = StavFronty.POCATECNI
        val v = vm(FakeZdroj(j))

        assertFalse(v.uiState.value.odesilaniBezi)
        assertFalse(v.uiState.value.odesilaniStoji)

        j.fronta.stavFlow.value = bezici
        assertTrue(v.uiState.value.odesilaniBezi)
    }

    @Test
    fun stojiciFrontaNebezi() = testVm {
        val j = jadro()
        val v = vm(FakeZdroj(j))

        j.fronta.stavFlow.value = bezici.copy(blokace = setOf(Blokace.EIC))
        assertFalse(v.uiState.value.odesilaniBezi)
        assertTrue(v.uiState.value.odesilaniStoji)

        j.fronta.stavFlow.value = bezici.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.CHYBA))
        assertFalse(v.uiState.value.odesilaniBezi)
        assertTrue(v.uiState.value.odesilaniStoji)
    }
}
