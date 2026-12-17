package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.StrankaHistorie
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stránkování Historie kurzorem, tichá obnova a souběh načítání (oponent DŮL 1, DŮL 4). */
class HistorieViewModelStrankovaniTest {
    private val sestaveni = SestaveniInfo(overeneProTest(true))

    private fun jadro(pocet: Long): FakeJadro {
        val j = FakeJadro()
        for (i in 1L..pocet) j.historie.radky += radek(i, cas = i)
        return j
    }

    private fun vm(j: FakeJadro) = HistorieViewModel(FakeZdroj(j), ChipHistorie.VSE, sestaveni)

    private fun HistorieViewModel.idy() = uiState.value.radky.map { it.id.hodnota }

    @Test
    fun strankovaniKurzorem() = testVm {
        val j = jadro(70)
        val v = vm(j)
        assertEquals(30, v.uiState.value.radky.size)
        assertTrue(v.uiState.value.maDalsi)
        assertEquals(70L, v.uiState.value.radky.first().id.hodnota)
        v.dalsiStranka()
        assertEquals(60, v.uiState.value.radky.size)
        v.dalsiStranka()
        assertEquals((70L downTo 1L).toList(), v.idy())
        assertFalse(v.uiState.value.maDalsi)
        val volani = j.historie.seznamVolani.size
        v.dalsiStranka() // konec: nic se nenačítá
        assertEquals(volani, j.historie.seznamVolani.size)
        assertNotNull(j.historie.seznamVolani[1].second)
    }

    @Test
    fun doplneniNepripojiRadekKteryUzJe() = testVm {
        val j = jadro(70)
        val v = vm(j)
        // další stránka se překrývá s načtenými řádky (změna mezi načteními): duplicita se nepřipojí
        j.historie.vynucenySeznam = HistorieVysledek.Ok(
            StrankaHistorie(listOf(radek(41, cas = 41), radek(40, cas = 40), radek(0, cas = 0)), null),
        )
        v.dalsiStranka()
        val ids = v.idy()
        assertEquals(ids.toSet().size, ids.size)
        assertEquals(32, ids.size)
        assertFalse(v.uiState.value.maDalsi)
    }

    @Test
    fun chybaDoplneniZachovaRadkyAKurzor() = testVm {
        val j = jadro(70)
        val v = vm(j)
        j.historie.vynucenySeznam = HistorieVysledek.Chyba("X")
        v.dalsiStranka()
        assertEquals(30, v.uiState.value.radky.size)
        assertNull(v.uiState.value.chyba)
        assertFalse(v.uiState.value.nacitaniDalsi)
        // kurzor zůstal: další posun to zkusí znovu a projde
        assertTrue(v.uiState.value.maDalsi)
        j.historie.vynucenySeznam = null
        v.dalsiStranka()
        assertEquals(60, v.uiState.value.radky.size)
    }

    @Test
    fun tichaObnovaNevraciNaPrvniStranku() = testVm {
        val j = jadro(70)
        val v = vm(j)
        v.dalsiStranka()
        assertEquals(60, v.uiState.value.radky.size)
        // nová tržba: obnova načte dosud zobrazený počet, takže doplněné stránky zůstanou
        j.historie.radky += radek(71, cas = 71)
        j.historie.zmenyFlow.tryEmit(Unit)
        val st = v.uiState.value
        assertEquals(60, st.radky.size)
        assertEquals(71L, st.radky.first().id.hodnota)
        assertEquals(60, j.historie.seznamVolani.last().third)
        assertNull(j.historie.seznamVolani.last().second)
        assertTrue(st.maDalsi)
        assertFalse(st.nacitani)
    }

    @Test
    fun tichaChybaObnovyNesmazeNactene() = testVm {
        val j = jadro(70)
        val v = vm(j)
        v.dalsiStranka()
        j.historie.vynucenySeznam = HistorieVysledek.Chyba("X")
        j.historie.zmenyFlow.tryEmit(Unit)
        val st = v.uiState.value
        assertEquals(60, st.radky.size)
        assertNull(st.chyba)
        assertFalse(st.nacitani)
        assertFalse(st.nacitaniDalsi)
    }

    @Test
    fun obnovaBehemDoplneniDoplneniZrusiAUplatniJenObnovu() = testVm {
        val j = jadro(70)
        val v = vm(j)
        val brana = CompletableDeferred<Unit>()
        j.historie.branySeznamu[ChipHistorie.VSE.filtr()] = brana
        // doplnění visí na čtení; mezitím přijde signál změny
        v.dalsiStranka()
        assertTrue(v.uiState.value.nacitaniDalsi)
        j.historie.zmenyFlow.tryEmit(Unit)
        brana.complete(Unit)
        val st = v.uiState.value
        // doplnění se zrušilo (nepřipojilo se k obnovenému seznamu), zůstala jen obnova na `max(LIMIT, 30)` řádků
        assertEquals(30, st.radky.size)
        assertEquals(30, st.radky.map { it.id }.toSet().size)
        assertFalse(st.nacitaniDalsi)
        assertFalse(st.nacitani)
        assertTrue(st.maDalsi)
    }

    @Test
    fun dalsiStrankaBehemObnovyNespusti2Nacitani() = testVm {
        val j = jadro(70)
        val v = vm(j)
        val brana = CompletableDeferred<Unit>()
        j.historie.branySeznamu[ChipHistorie.VSE.filtr()] = brana
        j.historie.zmenyFlow.tryEmit(Unit)
        val volani = j.historie.seznamVolani.size
        v.dalsiStranka() // obnova ještě běží: žádné druhé souběžné načítání
        assertEquals(volani, j.historie.seznamVolani.size)
        brana.complete(Unit)
        assertEquals(30, v.uiState.value.radky.size)
    }

    @Test
    fun uvodniNacteniJeJedno() = testVm {
        val j = jadro(5)
        vm(j)
        assertEquals(1, j.historie.seznamVolani.size)
    }

    @Test
    fun blokaceEicMaStejnouKartuJakoSystemova() = testVm {
        val j = jadro(1)
        j.fronta.stavFlow.value = StavFronty.POCATECNI.copy(prepocteno = true, blokace = setOf(Blokace.EIC))
        val st = vm(j).uiState.value
        assertTrue(st.blokaceEic)
        assertFalse(st.blokaceSystemova)
        assertTrue(st.zablokovano)
    }
}
