package cz.ok3nko.pokladna.core.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pevná tabulka Unicode 15.1 (docs/35 kap. 7.5): stejný výsledek na všech platformách bez ohledu na jejich Unicode. */
class UnicodeTabulkaTest {
    @Test
    fun znakyUnicode14VCfSeOdstranujiNaVsechPlatformach() {
        // U+0890/0891 jsou Cf od Unicode 14; Android 12 (Unicode 13) a Kotlin/Native je jinak neznají
        assertEquals("'=1", Csv.neutralizuj("࢐=1"))
        assertEquals("'@x", Csv.neutralizuj("࢑@x"))
        assertEquals("ab", Csv.neutralizuj("a࢐࢑b"))
        assertTrue(UnicodeTabulka.jeCf(0x890) && UnicodeTabulka.jeCf(0x891))
    }

    @Test
    fun tabulkyJsouSeraditelneBezPrekryvu() {
        for (t in listOf(UnicodeTabulka.cfRozsahy, UnicodeTabulka.zsRozsahy)) {
            assertEquals(0, t.size % 2)
            var predchozi = -1
            for (i in t.indices step 2) {
                assertTrue(t[i] <= t[i + 1] && t[i] > predchozi, "rozsah ${t[i].toString(16)}")
                predchozi = t[i + 1]
            }
        }
    }

    @Test
    fun znameHodnotyKategorii() {
        val cf = listOf(0xAD, 0x200B, 0x200D, 0x2060, 0xFEFF, 0xE0001, 0xE0041, 0x1D173)
        for (cp in cf) assertTrue(UnicodeTabulka.jeCf(cp))
        for (cp in listOf(0x20, 0xA0, 0x2003, 0x3000)) assertTrue(UnicodeTabulka.jeZs(cp))
        for (cp in listOf(0x41, 0x2028, 0xFEFE, 0x2065, 0x1F600)) assertFalse(UnicodeTabulka.jeCf(cp))
        for (cp in listOf(0x2028, 0x41, 0x180E)) assertFalse(UnicodeTabulka.jeZs(cp))
        assertTrue(UnicodeTabulka.jeZlZp(0x2028) && UnicodeTabulka.jeZlZp(0x2029))
    }
}
