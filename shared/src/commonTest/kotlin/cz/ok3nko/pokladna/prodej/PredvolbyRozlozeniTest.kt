package cz.ok3nko.pokladna.prodej

import kotlin.test.Test
import kotlin.test.assertEquals

/** Řada 300 px, „Další“ 50, mezera 10, nejmenší šířka 72: strop předvolby je (300 − 50 − 2 × 10) / 2 = 115. */
class PredvolbyRozlozeniTest {
    private fun sirky(vararg prirozene: Int, max: Int = 300, dalsi: Int = 50) =
        sirkyPredvoleb(prirozene.toList(), dalsi, max, mezera = 10, minSirka = 72)

    @Test
    fun vejdouVsechnyBezDalsi() {
        assertEquals(listOf(100, 100), sirky(100, 100))
        // tři nejmenší: 72 + 10 + 72 + 10 + 72 = 236
        assertEquals(listOf(72, 72, 72), sirky(30, 30, 30))
        assertEquals(emptyList(), sirky())
    }

    @Test
    fun priPretekaniSePocitaIDalsiAZbytekSeRozdeli() {
        // 80 + 10 + 80 + 10 + 50 = 230; třetí by potřebovala 320, zbylých 70 dostanou dvě viditelné
        assertEquals(listOf(115, 115), sirky(80, 80, 80, 80))
        // zbytek po dělení dostane první
        assertEquals(listOf(116, 115), sirky(80, 80, 80, 80, max = 301))
    }

    /** I s velmi dlouhými názvy jsou vidět dvě předvolby a „Další“. */
    @Test
    fun dlouheNazvyOmeziStrop() {
        assertEquals(listOf(115, 115), sirky(500, 500, 500))
        assertEquals(listOf(115, 115), sirky(500, 500))
    }

    @Test
    fun sirokeDalsiUbereStrop() {
        // strop (300 − 90 − 20) / 2 = 95
        assertEquals(listOf(95, 95), sirky(200, 200, 200, dalsi = 90))
    }
}
