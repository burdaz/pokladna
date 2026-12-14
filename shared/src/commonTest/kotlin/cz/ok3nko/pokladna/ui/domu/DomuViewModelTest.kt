package cz.ok3nko.pokladna.ui.domu

import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DomuViewModelTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun diagnostikaDostupnaJenVLadicimSestaveni() {
        assertTrue(DomuViewModel(SestaveniInfo(overeneProTest(ladici = true))).uiState.value.diagnostikaDostupna)
    }

    @Test
    fun vReleaseDiagnostikaNedostupna() {
        assertFalse(DomuViewModel(SestaveniInfo(overeneProTest(ladici = false))).uiState.value.diagnostikaDostupna)
    }
}
