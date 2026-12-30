@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.zkouska

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import cz.ok3nko.pokladna.ui.PokladnaApp
import cz.ok3nko.pokladna.ui.theme.SvetleBarvy
import cz.ok3nko.pokladna.ui.theme.TmaveBarvy
import cz.ok3nko.pokladna.ui.theme.ZkusebniSvetleBarvy
import cz.ok3nko.pokladna.ui.theme.stavy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.koin.compose.KoinIsolatedContext
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * docs/56 kap. 4.1, 5.2: celé `PokladnaApp` nad skutečným ostrým grafem a skutečnou zkouškou, včetně navigace. Co je
 * vidět, se pozná podle barev vykresleného snímku: horní pruh, řádek ostrých upozornění pod ním a plocha obrazovky.
 *
 * Graf běží přes `startKoin` jako v aplikaci. Strom ho přesto dostává výslovně: výchozí Koin si Compose pamatuje
 * jednou za proces, takže by tu mohl být zastavený graf jiného testu.
 */
class PokladnaAppZkouskaIosTest {
    private val domov = TestovaciDomov()

    @AfterTest
    fun uklid() = domov.smaz()

    private class Sonda : ViewModel() {
        var zrusena = false

        override fun onCleared() {
            zrusena = true
        }
    }

    /** Okno aplikace v popředí. */
    private class Okno :
        ViewModelStoreOwner by VlastnikVmTestu(),
        LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private class Aplikace(hlavni: CoroutineDispatcher, pojistka: () -> Boolean) {
        val graf = OstryGrafIos(globalni = true, pojistka = pojistka, hlavni = hlavni)
        private val okno = Okno()
        val obraz = ObrazIos(hlavni) {
            KoinIsolatedContext(graf.app) {
                CompositionLocalProvider(
                    LocalViewModelStoreOwner provides okno,
                    LocalLifecycleOwner provides okno,
                ) { PokladnaApp() }
            }
        }

        /** Úložiště ViewModelů ostré navigace. */
        val ostreVm get() = ViewModelProvider.create(okno)[DrzakOstreCasti::class].vlastnik.viewModelStore

        private fun barva(y: Int): Color = obraz.pixely()[0, y]

        fun horniPruh() = barva(0)

        fun plocha() = barva(ObrazIos.VYSKA - 1)

        /** Řádek ostrých upozornění i s textem. */
        fun radekUpozorneni(): List<Color> = obraz.pixely().let { p ->
            (Y_UPOZORNENI until Y_UPOZORNENI + VYSKA_UPOZORNENI).flatMap { y ->
                (0 until ObrazIos.SIRKA).map { x -> p[x, y] }
            }
        }

        /** Kreslí, dokud [podminka] neplatí. */
        suspend fun kresliAz(co: String, podminka: () -> Boolean) = cekejAz(co) {
            obraz.prekresli(1)
            podminka()
        }

        /** Kreslí tak dlouho, aby se projevilo i to, co se projevit nemá. */
        suspend fun kresliChvili() = repeat(CHVILE_SNIMKU) {
            obraz.prekresli(1)
            delay(5.milliseconds)
        }

        suspend fun zavri() {
            obraz.zavri()
            graf.zavri()
            okno.viewModelStore.clear()
        }
    }

