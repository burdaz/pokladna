package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OdesilacTest {
    private val pruh = DavkaTisku(ByteArray(8) { 1 } + ByteArray(100) { 2 }, hlavicka = 8, radku = 24)

    @Test
    fun blokJeMinimumPaketuAZapisuNejmene20() {
        assertEquals(180, Odesilac.blok(180, 512))
        assertEquals(100, Odesilac.blok(180, 100))
        assertEquals(20, Odesilac.blok(20, 512))
        assertEquals(20, Odesilac.blok(180, 3))
    }

    @Test
    fun davkySeNeslucujiAProdlevaSeMeri() = runTest {
        val spojeni = FakeSpojeni()
        val prubeh = mutableListOf<Int>()
        val o = Odesilac(spojeni, blokB = 50, prodlevaMs = 25, cas = testTimeSource)
        val v = assertIs<VysledekOdeslani.Odeslano>(o.posli(sequenceOf(pruh, pruh)) { prubeh += it })
        assertEquals(listOf(50, 50, 8, 50, 50, 8), spojeni.bloky.map { it.size })
        assertEquals(216, v.bajtu)
        assertEquals(150, v.dobaMs)
        assertEquals(listOf(24, 48), prubeh)
    }

    @Test
    fun zruseniUprostredPruhuDopiseNulyAReset() = runTest {
        val spojeni = FakeSpojeni()
        var zrus = false
        spojeni.priZapisu = { poradi, _ -> if (poradi == 0) zrus = true }
        val o = Odesilac(spojeni, blokB = 4, prodlevaMs = 0, cas = testTimeSource) { zrus }
        val v = assertIs<VysledekOdeslani.Zruseno>(o.posli(sequenceOf(pruh, pruh)))
        assertTrue(v.dopsano)
        val data = spojeni.data
        // celý jeden pruh (hlavička skutečná, zbytek nulami) a ESC @
        assertEquals(108 + 2, data.size)
        assertContentEquals(ByteArray(8) { 1 }, data.copyOfRange(0, 8))
        assertContentEquals(ByteArray(100), data.copyOfRange(8, 108))
        assertContentEquals(EscPos.init().bajty, data.copyOfRange(108, 110))
    }

    @Test
    fun watchdogPoDesetiSekundach() = runTest {
        val spojeni = FakeSpojeni()
        spojeni.priZapisu = { _, _ -> awaitCancellation() }
        val o = Odesilac(spojeni, blokB = 20, prodlevaMs = 0, cas = testTimeSource)
        assertFailsWith<WatchdogTisku> { o.posli(sequenceOf(pruh)) }
        assertEquals(Odesilac.WATCHDOG_MS, testScheduler.currentTime)
    }
}
