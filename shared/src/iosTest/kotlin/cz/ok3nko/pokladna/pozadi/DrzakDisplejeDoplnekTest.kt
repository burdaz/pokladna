package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Doplněk k `DrzakDisplejeTest` (docs/52 kap. 4.6a, N1): výchozí stavy bez fronty a s blokací, okno se dalším
 * prodejem neprodlužuje, nové okno až po prodeji po stropu, zrušení scope vrátí displej systému, zápis jen při změně.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DrzakDisplejeDoplnekTest {
    private class S(
        test: TestScope,
        scope: CoroutineScope = test.backgroundScope,
        nastaveni: Boolean = true,
        fronta: StavFronty? = stavFronty(1),
        viditelne: Boolean = true,
    ) {
        val nastaveni = MutableStateFlow(nastaveni)
        val fronta = MutableStateFlow(fronta)
        val popredi = MutableStateFlow(Popredi(viditelne = viditelne, odemceno = viditelne))
        val zapisy = mutableListOf<Boolean>()
        val drzak = DrzakDispleje(
            nastaveni = this.nastaveni,
            fronta = this.fronta,
            popredi = popredi,
            monoMs = { test.testScheduler.currentTime },
            displej = ZapisDispleje { zapisy += it },
            scope = scope,
        )
        val job = drzak.start()
        val ucinny: Boolean get() = drzak.nezhasina.value
    }

    private val minuta = 1.minutes.inWholeMilliseconds

    @Test
    fun bezOtevreneFrontyNikdyNezapne() = runTest {
        val s = S(this, fronta = null)
        runCurrent()
        assertFalse(s.ucinny)
        assertTrue(s.zapisy.none { it })
    }

    @Test
    fun blokovanaFrontaOdStartuNikdyNezapne() = runTest {
        val s = S(this, fronta = stavFronty(3, blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT)))
        runCurrent()
        assertFalse(s.ucinny)
        assertTrue(s.zapisy.none { it })
    }

    @Test
    fun startNaPozadiNezapneAzPoNavratu() = runTest {
        val s = S(this, viditelne = false)
        runCurrent()
        assertFalse(s.ucinny)
        s.popredi.value = Popredi(viditelne = true, odemceno = true)
        runCurrent()
        assertTrue(s.ucinny)
    }

    @Test
    fun zapnutiVolbyZapneDispleji() = runTest {
        val s = S(this, nastaveni = false)
        runCurrent()
        assertFalse(s.ucinny)
        s.nastaveni.value = true
        runCurrent()
        assertTrue(s.ucinny)
        assertEquals(listOf(true), s.zapisy)
    }

    /** Další prodej uvnitř okna strop neprodlouží: 60 min běží od prvního zapnutí. */
    @Test
    fun prodejUvnitrOknaStropNeprodlouzi() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(30 * minuta)
        s.fronta.value = stavFronty(2)
        runCurrent()
        advanceTimeBy(30 * minuta - 1)
        runCurrent()
        assertTrue(s.ucinny)
        advanceTimeBy(1)
        runCurrent()
        assertFalse(s.ucinny, "strop 60 min od prvního zapnutí")
    }

    /** Po stropu: odeslání části tržeb (pokles) okno neobnoví, nový prodej (nárůst) ano. */
    @Test
    fun poStropuPoklesNeobnoviNarustAno() = runTest {
        val s = S(this, fronta = stavFronty(3))
        runCurrent()
        advanceTimeBy(60 * minuta)
        runCurrent()
        assertFalse(s.ucinny)
        s.fronta.value = stavFronty(2)
        runCurrent()
        assertFalse(s.ucinny, "odeslání tržby není prodej")
        s.fronta.value = stavFronty(3)
        runCurrent()
        assertTrue(s.ucinny, "nový prodej")
    }

    /** Zápis do `UIApplication` jen při změně účinného stavu (opakované stejné stavy fronty nic nepíší). */
    @Test
    fun zapisJenPriZmene() = runTest {
        val s = S(this)
        runCurrent()
        repeat(5) {
            s.fronta.value = stavFronty(1).copy(odmitnute = it)
            runCurrent()
        }
        assertEquals(listOf(true), s.zapisy)
    }

    /** Zrušení sledování (konec scope) vrátí displej systému. */
    @Test
    fun zruseniScopeVratiDisplejSystemu() = runTest {
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job())
        val s = S(this, scope = scope)
        runCurrent()
        assertTrue(s.ucinny)
        s.job.cancel()
        runCurrent()
        assertFalse(s.ucinny)
        assertEquals(false, s.zapisy.last())
    }

    /** Strop s odemčením mimo viditelnost: `odemceno` se nehodnotí, rozhoduje jen `viditelne`. */
    @Test
    fun zmenaOdemceniVPoprediOknoNeresetuje() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60 * minuta)
        runCurrent()
        assertFalse(s.ucinny)
        s.popredi.value = Popredi(viditelne = true, odemceno = false)
        runCurrent()
        assertFalse(s.ucinny)
    }

    /**
     * NÁLEZ (docs/52 kap. 4.6a: „po 60 min se znovu zapne až dalším prodejem nebo návratem do popředí“): přechodná
     * blokace po stropu (např. `PODPIS` z N14, která sama zmizí) okno vynuluje a displej se zapne na dalších 60 min
     * bez prodeje i bez návratu. Příčina `DrzakDispleje.kt` ř. 114–118 (`!podminky` nuluje `vyprselo`/`zapnutoOd`).
     * Odignorovat po opravě.
     */
    @Ignore
    @Test
    fun prechodnaBlokacePoStropuOknoNeobnovi() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60 * minuta)
        runCurrent()
        assertFalse(s.ucinny)
        s.fronta.value = stavFronty(1, blokace = setOf(Blokace.PODPIS))
        runCurrent()
        s.fronta.value = stavFronty(1)
        runCurrent()
        assertFalse(s.ucinny, "bez prodeje a bez návratu do popředí se displej znovu zapnout nesmí")
    }
}
