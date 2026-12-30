package cz.ok3nko.pokladna.zkouska

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.getKoin
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/56 kap. 4.1 (O2): co brána na iPhonu složí při běžící zkoušce, při jejím spouštění a po ní. Rozhodovací tabulku
 * a zahození ViewModelů samotné ověřuje `BranaNavratuTest`.
 */
class BranaZkouskyIosTest {
    private val domov = TestovaciDomov()
    private val udalosti = Zaznamy<String>()
    private val prepinac = FakePrepinac()
    private val rizeni = FakeRizeniZkousky()
    private val vlastnik = VlastnikVmTestu()
    private val behy = mutableListOf<ZkusebniBeh>()
    private val ostry = koinApplication {
        modules(
            module {
                single<StavStartu> { stavHlavni() }
                single<PrepinacZkousky> { prepinac }
                single<BehZkousky> { rizeni }
                // ostrá pokladna je založená: bez zkoušky by se ukázala přechodová obrazovka
                single<ZdrojJadra> { FakeZdroj(FakeJadro()) }
                single { SouboryProdukce { error("dotaz na soubory") } }
            },
        )
    }

    private class FakePrepinac : PrepinacZkousky {
        override val dostupny = true
        override val znacka = MutableStateFlow(StavZnacky.NENI)
        override val nezacala = MutableStateFlow(false)

        override suspend fun otevri(nova: Boolean, kontext: Any?) = error("v testu se neotevírá")

        override suspend fun potvrdNavrat() = error("v testu se nepotvrzuje")
    }

    private class OstryVm(private val udalosti: Zaznamy<String>) : ViewModel() {
        override fun onCleared() = udalosti.pridej(VM_PRYC)
    }

    private class ZkusebniVm : ViewModel() {
        var vycisteno = false

        override fun onCleared() {
            vycisteno = true
        }
    }

    @AfterTest
    fun uklid() {
        behy.forEach { it.zavriGraf() }
        ostry.close()
        domov.smaz()
    }

    private fun beh(): ZkusebniBeh = checkNotNull(novyZkusebniBeh()).also(behy::add)

    /**
     * Brána jako v `PokladnaApp`, jen s náhradou navigace. Obrazovku po zkoušce pozná podle výšky: přechodová je přes
     * celou obrazovku, „Načítám…“ má jeden řádek.
     */
    @Composable
    private fun Aplikace(app: KoinApplication, zkouska: @Composable (ZkusebniBeh, BehZkousky) -> Unit) =
        KoinIsolatedContext(app) {
            CompositionLocalProvider(LocalViewModelStoreOwner provides vlastnik) {
                PokladnaTheme(darkTheme = false) {
                    BranaNavratu(
                        ram = { obsah -> Box(Modifier.onSizeChanged { zapisObrazovku(it.height) }) { obsah() } },
                        zkusebniCast = zkouska,
                        ostraCast = { OstraCast() },
                    )
                }
            }
        }

    private fun zapisObrazovku(vyska: Int) = when (vyska) {
        0 -> Unit
        ObrazIos.VYSKA -> udalosti.pridej(PRECHOD)
        else -> udalosti.pridej(NACITAM)
    }

    @Composable
    private fun OstraCast() {
        viewModel { OstryVm(udalosti) }
        DisposableEffect(Unit) {
            udalosti.pridej(OSTRA)
            onDispose { udalosti.pridej(OSTRA_PRYC) }
        }
    }

    private fun sBranou(blok: (ObrazIos) -> Unit) = sObrazem({
        Aplikace(ostry) { beh, r ->
            assertSame(rizeni, r)
            remember(beh) { udalosti.pridej(ZKOUSKA) }
        }
    }, blok)

    /** Události od minulého dotazu. */
    private fun nove(): List<String> = udalosti.vse().also { udalosti.vymaz() }

    /** „Načítám…“ smí mezi stavy probliknout. */
    private fun noveBezNacitani(): List<String> = nove().filter { it != NACITAM }

    /** Opakovaně: i druhá zkouška v témže procesu musí počkat na zahození nových ostrých ViewModelů. */
    @Test
    fun zkouskaSeSloziAzPoZahozeniOstrychViewModelu() = sBranou { obraz ->
        repeat(2) { kolo ->
            assertEquals(listOf(OSTRA), nove(), "kolo $kolo")
            // nejhorší případ: značka i běh jsou připravené už v prvním snímku
            prepinac.znacka.value = StavZnacky.JE
            rizeni.beh.value = beh()
            obraz.prekresli()
            assertEquals(listOf(OSTRA_PRYC, VM_PRYC, ZKOUSKA), noveBezNacitani(), "kolo $kolo")

            rizeni.beh.value = null
            obraz.prekresli()
            assertEquals(listOf(PRECHOD), noveBezNacitani(), "kolo $kolo")
            prepinac.znacka.value = StavZnacky.NENI
            obraz.prekresli()
        }
        assertEquals(listOf(OSTRA), nove())
    }

