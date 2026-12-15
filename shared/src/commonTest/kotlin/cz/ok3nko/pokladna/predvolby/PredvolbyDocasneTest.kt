package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PredvolbyDocasneTest {
    @Test
    fun releaseMaPrazdnySeznam() {
        assertTrue(PredvolbyDocasne(SestaveniInfo(overeneProTest(ladici = false))).predvolby.value.isEmpty())
    }

    @Test
    fun ladiciMaVzoroveZaznamy() {
        assertEquals(6, PredvolbyDocasne(SestaveniInfo(overeneProTest(ladici = true))).predvolby.value.size)
    }
}
