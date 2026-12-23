package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `SitIos` (docs/52 kap. 4.2, E7, O-3): monitor jen v popředí, okno 30 s, `satisfied` jen jako přechod. */
@OptIn(ExperimentalCoroutinesApi::class)
class SitIosTest {
    private class FakeSit : ZdrojSite {
        var spusteno = 0
        var zastaveno = 0
        var zmena: (Boolean) -> Unit = {}

        override fun spust(poZmene: (dostupna: Boolean) -> Unit) {
            spusteno++
            zmena = poZmene
        }

        override fun zastav() {
            zastaveno++
        }
    }

    private class S(scope: kotlinx.coroutines.CoroutineScope, mono: () -> Long) {
        val zdroj = FakeSit()
        var popredi = true
        var otevrena = true
        val zpracovano = mutableListOf<Pair<Long, EetEnvironment>>()
        val sit = SitIos(
            zdroj = zdroj,
            scope = scope,
            prostredi = setOf(PG),
            vPopredi = { popredi },
            maOtevrenou = { otevrena },
            zpracujSit = { zpracovano += mono() to it },
            monoMs = mono,
            logger = null,
        )
    }

    @Test
    fun monitorBeziJenVPoprediAZakladniStavNeniObnoveni() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        assertEquals(1, s.zdroj.spusteno)
        s.sit.poAktivaci(true)
        assertEquals(1, s.zdroj.spusteno, "už běží")
        s.zdroj.zmena(true) // první stav po startu: jen základ
        runCurrent()
        assertTrue(s.zpracovano.isEmpty())
        s.sit.poOdchoduNaPozadi()
        assertEquals(1, s.zdroj.zastaveno)
        s.sit.poOdchoduNaPozadi()
        assertEquals(1, s.zdroj.zastaveno)
    }

    @Test
    fun prechodNaSatisfiedSpustiSitJednou() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        runCurrent()
        assertEquals(listOf(0L to PG), s.zpracovano)
        s.zdroj.zmena(true) // bez přechodu nic
        runCurrent()
        assertEquals(1, s.zpracovano.size)
    }

    @Test
    fun obnoveniUvnitrOkna30sSeOdlozi() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        runCurrent()
        advanceTimeBy(10_000)
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        s.zdroj.zmena(false)
        s.zdroj.zmena(true) // druhé obnovení v okně se zahodí (čeká jedno)
        runCurrent()
        assertEquals(1, s.zpracovano.size)
        advanceTimeBy(19_999)
        runCurrent()
        assertEquals(1, s.zpracovano.size)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(0L to PG, 30_000L to PG), s.zpracovano, "nejvýš 1× za 30 s")
    }

    @Test
    fun naPozadiNeboBezOtevreneDbSeNicNespusti() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        s.otevrena = false
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        runCurrent()
        assertTrue(s.zpracovano.isEmpty())
        s.popredi = false
        advanceTimeBy(31_000)
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        runCurrent()
        assertTrue(s.zpracovano.isEmpty())
    }

    /** O-3: změna sítě se pamatuje pro odchod z aplikace a po spotřebování zmizí. */
    @Test
    fun zmenaSitePrezijeDoOdchoduASpotrebujeSe() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        assertFalse(s.sit.spotrebujZmenuSite())
        s.otevrena = false
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        assertTrue(s.sit.spotrebujZmenuSite())
        assertFalse(s.sit.spotrebujZmenuSite())
    }

    @Test
    fun provedeniSitVPoprediVynulujeZmenuSite() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        s.zdroj.zmena(false)
        s.zdroj.zmena(true)
        runCurrent()
        assertEquals(1, s.zpracovano.size)
        assertFalse(s.sit.spotrebujZmenuSite(), "pokus SIT už proběhl")
    }

    /** Monitor na pozadí neběží: návrat s obnovenou sítí je přechod i přes zastavení. */
    @Test
    fun zastaveniAZnovuspusteniZachovaStav() = runTest {
        val s = S(backgroundScope) { testScheduler.currentTime }
        s.sit.poAktivaci(true)
        s.zdroj.zmena(false)
        s.sit.poOdchoduNaPozadi()
        s.sit.poAktivaci(true)
        assertEquals(2, s.zdroj.spusteno)
        s.zdroj.zmena(true)
        runCurrent()
        assertEquals(1, s.zpracovano.size)
    }
}