    @Test
    fun bezBehuSeZkouskaNeslozi() {
        prepinac.znacka.value = StavZnacky.JE
        sBranou { obraz ->
            obraz.prekresli()
            assertEquals(listOf(PRECHOD), noveBezNacitani())
        }
    }

    /** Běh bez značky: rozhoduje značka, ostrá část zůstává. */
    @Test
    fun bezZnackySeZkouskaNeslozi() {
        rizeni.beh.value = beh()
        sBranou { obraz ->
            obraz.prekresli()
            assertEquals(listOf(OSTRA), nove())
        }
    }

    /** Sestavení zkoušky trvá: přechodová obrazovka by mezitím tvrdila, že zkouška skončila. */
    @Test
    fun behemSpousteniNeniPrechodovaObrazovka() {
        prepinac.znacka.value = StavZnacky.JE
        rizeni.spousti.value = true
        sBranou { obraz ->
            obraz.prekresli()
            assertEquals(listOf(NACITAM), nove())
            // spuštění se nepovedlo: teprve teď přechodová obrazovka
            rizeni.spousti.value = false
            obraz.prekresli()
            assertEquals(listOf(PRECHOD), nove())
        }
    }

    /** Dokud značka není výslovně `NENI`, ostrá část se nesloží v žádném stavu řízení zkoušky. */
    @Test
    fun ostraCastSePriZnacceNeslozi() {
        val beh = beh()
        for (znacka in StavZnacky.entries - StavZnacky.NENI) {
            prepinac.znacka.value = znacka
            sBranou { obraz ->
                for (spousti in listOf(true, false)) {
                    for (b in listOf(beh, null)) {
                        rizeni.spousti.value = spousti
                        rizeni.beh.value = b
                        obraz.prekresli()
                    }
                }
                val videno = nove()
                assertTrue(videno.isNotEmpty())
                assertFalse(OSTRA in videno, "$znacka: $videno")
            }
            rizeni.beh.value = null
        }
    }

    /**
     * Celý průchod se skutečným řízením, grafem i DB: ostrá → zkouška → konec → přechod → ostrá. Konec potvrzený bez
     * jediného snímku (aplikace právě nekreslí): evidence se zavře, ale graf pod složeným stromem zůstane.
     */
    @Test
    fun grafSeNezavrePodSlozenymStromem() = vRealnemCase {
        val graf = OstryGrafIos()
        try {
            graf.otevri()
            graf.prepinac.overZnacku()
            var koin: Koin? = null
            var vm: ZkusebniVm? = null
            var zavrenyPriOdebrani: Boolean? = null
            sObrazem({
                Aplikace(graf.app) { beh, r ->
                    ZkusebniKoren(beh, r) {
                        koin = getKoin()
                        vm = viewModel { ZkusebniVm() }
                        remember { udalosti.pridej(ZKOUSKA) }
                        DisposableEffect(Unit) { onDispose { zavrenyPriOdebrani = beh.zavreny } }
                    }
                }
            }) { obraz ->
                assertEquals(listOf(OSTRA), nove())
                val beh = graf.zacniZkousku()
                obraz.prekresli()
                assertEquals(listOf(OSTRA_PRYC, VM_PRYC, ZKOUSKA), noveBezNacitani())
                assertSame(beh.koin, koin)

                beh.ukonci()
                cekejAz("zavření evidence bez odebraného stromu") { vm?.vycisteno == true }
                delay(REZERVA_MS)
                assertFalse(beh.zavreny, "graf se zavřel pod složeným stromem")
                assertEquals(null, zavrenyPriOdebrani, "strom je ještě složený")

                obraz.prekresli()
                assertEquals(false, zavrenyPriOdebrani)
                graf.cekejNaUvolneni(beh)
                cekejAz("přechodová obrazovka") {
                    obraz.prekresli()
                    PRECHOD in udalosti.vse()
                }
                assertEquals(listOf(PRECHOD), noveBezNacitani())

                graf.prepinac.potvrdNavrat()
                obraz.prekresli()
                assertEquals(listOf(OSTRA), nove())
            }
        } finally {
            graf.zavri()
        }
    }

    private companion object {
        const val OSTRA = "ostrá část"
        const val OSTRA_PRYC = "ostrá část odebraná"
        const val VM_PRYC = "ostré ViewModely zahozené"
        const val ZKOUSKA = "zkouška"
        const val NACITAM = "načítám"
        const val PRECHOD = "přechodová obrazovka"

        /** Na zavření registru a grafu, které by po zavření evidence nečekaly na strom. */
        const val REZERVA_MS = 500L
    }
}
