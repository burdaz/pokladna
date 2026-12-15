package cz.ok3nko.pokladna.core.cas

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/29 kap. 2.2, 2.3: odhad z kotvy, drift, expirace podle mono, kontrola spánku. */
class KotvaCasuTest {
    private val k = Kotva(TED * 1000 + 500, 100_000, 1_000, pokusId = 7, trzbaId = 5)

    private fun odhad(tedS: Long, mono: Long, zivy: Boolean = true, maxTrzba: Long = 0) =
        VypocetCasu.odhad(k, tedS, mono, zivy, maxTrzba)

    @Test
    fun odhadPoCaseSeZmenou() {
        assertEquals(0, assertNotNull(odhad(TED, 100_000)).odchylkaMs)
        // po hodině se shodným během hodin
        assertEquals(0, assertNotNull(odhad(TED + 3_600, 100_000 + 3_600_000)).odchylkaMs)
        // obsluha posunula hodiny o +60 s: odchylka +60 s, kotva se nehýbe
        assertEquals(60_000, assertNotNull(odhad(TED + 3_660, 100_000 + 3_600_000)).odchylkaMs)
    }

    @Test
    fun nejistotaRosteDriftem() {
        // 1 000 + 500 + stari/10 000 (100 ppm)
        assertEquals(1_500, assertNotNull(odhad(TED, 100_000)).nejistotaMs)
        assertEquals(1_500 + 360, assertNotNull(odhad(TED + 3_600, 100_000 + 3_600_000)).nejistotaMs)
        // 24 h → 8,6 s driftu
        val o = assertNotNull(odhad(TED + 86_400, 100_000 + VypocetCasu.MAX_STARI_KOTVY_MS))
        assertEquals(1_500 + 8_640, o.nejistotaMs)
    }

    @Test
    fun expirace24hPodleMonoNeTed() {
        assertNotNull(odhad(TED, 100_000 + VypocetCasu.MAX_STARI_KOTVY_MS))
        assertNull(odhad(TED, 100_000 + VypocetCasu.MAX_STARI_KOTVY_MS + 1))
        // skok `ted` o +25 h kotvu nezruší (mono běží normálně): odchylka je 25 h
        val o = assertNotNull(odhad(TED + 25 * 3_600, 100_000 + 1_000))
        assertEquals(25 * 3_600_000L - 1_000, o.odchylkaMs)
    }

    @Test
    fun monoZpetNeniOdhadAKotvaZustava() {
        assertNull(odhad(TED, 99_999))
        // kotva se nemaže: pozdější čtení ji zase použije
        assertNotNull(odhad(TED, 100_000))
    }

    @Test
    fun bezPriznakuZivyNeniOdhad() {
        assertNull(odhad(TED, 100_000, zivy = false))
    }

    @Test
    fun kotvaZTohotoBehu() {
        assertTrue(assertNotNull(odhad(TED, 100_000, maxTrzba = 4)).kotvaZTohotoBehu)
        assertFalse(assertNotNull(odhad(TED, 100_000, maxTrzba = 5)).kotvaZTohotoBehu)
        assertEquals(7, assertNotNull(odhad(TED, 100_000)).kotvaPokusId)
    }

    // ----- kontrola spánku (kap. 2.3)

    private fun nova(dMono: Long, dFsMs: Long, n: Long = 1_000) =
        Kotva(k.casFsMs + dFsMs, k.monoMs + dMono, n, pokusId = 8, trzbaId = 6)

    @Test
    fun spankuSoulad() {
        assertNull(VypocetCasu.nesouladSpanku(k, nova(3_600_000, 3_600_000)))
        // drift a rozdíl uzlů FS do limitu: n1 + n2 + 360 + 5 000
        assertNull(VypocetCasu.nesouladSpanku(k, nova(3_600_000, 3_600_000 + 1_000 + 1_000 + 360 + 5_000)))
        assertEquals(
            7_361L,
            VypocetCasu.nesouladSpanku(k, nova(3_600_000, 3_600_000 + 7_361)),
        )
    }

    @Test
    fun spankuSeStojicimiHodinamiSeOdhali() {
        // zařízení spalo 8 h, monotónní hodiny stály (příznak „true“, ale chyba): FS šel o 8 h dál
        val rozdil = VypocetCasu.nesouladSpanku(k, nova(dMono = 10_000, dFsMs = 8 * 3_600_000L))
        assertNotNull(rozdil)
        assertTrue(rozdil > 8 * 3_600_000L - 20_000)
    }

    @Test
    fun spankuNeposuzujeStaroAZpet() {
        assertNull(VypocetCasu.nesouladSpanku(k, nova(-1, 1_000_000)))
        assertNull(VypocetCasu.nesouladSpanku(k, nova(VypocetCasu.MAX_STARI_KOTVY_MS + 1, 0)))
    }
}
