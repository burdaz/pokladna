package cz.ok3nko.pokladna.prostredi

import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [jeStartPovolen] pro `MainActivity` (docs/27 kap. 2.4, P4 A): jen Povoleno v globálním grafu = true.
 * Jediný test s globálním Koinem – před i po každém testu se zastaví.
 */
class StavStartuAndroidTest {

    @BeforeTest
    fun setUp() {
        stopKoin()
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    private fun spustGraf(stav: StavStartu?) {
        startKoin { modules(module { if (stav != null) single<StavStartu> { stav } }) }
    }

    @Test
    fun povolenoJeTrue() {
        spustGraf(OvereneProstredi.vyhodnot(VstupyPojistky(true, ID_LADICI)))
        assertTrue(jeStartPovolen())
    }

    @Test
    fun zablokovanoJeFalse() {
        spustGraf(StavStartu.Zablokovano(DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID, "debug"))
        assertFalse(jeStartPovolen())
    }

    @Test
    fun grafBezStavuJeFalse() {
        spustGraf(null)
        assertFalse(jeStartPovolen())
    }

    @Test
    fun koinNebeziJeFalse() {
        assertFalse(jeStartPovolen())
    }
}
