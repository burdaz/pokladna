package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.jadro.testUctenka
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RastrAKandidatiTest {
    private val cerna = 0xFF000000.toInt()
    private val bila = 0xFFFFFFFF.toInt()

    @Test
    fun prahAAlfa() {
        // černá, bílá, šedá 127 (černá), šedá 128 (bílá), průhledná, poloprůhledná černá (< 50 %), 2× černá
        val seda127 = 0xFF7F7F7F.toInt()
        val seda128 = 0xFF808080.toInt()
        val pixely = intArrayOf(cerna, bila, seda127, seda128, 0, 0x7F000000, cerna, cerna)
        assertContentEquals(byteArrayOf(0b10100011.toByte()), Rastr.zArgb(pixely, 8, 1))
    }

    @Test
    fun rastrovaSirkaNepreteceAPismoStejne() {
        for (sirka in listOf(384, 576)) {
            val r = RozmeryVystupu.rastr(sirka)
            val radky = Rozvrzeni.rozvrhni(testUctenka(), r.sirkaObsahu.toFloat()) { t, _ -> t.length * 11f }
            val s = r.sestav(radky) { t, _ -> t.length * 11f }
            assertTrue(s.vyska > 0)
            for (p in s.prvky.filterIsInstance<PrvekVystupu.Text>()) {
                assertTrue(p.x >= r.okraj && p.x + p.text.length * 11f <= sirka - r.okraj, p.text)
            }
            assertEquals(22f, r.pismo)
        }
    }

    @Test
    fun dalsiInzeratNeztratiNazevAniOznaceni() {
        val sber = SberKandidatu()
        sber.pridej(DruhPripojeni.BLE, "AA:BB:CC:DD:EE:FF", "tisk", -60, true)
        val k = sber.pridej(DruhPripojeni.BLE, "AA:BB:CC:DD:EE:FF", "", -50, false).single()
        assertEquals("tisk", k.nazev)
        assertTrue(k.pravdepodobneTiskarna)
        assertEquals(-50, k.rssi)
    }

    @Test
    fun kandidatiNejvys100SerazeniAOcisteni() {
        val sber = SberKandidatu()
        repeat(150) { sber.pridej(DruhPripojeni.BLE, "AA:BB:CC:DD:00:$it", "n\u202E$it", -100 + it % 50, false) }
        val vysledek = sber.pridej(DruhPripojeni.BLE, "AA:BB:CC:DD:A1:B2", "tisk", -127, true)
        assertEquals(SberKandidatu.MAX, vysledek.size)
        assertEquals("A1:B2", vysledek.first().konecAdresy)
        assertTrue(vysledek.none { '\u202E' in it.nazev })
        assertFalse("AA:BB" in vysledek.first().toString())
    }
}
