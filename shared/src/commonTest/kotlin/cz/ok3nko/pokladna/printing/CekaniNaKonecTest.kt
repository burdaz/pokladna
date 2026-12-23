package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Čekání na potvrzení konce úlohy ve virtuálním čase s falešnou tiskárnou (docs/47 kap. 13.4, O1). */
@OptIn(ExperimentalCoroutinesApi::class)
class CekaniNaKonecTest {
    private class Odpojeno : Exception()

    private class S(test: TestScope) {
        val spojeni = FakeSpojeni()
        val prijem = spojeni.sPrijmem(test.testTimeSource)
        val cekani = CekaniNaKonec(test.testTimeSource)
        var zrusit = false

        suspend fun over(limitMs: Long = LIMIT, minimumMs: Long = 0) =
            cekani.over(spojeni, prijem, limitMs, minimumMs) { zrusit }
    }

    private fun TestScope.over(s: S, limitMs: Long = LIMIT, minimumMs: Long = 0): KonecUlohy {
        var konec: KonecUlohy? = null
        val uloha = launch { konec = s.over(limitMs, minimumMs) }
        testScheduler.advanceUntilIdle()
        assertTrue(uloha.isCompleted)
        return checkNotNull(konec)
    }

    @Test
    fun odpovedPotvrdiAleNeDrivNezMinimum() = runTest {
        val s = S(this)
        assertEquals(KonecUlohy.POTVRZENO, over(s, minimumMs = 3_000))
        assertTrue(currentTime in 3_000..3_000 + CekaniNaKonec.KROK_MS, "$currentTime")
        assertTrue(s.spojeni.dotazZapsan)
        assertEquals(1, s.prijem.prijatoBajtu)
    }

    @Test
    fun zruseniPoPotvrzeniVratiPotvrzenoAZkratiCekani() = runTest {
        val s = S(this)
        var konec: KonecUlohy? = null
        val uloha = launch { konec = s.over(minimumMs = 3_000) }
        testScheduler.advanceTimeBy(1_000)
        s.zrusit = true
        testScheduler.advanceUntilIdle()
        assertTrue(uloha.isCompleted)
        // tiskárna už konec potvrdila: Zrušit nesmí vyvolat varování o nepotvrzeném konci
        assertEquals(KonecUlohy.POTVRZENO, konec)
        assertTrue(currentTime < 3_000, "$currentTime")
    }

    @Test
    fun odpovedBezMinimaPotvrdiHnedAPrijemSeNikdyNeblokuje() = runTest {
        val s = S(this)
        assertEquals(KonecUlohy.POTVRZENO, over(s))
        assertEquals(0, currentTime)
        assertEquals(CekaniNaKonec.BUFFER_B, s.prijem.nejvetsiCil)
    }

    @Test
    fun odpovedSeZpozdenimPotvrdiPoZpozdeni() = runTest {
        val s = S(this)
        s.prijem.zpozdeniMs = 1_200
        assertEquals(KonecUlohy.POTVRZENO, over(s))
        assertTrue(currentTime in 1_200..1_200 + CekaniNaKonec.KROK_MS, "$currentTime")
    }

    @Test
    fun bezOdpovediSkonciPresneVLimituASocketSeNezavre() = runTest {
        val s = S(this)
        s.prijem.odpoved = null
        assertEquals(KonecUlohy.NEPOTVRZENO, over(s, limitMs = 4_000))
        assertEquals(4_000, currentTime)
        // limit hlídají hodiny, ne zrušení: spojení zůstává otevřené (zavírá ho služba až po dotisku)
        assertEquals(0, s.spojeni.zavreno)
        assertEquals(4_000, s.cekani.cekaniMs)
    }

    @Test
    fun limitAMinimumSePocitajiOdVolaniTedyOdKonceZapisuDat() = runTest {
        val s = S(this)
        delay(7_000) // zápis dat trval 7 s
        val od = currentTime
        assertEquals(KonecUlohy.POTVRZENO, over(s, limitMs = 2_000, minimumMs = 1_500))
        assertTrue(currentTime - od in 1_500..1_500 + CekaniNaKonec.KROK_MS, "${currentTime - od}")
        val s2 = S(this)
        s2.prijem.odpoved = null
        val od2 = currentTime
        assertEquals(KonecUlohy.NEPOTVRZENO, over(s2, limitMs = 2_000, minimumMs = 1_500))
        assertEquals(2_000, currentTime - od2)
    }

    @Test
    fun visiciZapisDotazuSkonciPoWatchdogu() = runTest {
        val s = S(this)
        var zruseno = false
        s.spojeni.priZapisu = { _, blok ->
            if (blok.contentEquals(EscPos.dotazStavu())) {
                try {
                    awaitCancellation()
                } finally {
                    zruseno = true
                }
            }
        }
        assertEquals(KonecUlohy.NEPOTVRZENO, over(s, limitMs = 20_000))
        assertTrue(currentTime in Odesilac.WATCHDOG_MS..Odesilac.WATCHDOG_MS + CekaniNaKonec.KROK_MS, "$currentTime")
        assertTrue(zruseno, "zápis se musí zrušit, aby transport zavřel socket")
    }

