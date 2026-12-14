package cz.ok3nko.pokladna.ui.prostredi

import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.logovaniProTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChybaProstrediViewModelTest {

    private lateinit var dispatcher: TestDispatcher

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun kodPodleDuvodu() {
        DuvodBlokace.entries.forEach { d ->
            assertEquals(d.kod, ChybaProstrediViewModel(d, logovani = null).uiState.value.kod)
        }
    }

    @Test
    fun bezLogovaniSdileniNedostupne() = runTest(dispatcher) {
        val vm = ChybaProstrediViewModel(DuvodBlokace.CIZI_ID, logovani = null)
        assertFalse(vm.uiState.value.sdileniDostupne)
        vm.sdilejLog()
        testScheduler.advanceUntilIdle()
        assertEquals(ChybaProstrediUiState(kod = "P4", sdileniDostupne = false), vm.uiState.value)
    }

    @Test
    fun sLogovanimSdileniDostupne() {
        val vm = ChybaProstrediViewModel(DuvodBlokace.CIZI_ID, logovaniProTest(mutableListOf()))
        assertTrue(vm.uiState.value.sdileniDostupne)
    }

    @Test
    fun uspesneSdileni() = runTest(dispatcher) {
        val hotovo = CompletableDeferred<Unit>()
        var volani = 0
        val vm = ChybaProstrediViewModel(DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID, logger = null, sdileni = {
            volani++
            hotovo.await()
        })
        vm.sdilejLog()
        testScheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.sdileniBezi)
        // druhé klepnutí během sdílení nic nespustí
        vm.sdilejLog()
        testScheduler.advanceUntilIdle()
        assertEquals(1, volani)
        hotovo.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(
            ChybaProstrediUiState(kod = "P5", sdileniDostupne = true, sdileniBezi = false, chybaSdileni = false),
            vm.uiState.value,
        )
    }

    @Test
    fun chybaSdileniJakoStavAPakZnovu() = runTest(dispatcher) {
        val udalosti = mutableListOf<String>()
        val logger = logovaniProTest(udalosti).logger
        var selhat = true
        val vm = ChybaProstrediViewModel(DuvodBlokace.CHYBA_CTENI, logger = logger, sdileni = {
            if (selhat) throw IOException("cesta /tajne/soubor")
        })
        vm.sdilejLog()
        testScheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.chybaSdileni)
        assertFalse(vm.uiState.value.sdileniBezi)
        // do logu jen název výjimky, ne zpráva (cesta)
        assertEquals(
            listOf("log:Warn:Prostredi:sdileni logu selhalo: IOException"),
            udalosti.filter { "Prostredi" in it },
        )
        selhat = false
        vm.sdilejLog()
        testScheduler.advanceUntilIdle()
        assertFalse(vm.uiState.value.chybaSdileni)
    }

    @Test
    fun sdileniBezInicializovanePlatformyJeChyba() = runTest(dispatcher) {
        // skutečné sdilejLog bez inicializujLogovani → IllegalStateException → stav, ne pád
        val vm = ChybaProstrediViewModel(DuvodBlokace.CIZI_ID, logovaniProTest(mutableListOf()))
        vm.sdilejLog()
        testScheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.chybaSdileni)
        assertFalse(vm.uiState.value.sdileniBezi)
    }
}
