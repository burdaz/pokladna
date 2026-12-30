package cz.ok3nko.pokladna.zkouska

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * F1 (docs/56 kap. 13): `KoinIsolatedContext` z koin-compose drží `getKoin()`, `koinInject()` i `koinViewModel()`
 * v izolovaném grafu, i když v procesu běží globální Koin. Na tom stojí celá izolace zkoušky na iPhonu; po změně
 * verze Koinu musí projít znovu. Kompozice běží bez UI (jen runtime Compose).
 *
 * Mimo izolovaný kontext si Compose výchozí `getKoin()` uloží jednou za proces, takže tu může vrátit Koin zastavený
 * předchozím testem (v aplikaci globální Koin startuje jen jednou). Ostrý strom proto poznáváme podle služeb.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IzolovanyKontextKoinuTest {
    private class Graf(val id: String)

    private class JenOstry

    private class TestVm(val graf: Graf) : ViewModel() {
        var vycisteno = false

        override fun onCleared() {
            vycisteno = true
        }
    }

    private class Vlastnik : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private data class Videno(val koin: Koin, val graf: Graf, val vm: TestVm)

    private fun modul(id: String) = module {
        single { Graf(id) }
        viewModel { TestVm(get()) }
    }

    private val izolovany = koinApplication { modules(modul("zkouska")) }
    private lateinit var globalni: Koin

    @BeforeTest
    fun start() {
        globalni = startKoin { modules(modul("ostry"), module { single { JenOstry() } }) }.koin
    }

    @AfterTest
    fun konec() {
        izolovany.close()
        stopKoin()
    }

    @Composable
    private fun precti() = Videno(getKoin(), koinInject<Graf>(), koinViewModel<TestVm>())

    /** Složí [obsah] bez UI; [krok] dostane funkci, která zpracuje změny stavu (rekompozici). */
    private fun sloz(obsah: @Composable () -> Unit, krok: (prekresli: () -> Unit) -> Unit = {}) = runTest {
        val hodiny = BroadcastFrameClock()
        val recomposer = Recomposer(coroutineContext)
        val beh = launch(UnconfinedTestDispatcher(testScheduler) + hodiny, CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val kompozice = Composition(PrazdnyApplier(), recomposer)
        try {
            kompozice.setContent(obsah)
            krok {
                Snapshot.sendApplyNotifications()
                testScheduler.advanceUntilIdle()
                hodiny.sendFrame(0)
                testScheduler.advanceUntilIdle()
            }
        } finally {
            kompozice.dispose()
            recomposer.cancel()
            beh.join()
        }
    }

    @Test
    fun izolovanyStromNevidiGlobalniKoin() {
        val vlastnikOstry = Vlastnik()
        val vlastnikZkousky = Vlastnik()
        lateinit var ostry: Videno
        lateinit var zkouska: Videno
        var jenOstry: JenOstry? = JenOstry()
        sloz(
            obsah = {
                CompositionLocalProvider(LocalViewModelStoreOwner provides vlastnikOstry) { ostry = precti() }
                KoinIsolatedContext(izolovany) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides vlastnikZkousky) {
                        zkouska = precti()
                        jenOstry = getKoin().getOrNull<JenOstry>()
                    }
                }
            },
        )
        assertNotSame(izolovany.koin, ostry.koin)
        assertSame(izolovany.koin, zkouska.koin)
        assertEquals("ostry" to "ostry", ostry.graf.id to ostry.vm.graf.id)
        assertEquals("zkouska" to "zkouska", zkouska.graf.id to zkouska.vm.graf.id)
        assertSame(izolovany.koin.get<Graf>(), zkouska.vm.graf)
        assertNotSame(ostry.vm, zkouska.vm)
        // služba jen z ostrého grafu se do zkoušky nedostane ani náhradní cestou
        assertNull(jenOstry)
    }

    /** Opakované rekompozice a odebrání izolovaného stromu: kontext se nepromíchá ani jedním směrem. */
    @Test
    fun prepinaniStromuKontextNepromicha() {
        val ostryVlastnik = Vlastnik()
        val vlastnik = Vlastnik()
        var veZkousce by mutableStateOf(false)
        var otacka by mutableStateOf(0)
        val videno = mutableListOf<Pair<Int, Videno>>()
        sloz(
            obsah = {
                val o = otacka
                if (veZkousce) {
                    KoinIsolatedContext(izolovany) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides vlastnik) { videno += o to precti() }
                    }
                } else {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides ostryVlastnik) {
                        videno += o to precti()
                    }
                }
            },
        ) { prekresli ->
            repeat(6) {
                veZkousce = !veZkousce
                otacka++
                prekresli()
            }
        }
        assertEquals((0..6).toList(), videno.map { it.first })
        videno.forEach { (o, v) ->
            val ocekavany = if (o % 2 == 1) izolovany.koin else globalni
            assertEquals(o % 2 == 1, v.koin === izolovany.koin)
            assertSame(ocekavany.get<Graf>(), v.graf)
            assertSame(ocekavany.get<Graf>(), v.vm.graf)
        }
        val vm = videno.first { it.first == 1 }.second.vm
        vlastnik.viewModelStore.clear()
        assertTrue(vm.vycisteno)
    }

    /** Po zavření izolovaného grafu strom selže; nikdy tiše nespadne na globální Koin (N3, docs/56 kap. 15). */
    @Test
    fun zavrenyIzolovanyGrafNespadneNaGlobalni() {
        izolovany.close()
        var graf: Graf? = null
        assertFails {
            sloz(obsah = { KoinIsolatedContext(izolovany) { graf = koinInject<Graf>() } })
        }
        assertNull(graf)
    }

    /** Protikus: bez izolovaného kontextu vidí totéž volání globální graf – test výše tedy není prázdný. */
    @Test
    fun bezIzolaceJeKontextGlobalni() {
        var graf: Graf? = null
        sloz(obsah = { graf = koinInject<Graf>() })
        assertSame(globalni.get<Graf>(), graf)
    }

    private class PrazdnyApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit

        override fun insertBottomUp(index: Int, instance: Unit) = Unit

        override fun remove(index: Int, count: Int) = Unit

        override fun move(from: Int, to: Int, count: Int) = Unit

        override fun onClear() = Unit
    }
}
