package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** `DrzakDispleje` (docs/52 kap. 4.6a, N1): každá podmínka zvlášť, samovypnutí, strop 60 min. */
@OptIn(ExperimentalCoroutinesApi::class)
class DrzakDisplejeTest {
    private class S(scope: TestScope) {
        val nastaveni = MutableStateFlow(true)
        val fronta = MutableStateFlow<StavFronty?>(stavFronty(1))
        val popredi = MutableStateFlow(Popredi(viditelne = true, odemceno = true))
        val zapisy = mutableListOf<Boolean>()
        val drzak = DrzakDispleje(
            nastaveni = nastaveni,
            fronta = fronta,
            popredi = popredi,
            monoMs = { scope.testScheduler.currentTime },
            displej = ZapisDispleje { zapisy += it },
            scope = scope.backgroundScope,
        )

        init {
            drzak.start()
        }

        val ucinny: Boolean get() = drzak.nezhasina.value
    }

    @Test
    fun vsechnyPodminkyPlatiDisplejNezhasina() = runTest {
        val s = S(this)
        runCurrent()
        assertTrue(s.ucinny)
        assertEquals(listOf(true), s.zapisy)
    }

    @Test
    fun vychoziVolbaVypnutoNeniUcinna() = runTest {
        val s = S(this)
        s.nastaveni.value = false
        runCurrent()
        assertFalse(s.ucinny)
        assertTrue(s.zapisy.all { !it }, "nikdy nezapnuto: ${s.zapisy}")
    }

    @Test
    fun vypnutaVolbaDisplejVratiSystemu() = runTest {
        val s = S(this)
        runCurrent()
        s.nastaveni.value = false
        runCurrent()
        assertFalse(s.ucinny)
        assertEquals(listOf(true, false), s.zapisy)
    }

    @Test
    fun prazdnaFrontaDisplejVypne() = runTest {
        val s = S(this)
        runCurrent()
        s.fronta.value = stavFronty(0)
        runCurrent()
        assertFalse(s.ucinny)
        s.fronta.value = null
        runCurrent()
        assertFalse(s.ucinny)
    }

    @Test
    fun blokaceDisplejVypne() = runTest {
        val s = S(this)
        runCurrent()
        s.fronta.value = stavFronty(1, blokace = setOf(Blokace.CERT_NEPOUZITELNY))
        runCurrent()
        assertFalse(s.ucinny)
        s.fronta.value = stavFronty(1)
        runCurrent()
        assertTrue(s.ucinny, "po odblokování se znovu zapne")
    }

    @Test
    fun odchodNaPozadiDisplejVypne() = runTest {
        val s = S(this)
        runCurrent()
        s.popredi.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        assertFalse(s.ucinny)
        s.popredi.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        assertTrue(s.ucinny, "návrat do popředí")
    }

    @Test
    fun poSedesatiMinutachSeVypne() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60.minutes.inWholeMilliseconds - 1)
        runCurrent()
        assertTrue(s.ucinny)
        advanceTimeBy(1)
        runCurrent()
        assertFalse(s.ucinny)
        assertEquals(listOf(true, false), s.zapisy)
        // další změna téhož stavu fronty strop neobnoví
        s.fronta.value = stavFronty(1)
        runCurrent()
        assertFalse(s.ucinny)
    }

    @Test
    fun dalsiProdejPoStropuHoZnovuZapne() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60.minutes.inWholeMilliseconds)
        runCurrent()
        assertFalse(s.ucinny)
        s.fronta.value = stavFronty(2) // přibyla čekající tržba
        runCurrent()
        assertTrue(s.ucinny)
        advanceTimeBy(60.minutes.inWholeMilliseconds - 1)
        runCurrent()
        assertTrue(s.ucinny, "nové okno 60 min")
        advanceTimeBy(1)
        runCurrent()
        assertFalse(s.ucinny)
    }

    @Test
    fun navratDoPopredPoStropuHoZnovuZapne() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60.minutes.inWholeMilliseconds)
        runCurrent()
        assertFalse(s.ucinny)
        s.popredi.value = Popredi(viditelne = false, odemceno = false)
        runCurrent()
        s.popredi.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        assertTrue(s.ucinny)
    }

    @Test
    fun odeslaniVsechTrzebPrijdeDisplejSystemu() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(10.minutes.inWholeMilliseconds)
        s.fronta.value = stavFronty(0)
        runCurrent()
        assertFalse(s.ucinny)
        assertEquals(listOf(true, false), s.zapisy)
        advanceTimeBy(120.minutes.inWholeMilliseconds)
        runCurrent()
        assertEquals(listOf(true, false), s.zapisy, "časovač po vypnutí nic nezapíše")
    }
}
