package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.crypto.MAX_P12_B
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Držák vybraného `.p12` (docs/44 kap. 5): limit, chyba čtení, nulování. */
@OptIn(ExperimentalCoroutinesApi::class)
class SouborP12Test {
    @Test
    fun nacteAPoZahozeniVynuluje() = runTest {
        val s = SouborP12()
        val bajty = byteArrayOf(1, 2, 3)
        s.nacti({ "a.p12" }, { 3 }, { bajty })
        assertEquals("a.p12", s.nazev)
        assertContentEquals(byteArrayOf(1, 2, 3), s.bajty)
        s.zahod()
        assertNull(s.nazev)
        assertNull(s.bajty)
        assertTrue(bajty.all { it == 0.toByte() })
    }

    @Test
    fun velkySouborSeNecte() = runTest {
        val s = SouborP12()
        s.nacti({ "a.p12" }, { MAX_P12_B + 1L }, { error("nesmí se číst") })
        assertEquals(ChybaSouboru.PRILIS_VELKY, s.chyba)
        assertNull(s.bajty)
    }

    @Test
    fun chybaCteniNespadneADalsiVyberJiSmaze() = runTest {
        val s = SouborP12()
        s.nacti({ "a.p12" }, { 3 }, { error("cloud bez signálu") })
        assertEquals(ChybaSouboru.NECITELNY, s.chyba)
        assertNull(s.nazev)
        s.nacti({ error("bez názvu") }, { error("bez velikosti") }, { byteArrayOf(1) })
        assertEquals(ChybaSouboru.NECITELNY, s.chyba)
        s.nacti({ "b.p12" }, { 1 }, { byteArrayOf(1) })
        assertNull(s.chyba)
        assertEquals("b.p12", s.nazev)
    }

    @Test
    fun pomalyStarsiVyberNeprepiseNovejsi() = runTest {
        val s = SouborP12()
        val pomaly = CompletableDeferred<ByteArray>()
        launch { s.nacti({ "stary.p12" }, { 1 }, { pomaly.await() }) }
        runCurrent()
        s.nacti({ "novy.p12" }, { 1 }, { byteArrayOf(7) })
        val stare = byteArrayOf(5)
        pomaly.complete(stare)
        runCurrent()
        assertEquals("novy.p12", s.nazev)
        assertContentEquals(byteArrayOf(7), s.bajty)
        assertContentEquals(byteArrayOf(0), stare)
    }
}
