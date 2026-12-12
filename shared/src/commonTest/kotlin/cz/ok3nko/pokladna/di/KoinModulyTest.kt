package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.SestaveniInfo
import cz.ok3nko.pokladna.ui.domu.DomuViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Vždy izolovaná koinApplication {} – nikdy startKoin/startPokladnaDi (globální stav mezi testy).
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

    @Test
    fun grafVytvoriDomuViewModel() {
        val app = koinApplication {
            modules(pokladnaModuly + module { single { SestaveniInfo(jeLadici = false) } })
        }
        try {
            val vm = app.koin.get<DomuViewModel>()
            assertFalse(vm.uiState.value.diagnostikaDostupna)
        } finally {
            app.close()
        }
    }

    @Test
    fun grafVLadicimSestaveniNabizDiagnostiku() {
        val app = koinApplication {
            modules(pokladnaModuly + module { single { SestaveniInfo(jeLadici = true) } })
        }
        try {
            assertTrue(app.koin.get<DomuViewModel>().uiState.value.diagnostikaDostupna)
        } finally {
            app.close()
        }
    }
}
