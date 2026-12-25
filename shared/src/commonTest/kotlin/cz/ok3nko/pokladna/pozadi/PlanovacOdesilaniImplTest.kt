package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.pozadi.PoprediPomoc.Companion.PG
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class PlanovacOdesilaniImplTest {

    @Test
    fun vPopredíMaPozadiRezervu60sAPoprediPresnyCas() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        val impl = PlanovacOdesilaniImpl(h.planovac, h.pozadi)
        impl.naplanuj(PG, 10.seconds)
        assertEquals(listOf(PG to 70.seconds), h.pozadi.naplanovano)
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf(Triple(10_000L, PG, Spoustec.POPREDI)), h.spusteni)
    }

    @Test
    fun vPozadiBezRezervy() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        val impl = PlanovacOdesilaniImpl(h.planovac, h.pozadi)
        impl.naplanuj(PG, 10.seconds)
        assertEquals(listOf(PG to 10.seconds), h.pozadi.naplanovano)
    }

    @Test
    fun vyjimkaZPozadiNepropadne() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.pozadi.vyhazovat = true
        val impl = PlanovacOdesilaniImpl(h.planovac, h.pozadi)
        impl.naplanuj(PG, 10.seconds)
        impl.naplanujUpozorneni(PG, 1_000)
        impl.zrusUpozorneni(PG)
        impl.vyzvaAktualizace(PG, plati = true)
    }

    /** Výzva k aktualizaci se předá pozadí (výchozí implementace v `core` nic nedělá). */
    @Test
    fun vyzvaAktualizaceSePreda() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        val impl = PlanovacOdesilaniImpl(h.planovac, h.pozadi)
        impl.vyzvaAktualizace(PG, plati = true)
        impl.vyzvaAktualizace(PG, plati = false)
        assertEquals(listOf(PG to true, PG to false), h.pozadi.vyzvy)
    }
}
