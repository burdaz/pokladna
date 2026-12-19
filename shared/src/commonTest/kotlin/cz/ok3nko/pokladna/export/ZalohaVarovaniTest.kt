package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Varování obnovitelnosti zálohy (docs/41 kap. 3.1) putuje stavem přípravy a nerozbije jeho dekódování. */
class ZalohaVarovaniTest {
    private val info = InfoZalohy("pokladna_TEST_zaloha_20261219_1805_v1.zip", 1_800_000_000L, "ab12cd", 41L)

    @Test
    fun varovaniSeZakodujeAPrecte() {
        val s = OperaceZalohy.zakoduj(info, varovani = true)
        assertTrue(OperaceZalohy.varovani(s))
        assertEquals(info.nazevSouboru, assertNotNull(OperaceZalohy.dekoduj(s)).nazevSouboru)
    }

    @Test
    fun bezVarovaniNeniPriznak() {
        assertFalse(OperaceZalohy.varovani(OperaceZalohy.zakoduj(info)))
        assertFalse(OperaceZalohy.varovani(null))
        assertFalse(OperaceZalohy.varovani("rozbite"))
    }
}
