package cz.ok3nko.pokladna.prodej

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PredvolbyRozlozeniTest {
    private fun rozdel(sirky: List<Int>, dalsi: Int = 50, max: Int = 300, mezera: Int = 10, rad: Int = 2) =
        rozdelPredvolby(sirky, dalsi, max, mezera, rad)

    @Test
    fun vejdouVsechnySeZlomemRadkuBezDalsi() {
        val r = rozdel(listOf(100, 100, 100, 100))
        assertEquals(4, r.pocetViditelnych)
        assertNull(r.dalsi)
        // 100+10+100 = 210, třetí (320) se nevejde → druhá řada
        assertEquals(
            listOf(PoziceZlomu(0, 0), PoziceZlomu(110, 0), PoziceZlomu(0, 1), PoziceZlomu(110, 1)),
            r.pozice,
        )
    }

    @Test
    fun prazdnySeznamBezDalsi() {
        val r = rozdel(emptyList())
        assertEquals(0, r.pocetViditelnych)
        assertNull(r.dalsi)
    }

    @Test
    fun presahDvouRadUkazeDalsiAOrezePredvolby() {
        // řady po dvou (210) – 5. položka by byla ve 3. řadě; Další (50) se vejde za 4. v řadě 2? 210+10+50 = 270 ≤ 300
        val r = rozdel(listOf(100, 100, 100, 100, 100))
        assertEquals(4, r.pocetViditelnych)
        assertEquals(PoziceZlomu(220, 1), r.dalsi)
    }

    @Test
    fun dalsiSeMusiVejitTakOrizneSeVic() {
        // Další široká (150): za 4. (konec 210) se nevejde (210+10+150 > 300) → jen 3 předvolby, Další vedle třetí
        val r = rozdel(listOf(100, 100, 100, 100, 100), dalsi = 150)
        assertEquals(3, r.pocetViditelnych)
        assertEquals(PoziceZlomu(110, 1), r.dalsi)
    }

    @Test
    fun jedenaKRadyBezPrebytkuVsechnyViditelne() {
        val r = rozdel(listOf(280, 280))
        assertEquals(2, r.pocetViditelnych)
        assertEquals(listOf(PoziceZlomu(0, 0), PoziceZlomu(0, 1)), r.pozice)
    }

    @Test
    fun treti280SirokaUkazeJenDalsi() {
        val r = rozdel(listOf(280, 280, 280), dalsi = 50)
        // Další (50) se do druhé řady vedle 280 nevejde → jen 1 předvolba + Další ve 2. řadě
        assertEquals(1, r.pocetViditelnych)
        assertEquals(PoziceZlomu(0, 1), r.dalsi)
    }

    @Test
    fun jednaRadaDalsiNaKonciRady() {
        val r = rozdel(listOf(100, 100, 100), max = 230, rad = 1)
        // 100+10+100 = 210; Další (50) se nevejde (270) ani po 1. (100+10+50 = 160 ano)
        assertEquals(1, r.pocetViditelnych)
        assertEquals(PoziceZlomu(110, 0), r.dalsi)
    }
}
