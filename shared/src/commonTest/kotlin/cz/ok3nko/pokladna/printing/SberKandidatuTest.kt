package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Sběr kandidátů skenu (docs/47 kap. 5.3): pořadí, strop 100 položek, `zna`. */
class SberKandidatuTest {
    private fun SberKandidatu.p(i: Int, rssi: Int?, tiskarna: Boolean = false, nazev: String = "n$i") =
        pridej(DruhPripojeni.BLE, adr(i), nazev, rssi, tiskarna)

    private fun adr(i: Int) = "AA:BB:CC:DD:00:" + i.toString(16).padStart(2, '0').uppercase()

    private fun List<KandidatTiskarny>.adresy() = map { it.adresa }

    @Test
    fun tiskarnyNahoreJinakPoradiNalezeniBezOhleduNaSignal() {
        val s = SberKandidatu()
        s.p(1, -90)
        s.p(2, -30)
        s.p(3, -60, tiskarna = true)
        s.p(4, -95, tiskarna = true)
        s.p(5, -10)
        assertEquals(listOf(3, 4, 1, 2, 5).map(::adr), s.seznam().adresy())
    }

    @Test
    fun obnoveniZarizeniNemeniPoradiAleJenHodnoty() {
        val s = SberKandidatu()
        s.p(1, -90)
        s.p(2, -30)
        val v = s.p(1, -10)
        assertEquals(listOf(1, 2).map(::adr), v.adresy())
        assertEquals(-10, v.first().rssi)
        assertEquals(2, v.size)
    }

    @Test
    fun nalezeniTiskarnyPozdejiJiPosuneNahoruOstatniZustanouVPoradi() {
        val s = SberKandidatu()
        s.p(1, -50)
        s.p(2, -50)
        s.p(3, -50)
        val v = s.p(3, -50, tiskarna = true)
        assertEquals(listOf(3, 1, 2).map(::adr), v.adresy())
    }

    @Test
    fun oznaceniTiskarnySeNeztratiBezSluzbyAVNovemInzeratu() {
        val s = SberKandidatu()
        s.p(1, -50, tiskarna = true)
        assertTrue(s.p(1, -40, tiskarna = false).single().pravdepodobneTiskarna)
    }

    @Test
    fun znaJenZarizeniVSeznamuVcetneVyrazenych() {
        val s = SberKandidatu()
        assertFalse(s.zna(adr(1)))
        s.p(1, -50)
        assertTrue(s.zna(adr(1)))
        assertFalse(s.zna(adr(2)))
    }

    @Test
    fun plnySeznamVyradiNejslabsiNeTiskarnuANovaSilnejsiSeVejde() {
        val s = SberKandidatu()
        repeat(SberKandidatu.MAX) { s.p(it, -40 - it) } // nejslabší je poslední (-139)
        assertEquals(SberKandidatu.MAX, s.seznam().size)
        val v = s.p(200, -20)
        assertEquals(SberKandidatu.MAX, v.size)
        assertFalse(s.zna(adr(SberKandidatu.MAX - 1)), "vypadl nejslabší")
        assertTrue(s.zna(adr(0)))
        assertEquals(adr(200), v.last().adresa, "nová je na konci, pořadí ostatních se nezměnilo")
        assertEquals((0 until SberKandidatu.MAX - 1).map(::adr), v.adresy().dropLast(1))
    }

    @Test
    fun novaSlabsiNeTiskarnaSePriPlnemSeznamuNepridaAvNicSeNezmeni() {
        val s = SberKandidatu()
        repeat(SberKandidatu.MAX) { s.p(it, -40) }
        val pred = s.seznam()
        val v = s.p(300, -90)
        assertEquals(pred, v)
        assertFalse(s.zna(adr(300)))
        // stejně silná s názvem, který řadí až za nejhoršího, také ne
        assertEquals(pred, s.p(301, -40, nazev = "zzz"))
    }

    @Test
    fun priPlnemSeznamuTiskarnaVytlaciNeTiskarnuAleNeJinouTiskarnu() {
        val s = SberKandidatu()
        repeat(SberKandidatu.MAX) { s.p(it, -50, tiskarna = it < 10) }
        val v = s.p(500, -127, tiskarna = true)
        assertEquals(SberKandidatu.MAX, v.size)
        assertTrue(s.zna(adr(500)))
        assertEquals(11, v.count { it.pravdepodobneTiskarna })
        assertTrue((0 until 10).all { s.zna(adr(it)) }, "žádná dosavadní tiskárna nevypadla")
        // plný seznam samých tiskáren: slabší tiskárna se nepřidá
        val t = SberKandidatu()
        repeat(SberKandidatu.MAX) { t.p(it, -50, tiskarna = true) }
        assertEquals(SberKandidatu.MAX, t.p(600, -80, tiskarna = true).size)
        assertFalse(t.zna(adr(600)))
    }

    @Test
    fun obnoveniZnamehoZarizeniPriPlnemSeznamuNicNevyradi() {
        val s = SberKandidatu()
        repeat(SberKandidatu.MAX) { s.p(it, -50) }
        val v = s.p(7, -120)
        assertEquals(SberKandidatu.MAX, v.size)
        assertEquals(-120, v.single { it.adresa == adr(7) }.rssi)
    }

    @Test
    fun chybejiciSignalJeNejhorsiAPriVyrazeniVypadneJakoPrvni() {
        val s = SberKandidatu()
        repeat(SberKandidatu.MAX - 1) { s.p(it, -100) }
        s.p(99, null)
        s.p(1000, -127)
        assertFalse(s.zna(adr(99)), "bez signálu vypadne před -100 i -127")
        assertTrue(s.zna(adr(1000)))
    }
}
