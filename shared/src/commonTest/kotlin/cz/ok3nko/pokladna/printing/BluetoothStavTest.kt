package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BluetoothStavTest {
    private class Platforma(var nyni: StavBluetoothUi) : BluetoothPlatformy {
        var jdeOtevrit = true
        var zadosti = 0

        override fun stav() = nyni

        override fun zadejOpravneni() {
            zadosti++
        }

        override fun zapni() = jdeOtevrit

        override fun otevriParovani() = jdeOtevrit

        override fun otevriNastaveniAplikace() = jdeOtevrit
    }

    @Test
    fun zamitnutiNabidneNastaveniAPovoleniPoNavratuHoZrusi() {
        val p = Platforma(StavBluetoothUi.CHYBI_OPRAVNENI)
        val b = BluetoothStav(p)
        assertFalse(b.odmitnuto, "před žádostí se zamítnutí netvrdí")
        b.povolit()
        assertEquals(1, p.zadosti)
        b.poZadosti()
        assertTrue(b.odmitnuto)
        b.obnov()
        assertTrue(b.odmitnuto, "návrat beze změny")

        p.nyni = StavBluetoothUi.VYPNUTY
        b.obnov()
        assertFalse(b.odmitnuto)
        assertEquals(StavBluetoothUi.VYPNUTY, b.stav)
    }

    @Test
    fun povolenaZadostNeniZamitnuti() {
        val p = Platforma(StavBluetoothUi.CHYBI_OPRAVNENI)
        val b = BluetoothStav(p)
        b.povolit()
        p.nyni = StavBluetoothUi.ZAPNUTY
        b.poZadosti()
        assertFalse(b.odmitnuto)
        assertEquals(StavBluetoothUi.ZAPNUTY, b.stav)
    }

    @Test
    fun neotevreneNastaveniUkazeNavodDoZapnuti() {
        val p = Platforma(StavBluetoothUi.VYPNUTY)
        val b = BluetoothStav(p)
        for (krok in listOf(b::zapnout, b::otevriParovani, b::otevriNastaveniAplikace)) {
            p.jdeOtevrit = false
            krok()
            assertTrue(b.nastaveniSelhalo)
            p.jdeOtevrit = true
            krok()
            assertFalse(b.nastaveniSelhalo)
        }
        p.jdeOtevrit = false
        b.zapnout()
        p.nyni = StavBluetoothUi.ZAPNUTY
        b.obnov()
        assertFalse(b.nastaveniSelhalo)
    }
}
