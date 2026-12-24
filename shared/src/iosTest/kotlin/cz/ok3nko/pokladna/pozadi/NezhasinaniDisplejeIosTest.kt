package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladny
import cz.ok3nko.pokladna.jadro.FakeNastaveni
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * `NezhasinaniDisplejeIos` (docs/52 kap. 4.6a): zavřené jádro ponechá poslední volbu, takže znovuotevření DB v
 * popředí nevynuluje okno 60 min v `DrzakDispleje`; vynuluje ho jen skutečné zapnutí volby.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NezhasinaniDisplejeIosTest {
    @Test
    fun zavreniAZnovuotevreniJadraPosledniVolbuPonecha() = runTest {
        val jadro = MutableStateFlow<NastaveniPokladny?>(FakeNastaveni().apply { nezhasinat = true })
        val n = NezhasinaniDisplejeIos(jadro, backgroundScope)
        runCurrent()
        assertTrue(n.zapnuto.value)
        jadro.value = null
        runCurrent()
        assertTrue(n.zapnuto.value, "zavřené jádro volbu nevynuluje")
        assertFalse(n.nastav(false), "bez jádra nelze ukládat")
        jadro.value = FakeNastaveni().apply { nezhasinat = true }
        runCurrent()
        assertTrue(n.zapnuto.value)
    }

    @Test
    fun znovuotevreniJadraNevynulujeOknoDrzaku() = runTest {
        val vlastni = FakeNastaveni()
        val jadro = MutableStateFlow<NastaveniPokladny?>(vlastni)
        val n = NezhasinaniDisplejeIos(jadro, backgroundScope)
        runCurrent()
        assertTrue(n.nastav(true))
        val zapisy = mutableListOf<Boolean>()
        val drzak = DrzakDispleje(
            nastaveni = n.zapnuto,
            fronta = MutableStateFlow(stavFronty(1)),
            popredi = MutableStateFlow(Popredi(viditelne = true, odemceno = true)),
            monoMs = { testScheduler.currentTime },
            displej = ZapisDispleje { zapisy += it },
            scope = backgroundScope,
        )
        drzak.start()
        runCurrent()
        assertTrue(drzak.nezhasina.value)

        advanceTimeBy(30.minutes)
        jadro.value = null // DB v pozadí zavřená
        runCurrent()
        jadro.value = FakeNastaveni().apply { nezhasinat = true } // znovuotevřená v popředí, volba je uložená
        runCurrent()
        assertTrue(n.zapnuto.value)
        assertTrue(drzak.nezhasina.value, "okno stále běží")

        advanceTimeBy(31.minutes)
        assertFalse(drzak.nezhasina.value, "okno 60 min se znovuotevřením neprodloužilo")
        assertEquals(listOf(true, false), zapisy)
    }

    @Test
    fun skutecneZapnutiVolbyOknoVynuluje() = runTest {
        val jadro = MutableStateFlow<NastaveniPokladny?>(FakeNastaveni())
        val n = NezhasinaniDisplejeIos(jadro, backgroundScope)
        runCurrent()
        assertTrue(n.nastav(true))
        val drzak = DrzakDispleje(
            nastaveni = n.zapnuto,
            fronta = MutableStateFlow(stavFronty(1)),
            popredi = MutableStateFlow(Popredi(viditelne = true, odemceno = true)),
            monoMs = { testScheduler.currentTime },
            displej = ZapisDispleje { },
            scope = backgroundScope,
        )
        drzak.start()
        runCurrent()
        advanceTimeBy(61.minutes)
        assertFalse(drzak.nezhasina.value, "okno vypršelo")

        assertTrue(n.nastav(false))
        runCurrent()
        assertTrue(n.nastav(true))
        runCurrent()
        assertTrue(drzak.nezhasina.value, "nové zapnutí volby = nové okno")
    }
}
