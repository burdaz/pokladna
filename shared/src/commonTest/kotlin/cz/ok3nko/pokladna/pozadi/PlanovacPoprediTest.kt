package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.pozadi.PoprediPomoc.Companion.PG
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class PlanovacPoprediTest {

    @Test
    fun casovacVPoprediSpustiPoprediVSpravnyCas() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        h.planovac.naplanuj(PG, 5.seconds)
        runCurrent()
        advanceTimeBy(4_999)
        runCurrent()
        assertTrue(h.spusteni.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(Triple(5_000L, PG, Spoustec.POPREDI)), h.spusteni)
    }

    @Test
    fun zamceneZarizeniSpustiPlan() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = false)
        runCurrent()
        h.planovac.naplanuj(PG, 1.seconds)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(Triple(1_000L, PG, Spoustec.PLAN)), h.spusteni)
    }

    @Test
    fun novyPlanNahradiPredchozi() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        h.planovac.naplanuj(PG, 5.seconds)
        runCurrent()
        h.planovac.naplanuj(PG, 10.seconds)
        runCurrent()
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(listOf(Triple(10_000L, PG, Spoustec.POPREDI)), h.spusteni)
    }

    @Test
    fun odchodDoPozadiZrusiCasovacAPredaZbyvajiciCasPozadi() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        h.planovac.naplanuj(PG, 30.seconds)
        runCurrent()
        advanceTimeBy(10_000)
        h.stav.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        assertEquals(listOf(PG to 20.seconds), h.pozadi.naplanovano)
        advanceTimeBy(60_000)
        runCurrent()
        assertTrue(h.spusteni.isEmpty(), "časovač v pozadí nesmí běžet")
    }

    @Test
    fun dlouhySlotSeVPozadiOrizneNa60s() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        h.planovac.naplanuj(PG, 600.seconds)
        runCurrent()
        h.stav.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        assertEquals(listOf(PG to 60.seconds), h.pozadi.naplanovano)
    }

    @Test
    fun odchodBezSlotuPredaPozadiJenKdyzCekajiTrzby() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        h.stav.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        assertTrue(h.pozadi.naplanovano.isEmpty())

        h.cekajici = true
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        h.stav.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        assertEquals(listOf(PG to 60.seconds), h.pozadi.naplanovano)
    }

    @Test
    fun slotZPozadiSeVPopredíSpustiPoNavratu() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        runCurrent()
        h.planovac.naplanuj(PG, 5.seconds)
        runCurrent()
        advanceTimeBy(20_000)
        runCurrent()
        assertTrue(h.spusteni.isEmpty(), "v pozadí časovač neběží")
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        assertEquals(listOf(Triple(20_000L, PG, Spoustec.POPREDI)), h.spusteni)
    }

    @Test
    fun prvniViditelnostVolaPrvniPoprediJednouDalsiNavratyPoNavratu() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        h.planovac.start()
        runCurrent()
        assertTrue(h.prvni.isEmpty() && h.navraty.isEmpty())
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        assertEquals(listOf(0L), h.prvni)
        assertTrue(h.navraty.isEmpty())

        advanceTimeBy(1_000)
        h.stav.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        advanceTimeBy(1_000)
        h.stav.value = Popredi(viditelne = true, odemceno = false)
        runCurrent()
        assertEquals(listOf(0L), h.prvni)
        assertEquals(listOf(2_000L to false), h.navraty)
    }

    @Test
    fun aktivniOdpovidaViditelnosti() = runTest {
        val h = PoprediPomoc(testScheduler, backgroundScope)
        assertFalse(h.planovac.aktivni)
        h.stav.value = Popredi(viditelne = true, odemceno = true)
        assertTrue(h.planovac.aktivni)
    }
}