    @Test
    fun zrusitBehemVisicihoZapisuDotazuUkonciCekani() = runTest {
        val s = S(this)
        var zruseno = false
        s.spojeni.priZapisu = { _, blok ->
            if (blok.contentEquals(EscPos.dotazStavu())) {
                try {
                    awaitCancellation()
                } finally {
                    zruseno = true
                }
            }
        }
        launch {
            delay(2_000)
            s.zrusit = true
        }
        assertEquals(KonecUlohy.UKONCENO_OBSLUHOU, over(s, limitMs = 20_000))
        assertTrue(currentTime in 2_000..2_000 + CekaniNaKonec.KROK_MS, "$currentTime")
        assertTrue(zruseno)
    }

    @Test
    fun zrusitBehemCekaniNaOdpovedUkonciCekani() = runTest {
        val s = S(this)
        s.prijem.odpoved = null
        launch {
            delay(1_000)
            s.zrusit = true
        }
        assertEquals(KonecUlohy.UKONCENO_OBSLUHOU, over(s, limitMs = 20_000))
        assertTrue(currentTime in 1_000..1_000 + CekaniNaKonec.KROK_MS, "$currentTime")
        assertEquals(0, s.spojeni.zavreno)
    }

    @Test
    fun samovolnyPlatnyBajtPredDotazemSeZahodiANepotvrdi() = runTest {
        val s = S(this)
        s.prijem.samovolne = byteArrayOf(0x12)
        s.prijem.odpoved = null
        assertEquals(KonecUlohy.NEPOTVRZENO, over(s, limitMs = 2_000))
        assertEquals(2_000, currentTime)
        assertEquals(1, s.cekani.prijato)
    }

    @Test
    fun samovolnyBajtPredDotazemNezabraniPotvrzeniPoDotazu() = runTest {
        val s = S(this)
        s.prijem.samovolne = byteArrayOf(0x12)
        assertEquals(KonecUlohy.POTVRZENO, over(s))
        assertEquals(2, s.cekani.prijato)
    }

    @Test
    fun neplatneBajtyNepotvrzuji() = runTest {
        for (b in listOf(0x00, 0x11, 0x13, 0x0F, 0x92, 0x93, 0x10, 0x04, 0xFF)) {
            val s = S(this)
            s.prijem.odpoved = b
            assertEquals(KonecUlohy.NEPOTVRZENO, over(s, limitMs = 500), "0x${b.toString(16)}")
        }
    }

    @Test
    fun platneStavoveBajtyPotvrzuji() = runTest {
        // pevné bity stavového bajtu: bity 1 a 4 nastavené, bity 0 a 7 vynulované; ostatní bity se nevykládají
        for (b in listOf(0x12, 0x16, 0x1A, 0x1E, 0x52, 0x72, 0x7E)) {
            val s = S(this)
            s.prijem.odpoved = b
            assertEquals(KonecUlohy.POTVRZENO, over(s), "0x${b.toString(16)}")
        }
    }

    @Test
    fun cizichBajtuVicNezStropSkonciNepotvrzenoAPametJenBuffer() = runTest {
        val s = S(this)
        s.prijem.zahlcovat = true
        assertEquals(KonecUlohy.NEPOTVRZENO, over(s, limitMs = 20_000))
        assertEquals(0, currentTime)
        assertTrue(s.prijem.prijatoBajtu in (CekaniNaKonec.STROP_B + 1)..(CekaniNaKonec.STROP_B + 64))
        assertEquals(CekaniNaKonec.BUFFER_B, s.prijem.nejvetsiCil)
        assertTrue(!s.spojeni.dotazZapsan, "zahlcené spojení dotaz nedostane")
    }

    @Test
    fun zahlceniPoDotazuSkonciNepotvrzeno() = runTest {
        val s = S(this)
        s.prijem.zahlcovatPoDotazu = true
        assertEquals(KonecUlohy.NEPOTVRZENO, over(s, limitMs = 20_000))
        assertEquals(0, currentTime)
        assertEquals(CekaniNaKonec.BUFFER_B, s.prijem.nejvetsiCil)
    }

    @Test
    fun vyjimkaCteniProbubla() = runTest {
        val s = S(this)
        s.prijem.chyba = Odpojeno()
        assertFailsWith<Odpojeno> { s.over() }
    }

    @Test
    fun vyjimkaZapisuDotazuProbubla() = runTest {
        val s = S(this)
        s.spojeni.priZapisu = { _, blok -> if (blok.contentEquals(EscPos.dotazStavu())) throw Odpojeno() }
        assertFailsWith<Odpojeno> { s.over() }
    }

    @Test
    fun dotazSePosilaJedenKratAJenPoVyprazdneni() = runTest {
        val s = S(this)
        s.prijem.samovolne = byteArrayOf(0x00, 0x0F)
        over(s)
        assertEquals(listOf(EscPos.dotazStavu().toList()), s.spojeni.bloky.map { it.toList() })
    }

    private companion object {
        const val LIMIT = 5_000L
    }
}
