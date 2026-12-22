package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Meze a chybové cesty odesílání (docs/47 kap. 6.3); základní chování je v [OdesilacTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
class OdesilacKritickeTest {
    private val pruh = DavkaTisku(ByteArray(8) { 1 } + ByteArray(100) { 2 }, hlavicka = 8, radku = 24)

    @Test
    fun watchdogPlatiProKazdyBlokZvlast() = runTest {
        // každý zápis těsně pod mezí: dohromady víc než 10 s, přesto projde
        val spojeni = FakeSpojeni()
        spojeni.priZapisu = { _, _ -> delay(Odesilac.WATCHDOG_MS - 1) }
        val o = Odesilac(spojeni, blokB = 50, prodlevaMs = 0, cas = testTimeSource)
        val v = assertIs<VysledekOdeslani.Odeslano>(o.posli(sequenceOf(pruh)))
        assertEquals(3 * (Odesilac.WATCHDOG_MS - 1), v.dobaMs)
    }

    @Test
    fun uvazlyDruhyPruhNehlasiPrubeh() = runTest {
        val spojeni = FakeSpojeni()
        spojeni.priZapisu = { poradi, _ -> if (poradi == 4) awaitCancellation() }
        val prubeh = mutableListOf<Int>()
        assertFailsWith<WatchdogTisku> {
            Odesilac(spojeni, 50, 0, testTimeSource).posli(sequenceOf(pruh, pruh)) { prubeh += it }
        }
        assertEquals(listOf(24), prubeh)
        assertEquals(4, spojeni.bloky.size)
    }

    @Test
    fun bezProdlevySeNecekaAMereniZacinaZnovu() = runTest {
        val spojeni = FakeSpojeni()
        val o = Odesilac(spojeni, blokB = 20, prodlevaMs = 0, cas = testTimeSource)
        assertEquals(0, assertIs<VysledekOdeslani.Odeslano>(o.posli(sequenceOf(pruh))).dobaMs)
        spojeni.priZapisu = { _, _ -> delay(7) }
        val druhe = assertIs<VysledekOdeslani.Odeslano>(o.posli(sequenceOf(pruh)))
        assertEquals(108, druhe.bajtu)
        assertEquals(6 * 7, druhe.dobaMs)
    }

    @Test
    fun chybaZapisuProbublaBezDalsichZapisu() = runTest {
        val spojeni = FakeSpojeni()
        spojeni.priZapisu = { poradi, _ -> if (poradi == 1) throw ZapisOdmitnut() }
        val o = Odesilac(spojeni, blokB = 20, prodlevaMs = 0, cas = testTimeSource)
        assertFailsWith<ZapisOdmitnut> { o.posli(sequenceOf(pruh)) }
        assertEquals(1, spojeni.bloky.size)
    }

    @Test
    fun zruseniPredPrvnimBlokemPosleJenReset() = runTest {
        val spojeni = FakeSpojeni()
        val prubeh = mutableListOf<Int>()
        val o = Odesilac(spojeni, blokB = 20, prodlevaMs = 0, cas = testTimeSource) { true }
        assertTrue(assertIs<VysledekOdeslani.Zruseno>(o.posli(sequenceOf(pruh)) { prubeh += it }).dopsano)
        assertContentEquals(EscPos.init().bajty, spojeni.data)
        assertTrue(prubeh.isEmpty())
    }

    @Test
    fun zruseniPoPoslednimBlokuUzNicNemeni() = runTest {
        val spojeni = FakeSpojeni()
        val o = Odesilac(spojeni, blokB = 50, prodlevaMs = 0, cas = testTimeSource) { spojeni.bloky.size == 3 }
        assertIs<VysledekOdeslani.Odeslano>(o.posli(sequenceOf(pruh)))
        assertEquals(108, spojeni.data.size)
    }

    @Test
    fun dopsaniRespektujeBlokAProdlevu() = runTest {
        val spojeni = FakeSpojeni()
        val o = Odesilac(spojeni, blokB = 20, prodlevaMs = 25, cas = testTimeSource) { spojeni.bloky.size >= 2 }
        assertIs<VysledekOdeslani.Zruseno>(o.posli(sequenceOf(pruh, pruh)))
        // 40 B dat, zbytek 68 B po 20 a zvlášť ESC @
        assertEquals(listOf(20, 20, 20, 20, 20, 8, 2), spojeni.bloky.map { it.size })
        assertEquals(7 * 25L, testScheduler.currentTime)
        assertContentEquals(ByteArray(68), spojeni.data.copyOfRange(40, 108))
    }

    @Test
    fun dopsaniSeZtracenymSpojenimNeniVyjimka() = runTest {
        val druhy = listOf<suspend () -> Unit>(
            { throw ZapisOdmitnut() },
            { error("odpojeno") },
            { awaitCancellation() },
        )
        for (selhani in druhy) {
            // spojení zmizí při dopisování pruhu (blok 1) nebo až při ESC @ (blok 6)
            for (misto in listOf(1, 6)) {
                val spojeni = FakeSpojeni()
                spojeni.priZapisu = { poradi, _ -> if (poradi == misto) selhani() }
                val o = Odesilac(spojeni, blokB = 20, prodlevaMs = 0, cas = testTimeSource) {
                    spojeni.bloky.size >= 1
                }
                val v = assertIs<VysledekOdeslani.Zruseno>(o.posli(sequenceOf(pruh)))
                assertFalse(v.dopsano, "misto=$misto")
                assertEquals(misto, spojeni.bloky.size)
            }
        }
    }

    @Test
    fun zruseniKorutinyBehemDopisovaniPruhDokonci() = runTest {
        val spojeni = FakeSpojeni()
        val job = launch {
            Odesilac(spojeni, blokB = 20, prodlevaMs = 25, cas = testTimeSource) { spojeni.bloky.size >= 1 }
                .posli(sequenceOf(pruh))
        }
        advanceTimeBy(60) // uprostřed dopisování
        assertTrue(spojeni.bloky.size in 2..5)
        job.cancelAndJoin()
        assertEquals(110, spojeni.data.size)
        assertContentEquals(EscPos.init().bajty, spojeni.bloky.last())
    }

    @Test
    fun davkySeGenerujiLine() = runTest {
        val spojeni = FakeSpojeni()
        var vytvoreno = 0
        val davky = generateSequence {
            vytvoreno++
            pruh
        }
        val o = Odesilac(spojeni, blokB = 200, prodlevaMs = 0, cas = testTimeSource) { spojeni.bloky.size >= 3 }
        assertIs<VysledekOdeslani.Zruseno>(o.posli(davky))
        assertEquals(4, vytvoreno)
    }
}
