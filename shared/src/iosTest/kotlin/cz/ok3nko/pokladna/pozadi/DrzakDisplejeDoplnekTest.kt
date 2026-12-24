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
     * S3 (docs/52 kap. 4.6a: „po 60 min se znovu zapne až dalším prodejem nebo návratem do popředí“): přechodná
     * blokace po stropu (např. `PODPIS` z N14, která sama zmizí) okno nevynuluje.
     */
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

    /** S3: dočasně zavřená fronta (`null`, např. znovuotevření DB) po stropu okno neobnoví – není to prodej. */
    @Test
    fun docasneZavrenaFrontaPoStropuOknoNeobnovi() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60 * minuta)
        runCurrent()
        assertFalse(s.ucinny)
        s.fronta.value = null
        runCurrent()
        s.fronta.value = stavFronty(1)
        runCurrent()
        assertFalse(s.ucinny, "stejný počet čekajících po znovuotevření není prodej")
    }

    /** S3: blokace uvnitř okna okno nevynuluje – po odblokování displej doběhne do původních 60 min. */
    @Test
    fun blokaceUvnitrOknaOknoNeprodlouzi() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(30 * minuta)
        s.fronta.value = stavFronty(1, blokace = setOf(Blokace.PODPIS))
        runCurrent()
        assertFalse(s.ucinny)
        advanceTimeBy(20 * minuta)
        s.fronta.value = stavFronty(1)
        runCurrent()
        assertTrue(s.ucinny, "po odblokování znovu zapnuto")
        advanceTimeBy(10 * minuta - 1)
        runCurrent()
        assertTrue(s.ucinny)
        advanceTimeBy(1)
        runCurrent()
        assertFalse(s.ucinny, "strop 60 min od prvního zapnutí, ne od odblokování")
    }

    /** Prodej do prázdné fronty (vše odesláno) začne nové okno, i když staré ještě neuplynulo. */
    @Test
    fun prodejDoPrazdneFrontyZacneNoveOkno() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(50 * minuta)
        s.fronta.value = stavFronty(0)
        runCurrent()
        s.fronta.value = stavFronty(1)
        runCurrent()
        assertTrue(s.ucinny)
        advanceTimeBy(60 * minuta - 1)
        runCurrent()
        assertTrue(s.ucinny, "nové okno 60 min od prodeje")
    }

    /** Opětovné zapnutí volby začne nové okno. */
    @Test
    fun zapnutiVolbyPoStropuZacneNoveOkno() = runTest {
        val s = S(this)
        runCurrent()
        advanceTimeBy(60 * minuta)
        runCurrent()
        assertFalse(s.ucinny)
        s.nastaveni.value = false
        runCurrent()
        s.nastaveni.value = true
        runCurrent()
        assertTrue(s.ucinny)
    }

    /**
     * O8: neaktivní aplikace (`willResignActive`: Ovládací centrum, hovor) displej vrátí systému, ale popředí ani
     * okno nemění: po `didBecomeActive` se znovu zapne do původních 60 min.
     */
    @Test
    fun neaktivniAplikaceDisplejVypneOknoNeresetuje() = runTest {
        val aktivni = MutableStateFlow(true)
        val zapisy = mutableListOf<Boolean>()
        val drzak = DrzakDispleje(
            nastaveni = MutableStateFlow(true),
            fronta = MutableStateFlow(stavFronty(1)),
            popredi = MutableStateFlow(Popredi(viditelne = true, odemceno = true)),
            monoMs = { testScheduler.currentTime },
            displej = ZapisDispleje { zapisy += it },
            scope = backgroundScope,
            aktivni = aktivni,
        )
        drzak.start()
        runCurrent()
        assertTrue(drzak.nezhasina.value)
        advanceTimeBy(30 * minuta)
        aktivni.value = false
        runCurrent()
        assertFalse(drzak.nezhasina.value)
        aktivni.value = true
        runCurrent()
        assertTrue(drzak.nezhasina.value)
        advanceTimeBy(30 * minuta)
        runCurrent()
        assertFalse(drzak.nezhasina.value, "okno 60 min od prvního zapnutí")
        assertEquals(listOf(true, false, true, false), zapisy)
    }

    /** `AktivitaAplikaceIos`: začíná aktivní, `willResignActive` → false, `didBecomeActive` → true. */
    @Test
    fun aktivitaAplikace() {
        val zdroj = FakeZdrojAplikace()
        val a = AktivitaAplikaceIos()
        zdroj.pripoj(a)
        assertTrue(a.aktivni.value)
        zdroj.deaktivace()
        assertFalse(a.aktivni.value)
        zdroj.aktivace()
        assertTrue(a.aktivni.value)
    }

    /**
     * S2: hodnota se čte až v bloku na hlavním vlákně. Bloky zařazené v opačném pořadí, než se stav měnil (souběh
     * vláken), musí skončit zápisem **aktuálního** stavu; složení držák ∨ QR.
     */
    @Test
    fun slozeniDisplejeZapisujeAktualniStav() {
        val bloky = mutableListOf<() -> Unit>()
        val zapisy = mutableListOf<Boolean>()
        val d = SlozeniDispleje(naHlavnim = { bloky += it }, zapis = { zapisy += it })
        d.nezhasinat(true)
        d.nezhasinat(false)
        bloky.reversed().forEach { it() }
        assertEquals(listOf(false, false), zapisy, "poslední zápis = aktuální stav (false)")
        bloky.clear()
        zapisy.clear()
        d.qrObrazovka(true)
        d.nezhasinat(true)
        d.nezhasinat(false)
        bloky.forEach { it() }
        assertEquals(listOf(true, true, true), zapisy, "QR drží displej i po vypnutí držáku")
        bloky.clear()
        zapisy.clear()
        d.qrObrazovka(false)
        bloky.forEach { it() }
        assertEquals(listOf(false), zapisy)
    }
}
