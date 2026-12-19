package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.nastaveni.NastaveniViewModel
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.NastaveniProdejeJadro
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Vždy izolovaná koinApplication {} – nikdy startKoin/startPokladnaDi (globální stav mezi testy).
// Graf se skládá stejně jako při startu: vyhodnot → modulyGrafu (SestaveniInfo jen z ověřeného prostředí).
@OptIn(ExperimentalCoroutinesApi::class)
class KoinModulyTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun graf(vstupy: VstupyPojistky) = koinApplication {
        // ZdrojJadra je jinak nad relací a aplikační scope dodává modul prostředí (platformní služby tu nejsou):
        // skutečná vazba NastaveniProdejeJadro zůstává
        val nahrada = module {
            single<ZdrojJadra> { FakeZdroj() }
            single(NAZEV_SCOPE_APLIKACE) { CoroutineScope(SupervisorJob() + Dispatchers.Unconfined) }
        }
        modules(modulyGrafu(OvereneProstredi.vyhodnot(vstupy)) + nahrada)
    }

    @Test
    fun grafVytvoriNastaveniViewModel() {
        val app = graf(VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE))
        try {
            assertFalse(app.koin.get<SestaveniInfo>().jeLadici)
            val vm = app.koin.get<NastaveniViewModel>()
            assertFalse(vm.uiState.value.diagnostikaDostupna)
            assertIs<NastaveniProdejeJadro>(app.koin.get<NastaveniProdeje>())
        } finally {
            app.close()
        }
    }

    @Test
    fun grafVProdukciMaZapnuteQr() = testVm {
        val app = graf(VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE))
        try {
            assertTrue(app.koin.get<ProdejViewModel>().uiState.value.qrZapnuto)
        } finally {
            app.close()
        }
    }

    @Test
    fun grafVPlaygrounduMaZapnuteQr() = testVm {
        val app = graf(VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI))
        try {
            assertTrue(app.koin.get<ProdejViewModel>().uiState.value.qrZapnuto)
        } finally {
            app.close()
        }
    }

    @Test
    fun grafVLadicimSestaveniNabizDiagnostiku() {
        val app = graf(VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI))
        try {
            assertTrue(app.koin.get<SestaveniInfo>().jeLadici)
            assertTrue(app.koin.get<NastaveniViewModel>().uiState.value.diagnostikaDostupna)
        } finally {
            app.close()
        }
    }
}
