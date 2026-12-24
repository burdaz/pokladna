package cz.ok3nko.pokladna.di

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KodVerzeTest {
    @Test
    fun platneVerze() {
        assertEquals(300, kodVerze("0.3.0"))
        assertEquals(10203, kodVerze("1.2.3"))
        assertEquals(999999, kodVerze("99.99.99"))
        assertEquals(1, kodVerze("0.0.1"))
    }

    @Test
    fun neplatneTvary() {
        val neplatne = listOf(
            "", "1", "1.2", "1.2.3.4", "100.0.0", "1.100.0", "1.0.100", "a.b.c", "1.2.3-beta", "v1.2.3", " 1.2.3",
            "1.2.3\n", "-1.0.0", "1..3",
        )
        for (s in neplatne) {
            assertNull(kodVerze(s), "má být null: '$s'")
        }
    }
}
