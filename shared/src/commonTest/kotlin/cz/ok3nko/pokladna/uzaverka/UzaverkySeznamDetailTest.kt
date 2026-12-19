@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.uzaverka

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UzaverkySeznamDetailTest {
    private fun jadro(pocet: Long): FakeJadro {
        val j = FakeJadro()
        for (i in 1..pocet) j.uzaverky.ulozene += TestovaciTovarny.uzaverka(id = i, vytvoreno = 1_800_000_000L + i)
        return j
    }

    @Test
    fun seznamOdNejnovejsiSeStrankovanim() = testVm {
        val j = jadro(60)
        val vm = UzaverkySeznamViewModel(FakeZdroj(j))
        var st = vm.uiState.value
        assertFalse(st.nacita)
        assertEquals(50, st.radky.size)
        assertEquals(60L, st.radky.first().id)
        assertEquals(11L, st.radky.last().id)
        assertTrue(st.maDalsi)
        assertEquals(listOf<Pair<Long?, Int>>(null to 50), j.uzaverky.seznamVolani)

        vm.dalsiStranka()
        st = vm.uiState.value
        assertEquals(60, st.radky.size)
        assertEquals(1L, st.radky.last().id)
        assertFalse(st.maDalsi)
        assertEquals(11L to 50, j.uzaverky.seznamVolani.last())
        // bez dalšího se nic nevolá
        vm.dalsiStranka()
        assertEquals(2, j.uzaverky.seznamVolani.size)
    }

    @Test
    fun presneJednaStrankaMaDalsiDokudSeNeukazePrazdna() = testVm {
        val j = jadro(50)
        val vm = UzaverkySeznamViewModel(FakeZdroj(j))
        assertTrue(vm.uiState.value.maDalsi)
        vm.dalsiStranka()
        assertFalse(vm.uiState.value.maDalsi)
        assertEquals(50, vm.uiState.value.radky.size)
    }

    @Test
    fun prazdnySeznam() = testVm {
        val st = UzaverkySeznamViewModel(FakeZdroj(FakeJadro())).uiState.value
        assertTrue(st.radky.isEmpty())
        assertFalse(st.nacita)
        assertNull(st.chyba)
    }

    @Test
    fun chybaCteniAZkusitZnovu() = testVm {
        val j = jadro(2)
        j.uzaverky.seznamVynucen = UzaverkaVysledek.Chyba("x")
        val vm = UzaverkySeznamViewModel(FakeZdroj(j))
        assertEquals(ChybaUzaverek.CHYBA, vm.uiState.value.chyba)
        j.uzaverky.seznamVynucen = null
        vm.zkusitZnovu()
        assertNull(vm.uiState.value.chyba)
        assertEquals(2, vm.uiState.value.radky.size)
    }

    @Test
    fun dbNedostupnaAJadroNeniOtevrene() = testVm {
        val j = jadro(1)
        j.uzaverky.seznamVynucen = UzaverkaVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        assertEquals(ChybaUzaverek.CEKA_NA_DB, UzaverkySeznamViewModel(FakeZdroj(j)).uiState.value.chyba)
        assertEquals(ChybaUzaverek.CEKA_NA_DB, UzaverkySeznamViewModel(FakeZdroj()).uiState.value.chyba)
    }

    @Test
    fun chybaPriDoplneniZachovaNactene() = testVm {
        val j = jadro(60)
        val vm = UzaverkySeznamViewModel(FakeZdroj(j))
        j.uzaverky.seznamVynucen = UzaverkaVysledek.Chyba("x")
        vm.dalsiStranka()
        assertEquals(50, vm.uiState.value.radky.size)
        assertTrue(vm.uiState.value.maDalsi)
        assertFalse(vm.uiState.value.nacitaDalsi)
        assertNull(vm.uiState.value.chyba)
    }

    // --- detail ---

    @Test
    fun novaInstanceNacteStejneIdZTrasy() = testVm {
        val j = jadro(3)
        val vm = DetailUzaverkyViewModel(2, FakeZdroj(j))
        assertEquals(2L, vm.uiState.value.uzaverka?.id)
        assertFalse(vm.uiState.value.nacita)
        // nová instance (např. po obnovení obrazovky) dostane jen id z trasy a načte ho znovu z `core`
        val obnoveny = DetailUzaverkyViewModel(2, FakeZdroj(j))
        assertEquals(2L, obnoveny.uiState.value.uzaverka?.id)
        assertEquals(listOf(2L, 2L), j.uzaverky.podleIdVolani)
    }

    @Test
    fun detailNenalezen() = testVm {
        val st = DetailUzaverkyViewModel(99, FakeZdroj(jadro(1))).uiState.value
        assertNull(st.uzaverka)
        assertEquals(ChybaUzaverek.NENALEZENO, st.chyba)
    }

    @Test
    fun detailChybaAZkusitZnovu() = testVm {
        val j = jadro(1)
        j.uzaverky.podleIdVynucen = UzaverkaVysledek.Chyba("x")
        val vm = DetailUzaverkyViewModel(1, FakeZdroj(j))
        assertEquals(ChybaUzaverek.CHYBA, vm.uiState.value.chyba)
        j.uzaverky.podleIdVynucen = null
        vm.zkusitZnovu()
        assertEquals(1L, vm.uiState.value.uzaverka?.id)
        assertNull(vm.uiState.value.chyba)
        assertEquals(ChybaUzaverek.CEKA_NA_DB, DetailUzaverkyViewModel(1, FakeZdroj()).uiState.value.chyba)
    }
}
