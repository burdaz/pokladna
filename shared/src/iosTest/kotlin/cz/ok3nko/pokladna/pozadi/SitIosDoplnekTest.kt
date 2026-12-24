package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Doplněk k `SitIosTest` (docs/52 kap. 4.2, E7, O-3): monotónní čas zpět, odložená reakce po odchodu na pozadí,
 * víc prostředí, výjimka zpracování a základní stav `false`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SitIosDoplnekTest {
    private class Zdroj : ZdrojSite {
        var zmena: (Boolean) -> Unit = {}

        override fun spust(poZmene: (dostupna: Boolean) -> Unit) {
            zmena = poZmene
        }

        override fun zastav() = Unit
    }

    private class S(
        scope: CoroutineScope,
        prostredi: Set<EetEnvironment> = setOf(PG),
        val mono: () -> Long,
        zpracuj: suspend (EetEnvironment) -> Unit = {},
    ) {
        val zdroj = Zdroj()
        var popredi = true
        val otevrene = prostredi.toMutableSet()
        val zpracovano = mutableListOf<EetEnvironment>()
        val sit = SitIos(
            zdroj = zdroj,
            scope = scope,
            prostredi = prostredi,
            vPopredi = { popredi },
            maOtevrenou = { it in otevrene },
            zpracujSit = {
                zpracovano += it
                zpracuj(it)
            },
            monoMs = mono,
            logger = null,
        )

        fun obnov() {
            zdroj.zmena(false)
            zdroj.zmena(true)
        }
    }

    /** Základní stav `false` po startu monitoru: následný přechod na `true` je obnovení. */
    @Test
    fun zakladniStavFalsePakTrueJeObnoveni() = runTest {
        val s = S(backgroundScope, mono = { testScheduler.currentTime })
        s.sit.poAktivaci(true)
        s.zdroj.zmena(false)
        runCurrent()
        assertTrue(s.zpracovano.isEmpty())
        s.zdroj.zmena(true)
        runCurrent()
        assertEquals(listOf(PG), s.zpracovano)
    }

    /** Monotónní čas šel zpět (restart hodin, test): okno 30 s se nepočítá a reakce proběhne hned. */
    @Test
    fun monotonniCasZpetReagujeHned() = runTest {
        var t = 100_000L
        val s = S(backgroundScope, mono = { t })
        s.sit.poAktivaci(true)
        s.obnov()
        runCurrent()
        t = 50_000L
        s.obnov()
        runCurrent()
        assertEquals(2, s.zpracovano.size)
    }

    /**
     * Obnovení v okně se odloží; aplikace mezitím odejde na pozadí → odložená reakce nic nespustí, ale změna sítě
     * zůstane pro odchod z aplikace (`SIT` při `beginBackgroundTask`, O-3).
     */
    @Test
    fun odlozenaReakcePoOdchoduNicNespustiZmenaZustava() = runTest {
        val s = S(backgroundScope, mono = { testScheduler.currentTime })
        s.sit.poAktivaci(true)
        s.obnov()
        runCurrent()
        assertEquals(1, s.zpracovano.size)
        assertFalse(s.sit.spotrebujZmenuSite())
        advanceTimeBy(5_000)
        s.obnov() // v okně: odloží se na konec okna
        runCurrent()
        s.popredi = false
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(1, s.zpracovano.size, "na pozadí se SIT z popředí nespouští")
        assertTrue(s.sit.spotrebujZmenuSite(), "změna sítě čeká na odchod z aplikace")
    }

    /** Víc prostředí: `SIT` jen pro ta s otevřenou DB. */
    @Test
    fun jenProstrediSOtevrenouDb() = runTest {
        val s = S(backgroundScope, prostredi = setOf(PG, PROD), mono = { testScheduler.currentTime })
        s.otevrene -= PROD
        s.sit.poAktivaci(true)
        s.obnov()
        runCurrent()
        assertEquals(listOf(PG), s.zpracovano)
    }

    /** Výjimka zpracování se pohltí a další obnovení po okně funguje. */
    @Test
    fun vyjimkaZpracovaniNeshodiDalsiObnoveni() = runTest {
        val s = S(backgroundScope, mono = { testScheduler.currentTime }, zpracuj = { error("x") })
        s.sit.poAktivaci(true)
        s.obnov()
        runCurrent()
        advanceTimeBy(30_000)
        s.obnov()
        runCurrent()
        assertEquals(2, s.zpracovano.size)
    }

    /** Ztráta sítě (přechod na `false`) nic nespouští a změnu sítě nenastaví. */
    @Test
    fun ztrataSiteNicNespousti() = runTest {
        val s = S(backgroundScope, mono = { testScheduler.currentTime })
        s.sit.poAktivaci(true)
        s.zdroj.zmena(true)
        s.zdroj.zmena(false)
        runCurrent()
        assertTrue(s.zpracovano.isEmpty())
        assertFalse(s.sit.spotrebujZmenuSite())
    }
}
