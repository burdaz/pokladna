package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VyberCharakteristikyTest {
    private fun sig(k: String) = "0000$k-0000-1000-8000-00805f9b34fb"

    private val vlastni = "12345678-1234-5678-1234-56789abcdef0"
    private val jina = "87654321-1234-5678-1234-56789abcdef0"

    private fun ch(
        sluzba: String,
        charakteristika: String,
        write: Boolean = true,
        bezOdezvy: Boolean = false,
        notify: Boolean = false,
    ) = GattCharakteristika(sluzba, charakteristika, write, bezOdezvy, notify)

    private fun vyber(vararg c: GattCharakteristika) = VyberCharakteristiky.vyber(c.toList())

    @Test
    fun znameSluzbyVPoradiAPrednostTiskove() {
        val issc = "49535343-fe7d-4ae5-8fa9-9fafd205e455"
        val gp = "E7810A71-73AE-499D-8C15-FAA9AEF0C3F2"
        assertEquals(gp.lowercase(), vyber(ch(issc, vlastni), ch(gp, vlastni))?.sluzba)
        assertEquals(sig("2af1"), vyber(ch(sig("18f0"), vlastni), ch(sig("18f0"), sig("2af1")))?.charakteristika)
    }

    @Test
    fun vzorUartMaPrednostPredPrvniZapisovatelnou() {
        val cil = vyber(ch(jina, vlastni), ch(vlastni, jina), ch(vlastni, sig("2a00"), write = false, notify = true))
        assertEquals(vlastni, cil?.sluzba)
    }

    @Test
    fun zakazaneSluzbyNikdy() {
        val zakazane = listOf(
            sig("fe59"), "00001530-1212-efde-1523-785feabcd123", "8d53dc1d-1db7-4cd3-868b-8a527460aa84",
            "f000ffc0-0451-4000-b000-000000000000", "1d14d6ee-fd63-4fa1-bfa4-8f47b42119f0", sig("fef5"),
            "00010203-0405-0607-0809-0a0b0c0d1912", sig("1812"), sig("180a"), sig("abcd"),
            "8e400001-f315-4f60-9fb8-838830daea50", "4d434850-253d-46b3-9923-e61b8e8215d7",
            "f000ffd0-0451-4000-b000-000000000000",
        )
        for (s in zakazane) {
            val c = ch(s, vlastni, notify = true)
            assertNull(vyber(c), s)
            assertNull(VyberCharakteristiky.vyber(listOf(c), BleCil(s, vlastni, true)), "uložený $s")
        }
    }

    @Test
    fun ulozenyCilZustavaDokudHoTiskarnaNabizi() {
        val zname = ch(sig("18f0"), sig("2af1"), write = true, bezOdezvy = true)
        val dalsi = ch(vlastni, jina, write = true)
        fun vyber(u: BleCil) = VyberCharakteristiky.vyber(listOf(zname, dalsi), u)
        val znamyCil = BleCil(sig("18f0"), sig("2af1"), true)
        // obsluha přepnula typ zápisu nebo používá jinou charakteristiku než tu známou
        assertEquals(znamyCil.copy(sOdezvou = false), vyber(znamyCil.copy(sOdezvou = false)))
        assertEquals(BleCil(vlastni, jina, true), vyber(BleCil(vlastni, jina, true)))
        // typ zápisu ani charakteristiku už tiskárna nenabízí: nový výběr
        assertEquals(znamyCil, vyber(BleCil(vlastni, jina, false)))
        assertEquals(znamyCil, vyber(BleCil(vlastni, vlastni, true)))
    }

    @Test
    fun typZapisu() {
        assertTrue(vyber(ch(vlastni, jina, write = true, bezOdezvy = true))!!.sOdezvou)
        assertEquals(false, vyber(ch(vlastni, jina, write = false, bezOdezvy = true))!!.sOdezvou)
        assertNull(vyber(ch(vlastni, jina, write = false)))
    }

    @Test
    fun neplatneUuidSeZahodi() {
        assertNull(vyber(ch("18f0", "2af1")))
    }
}