    /** Vše kolem Compose běží na jednom vlákně jako v aplikaci; zkouší se s otevřenou ostrou evidencí. */
    private fun vAplikaci(pojistka: () -> Boolean = { true }, blok: suspend (Aplikace) -> Unit) = runBlocking {
        val hlavni = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        Dispatchers.setMain(hlavni)
        try {
            val a = Aplikace(hlavni, pojistka)
            try {
                withTimeout(90.seconds) {
                    a.graf.otevri()
                    a.graf.prepinac.overZnacku()
                    a.kresliAz("ostrá navigace") { a.ostreVm.keys().isNotEmpty() }
                    a.kresliChvili()
                    blok(a)
                }
            } finally {
                a.zavri()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private suspend fun Aplikace.vstupDoZkousky(): ZkusebniBeh = graf.zacniZkousku().also { beh ->
        beh.cekejNaJadro()
        kresliAz("řádek ostrých upozornění") { barvaRadku() == ZkusebniSvetleBarvy.error }
        kresliChvili()
    }

    private fun Aplikace.barvaRadku() = radekUpozorneni().first()

    private fun Aplikace.assertOstryVzhled() {
        assertEquals(stavy(tmave = false, zkusebni = false).playground, horniPruh())
        assertTrue(plocha() in listOf(SvetleBarvy.surface, TmaveBarvy.surface), "${plocha()}")
    }

    @Test
    fun zkouskaMaSvouNavigaciPaletuAPruhAPoKonciJeZaseOstra() = vAplikaci { a ->
        a.assertOstryVzhled()

        val beh = a.vstupDoZkousky()
        assertEquals(stavy(tmave = false, zkusebni = true).zkouska, a.horniPruh())
        assertEquals(ZkusebniSvetleBarvy.surface, a.plocha())
        assertTrue(beh.vlastnikVm.viewModelStore.keys().isNotEmpty(), "navigace zkoušky")
        assertEquals(emptySet(), a.ostreVm.keys(), "ostrá navigace")

        beh.ukonci()
        a.kresliAz("konec zkoušky") { beh.zavreny }
        a.graf.cekejNaUvolneni(beh)
        a.kresliChvili()
        // přechodová obrazovka: ostrý vzhled, ale bez ostré navigace
        a.assertOstryVzhled()
        assertEquals(emptySet(), a.ostreVm.keys(), "ostrá navigace")

        a.graf.prepinac.potvrdNavrat()
        a.kresliAz("ostrá navigace") { a.ostreVm.keys().isNotEmpty() }
        a.assertOstryVzhled()
    }

    /** Ostrá DB se během zkoušky zavře: řádek změní text z „certifikát“ na „evidence neběží“, zkouška běží dál. */
    @Test
    fun zmenaOstreEvidenceJeVidetVeZkousce() = vAplikaci { a ->
        val zdroj = a.graf.koin.get<ZdrojUpozorneniOstre>()
        val beh = a.vstupDoZkousky()
        assertEquals(DruhUpozorneni.CERTIFIKAT_BLOKUJE, zdroj.stav.value?.druh)
        val pred = a.radekUpozorneni()
        a.kresliChvili()
        assertTrue(pred == a.radekUpozorneni(), "beze změny evidence se řádek nemění")

        a.graf.relace.zavriKvuliKonci()
        a.kresliAz("změna řádku") { a.radekUpozorneni() != pred }
        assertEquals(DruhUpozorneni.EVIDENCE_NEBEZI, zdroj.stav.value?.druh)
        assertEquals(ZkusebniSvetleBarvy.error, a.barvaRadku())
        assertSame(beh, a.graf.koin.get<BehZkousky>().beh.value)
    }

    @Test
    fun tuknutiNaOstreUpozorneniSeJenZeptaNaKonec() = vAplikaci { a ->
        val beh = a.vstupDoZkousky()
        val konec = beh.koin.get<KonecZkousky>()
        assertFalse(konec.dialog.value)

        a.obraz.tukni(ObrazIos.SIRKA / 2, Y_UPOZORNENI + VYSKA_UPOZORNENI / 2)
        assertTrue(konec.dialog.value)
        // dialog je opravdu vidět: ztmavená obrazovka pod ním
        a.kresliAz("dialog") { a.plocha() != ZkusebniSvetleBarvy.surface }
        a.kresliChvili()
        assertFalse(konec.ukonceno.value)
        assertFalse(beh.zavreny)
        assertSame(beh, a.graf.koin.get<BehZkousky>().beh.value)
    }

    /**
     * Příprava, kterou nepustí pojistka: obsluha zůstane v rozdělané ostré navigaci. Pojistka se zdrží, takže se kreslí
     * i během přípravy.
     */
    @Test
    fun neuspesnaPripravaNechaOstrouNavigaci() {
        val pripravaBezi = CompletableDeferred<Unit>()
        val nakresleno = CompletableDeferred<Unit>()
        val odmitni = {
            pripravaBezi.complete(Unit)
            runBlocking { nakresleno.await() }
            false
        }
        vAplikaci(odmitni) { a ->
            val vm = a.ostreVm
            val klice = vm.keys()
            val sonda = Sonda()
            vm.put("sonda", sonda)
            val nezmeneno = {
                assertSame(vm, a.ostreVm)
                assertFalse(sonda.zrusena)
                assertEquals(klice + "sonda", vm.keys())
                assertEquals(StavZnacky.NENI, a.graf.prepinac.znacka.value)
                a.assertOstryVzhled()
            }
            coroutineScope {
                val vysledek = async { a.graf.prepinac.otevri(nova = true, kontext = null) }
                try {
                    pripravaBezi.await()
                    a.kresliChvili()
                    nezmeneno()
                } finally {
                    nakresleno.complete(Unit)
                }
                assertEquals(VysledekOtevreni.NESPUSTENO, vysledek.await())
            }
            a.kresliChvili()
            nezmeneno()
        }
    }

    /** Protikus: úspěšný vstup tytéž ViewModely zruší, sonda tedy měří. */
    @Test
    fun uspesnyVstupOstreViewModelyZrusi() = vAplikaci { a ->
        val sonda = Sonda()
        a.ostreVm.put("sonda", sonda)
        a.vstupDoZkousky()
        assertTrue(sonda.zrusena)
        assertFalse("sonda" in a.ostreVm.keys())
    }

    private companion object {
        /** Řádek ostrých upozornění na obrazovce testu (400 × 800, hustota 1); pruh zkoušky nad ním má 48. */
        const val Y_UPOZORNENI = 50
        const val VYSKA_UPOZORNENI = 44
        const val CHVILE_SNIMKU = 60
    }
}
