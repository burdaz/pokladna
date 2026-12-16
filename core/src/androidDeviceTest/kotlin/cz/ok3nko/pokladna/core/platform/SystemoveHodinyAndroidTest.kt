package cz.ok3nko.pokladna.core.platform

import android.os.SystemClock
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/32 kap. 4.2: základní kontrakt `systemoveHodiny()` na zařízení (Motorola, emulátor API 31). **Merge 7a.** */
internal class SystemoveHodinyAndroidTest {
    @Test
    fun monotonicMsNeklesa() {
        val h = systemoveHodiny()
        var predchozi = h.monotonicMs()
        repeat(10_000) {
            val ted = h.monotonicMs()
            assertTrue(ted >= predchozi, "monotonicMs kleslo: $predchozi → $ted")
            predchozi = ted
        }
    }

    @Test
    fun elapsedRealtimeNeniMensiNezUptime() {
        val h = systemoveHodiny()
        assertTrue(SystemClock.elapsedRealtime() >= SystemClock.uptimeMillis())
        assertTrue(h.monotonicMs() >= SystemClock.uptimeMillis() - TOLERANCE_MS, "monotonicMs ≈ elapsedRealtime")
    }

    /** Příznak spánku zůstává `false` do pilotu (docs/32 Q5 B); přepnutí vyžaduje úpravu tohoto testu. */
    @Test
    fun priznakSpankuJeFalse() {
        assertFalse(systemoveHodiny().monotonicVcetneSpanku)
    }

    @Test
    fun tedJeEpochSekundy() {
        val h = systemoveHodiny()
        val pred = System.currentTimeMillis() / 1000
        val t = h.ted()
        assertTrue(t in pred..(System.currentTimeMillis() / 1000 + 1), "ted() = epoch sekundy")
    }

    /** Za 30 s se odchylka `elapsedRealtime` od `currentTimeMillis` nezmění o víc než 20 ms (bez zásahu do času). */
    @Test
    fun driftProtiNastenneMu() {
        val h = systemoveHodiny()
        val wall0 = System.currentTimeMillis()
        val mono0 = h.monotonicMs()
        Thread.sleep(30_000)
        val dWall = System.currentTimeMillis() - wall0
        val dMono = h.monotonicMs() - mono0
        println("SystemoveHodiny drift: Δwall=$dWall ms, Δmono=$dMono ms")
        assertTrue(abs(dWall - dMono) <= 20, "drift ${dWall - dMono} ms (změna času během testu zneplatní výsledek)")
        assertTrue(dMono >= 29_000, "monotonicMs za 30 s uplynulo jen $dMono ms")
    }

    private companion object {
        const val TOLERANCE_MS = 5_000L
    }
}
