package cz.ok3nko.pokladna.jadro

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** `runTest` s Main dispatcherem sdíleným s testem (viewModelScope běží okamžitě, virtuální čas společný). */
@OptIn(ExperimentalCoroutinesApi::class)
fun testVm(blok: suspend TestScope.() -> Unit) {
    val d = UnconfinedTestDispatcher()
    Dispatchers.setMain(d)
    try {
        runTest(d) { blok() }
    } finally {
        Dispatchers.resetMain()
    }
}
