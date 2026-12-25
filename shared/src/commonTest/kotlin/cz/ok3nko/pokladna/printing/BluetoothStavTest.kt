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

        var hledani = false
        var zadostiHledani = 0

        override fun smiHledat() = hledani

        override fun zadejHledani() {
            zadostiHledani++
        }
    }

    /** `BLUETOOTH_SCAN` se žádá zvlášť, až s hledáním (docs/47 kap. 13.2); připojení (CONNECT) na něm nezávisí. */
    @Test
    fun opravneniKHledaniZvlastSeZamitnutimAPovolenimPoNavratu() {
        val p = Platforma(StavBluetoothUi.ZAPNUTY)
        val b = BluetoothStav(p)
        assertFalse(b.hledaniPovoleno)
        assertFalse(b.hledaniOdmitnuto)
        b.povolitHledani()
        assertEquals(1, p.zadostiHledani)
        assertEquals(0, p.zadosti, "CONNECT se nežádá")
        b.poZadostiHledani()
        assertTrue(b.hledaniOdmitnuto)
        assertEquals(StavBluetoothUi.ZAPNUTY, b.stav, "zamítnuté hledání nebrání tisku")

        p.hledani = true
        b.obnov()
        assertTrue(b.hledaniPovoleno)
        assertFalse(b.hledaniOdmitnuto)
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

    /** Přijímač `ACTION_STATE_CHANGED` jen volá `obnov`: adaptér po dotazu chvíli hlásí „zapíná se“ (O5). */
    @Test
    fun obnovZPrijimaceSledujeZmenyPoSobeIBezNavratuNaObrazovku() {
        val p = Platforma(StavBluetoothUi.VYPNUTY)
        val b = BluetoothStav(p)
        b.zapnout()
        assertEquals(StavBluetoothUi.VYPNUTY, b.stav, "dotaz se vyřídil, ale adaptér se ještě zapíná")
        // STATE_TURNING_ON: isEnabled je pořád false
        b.obnov()
        assertEquals(StavBluetoothUi.VYPNUTY, b.stav)
        // STATE_ON
        p.nyni = StavBluetoothUi.ZAPNUTY
        b.obnov()
        assertEquals(StavBluetoothUi.ZAPNUTY, b.stav)
        // vypnutí ze stahovací lišty
        p.nyni = StavBluetoothUi.VYPNUTY
        b.obnov()
        assertEquals(StavBluetoothUi.VYPNUTY, b.stav)
    }

    @Test
    fun chybaPominePoZmeneBluetoothAJenTa() {
        assertTrue(ChybaTisku.BT_VYPNUTY.pominula(StavBluetoothUi.ZAPNUTY))
        assertFalse(ChybaTisku.BT_VYPNUTY.pominula(StavBluetoothUi.VYPNUTY))
        assertFalse(ChybaTisku.BT_VYPNUTY.pominula(StavBluetoothUi.CHYBI_OPRAVNENI))
        assertTrue(ChybaTisku.CHYBI_OPRAVNENI.pominula(StavBluetoothUi.VYPNUTY))
        assertTrue(ChybaTisku.CHYBI_OPRAVNENI.pominula(StavBluetoothUi.ZAPNUTY))
        assertFalse(ChybaTisku.CHYBI_OPRAVNENI.pominula(StavBluetoothUi.CHYBI_OPRAVNENI))
        val mizejici = setOf(ChybaTisku.BT_VYPNUTY, ChybaTisku.CHYBI_OPRAVNENI, ChybaTisku.BT_OMEZENY)
        for (druh in ChybaTisku.entries - mizejici) {
            for (stav in StavBluetoothUi.entries) assertFalse(druh.pominula(stav), "$druh $stav")
        }
    }

    /** Omezení (iOS: Čas u obrazovky, správa telefonu) obsluha v aplikaci nezmění; chyba zmizí až s ním. */
    @Test
    fun omezenyBluetoothNeniZamitnutiAChybaPomineSOmezenim() {
        assertFalse(ChybaTisku.BT_OMEZENY.pominula(StavBluetoothUi.OMEZENY))
        assertTrue(ChybaTisku.BT_OMEZENY.pominula(StavBluetoothUi.ZAPNUTY))
        val p = Platforma(StavBluetoothUi.OMEZENY)
        val b = BluetoothStav(p)
        b.povolit()
        b.poZadosti()
        assertFalse(b.odmitnuto)
        assertFalse(b.ios, "výchozí platforma je Android")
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
