package cz.ok3nko.pokladna.prodej

import kotlin.test.Test
import kotlin.test.assertEquals

class PredvolbyRozlozeniTest {
    private fun pocet(sirky: List<Int>, dalsi: Int = 50, max: Int = 300) = pocetPredvoleb(sirky, dalsi, max, 10)

    @Test
    fun vejdouVsechnyBezDalsi() {
        assertEquals(2, pocet(listOf(100, 100)))
        // přesně na šířku: 145 + 10 + 145
        assertEquals(2, pocet(listOf(145, 145)))
        assertEquals(0, pocet(emptyList()))
    }

    @Test
    fun priPretekaniSePocitaIDalsi() {
        // 100+10+100+10+50 = 270; třetí předvolba by potřebovala 380
        assertEquals(2, pocet(listOf(100, 100, 100)))
        // Další 90: 310 > 300, vejde se jen jedna
        assertEquals(1, pocet(listOf(100, 100, 100), dalsi = 90))
        // bez Další by se dvě vešly, ale všechny ne
        assertEquals(1, pocet(listOf(140, 140, 140)))
    }

    /** Strop poloviny místa vedle „Další“ (`RadaPredvoleb`) zaručí dvě viditelné i s dlouhými názvy. */
    @Test
    fun dveNejsirsiPredvolbyAJesteDalsiSeVejdou() {
        val strop = (300 - 50 - 2 * 10) / 2
        assertEquals(2, pocet(listOf(strop, strop, strop)))
    }
}
