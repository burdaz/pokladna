package cz.ok3nko.pokladna.prodej

import kotlin.test.Test
import kotlin.test.assertEquals

class RozlozeniProdejeTest {
    /** Šířky zleva proti tabulce v celých dp (±1 dp zaokrouhlení) a se součtem přesně na celý řádek. */
    private fun overSirky(w: Int, min: Int, kombi: Int, qr: Int, hotove: Int) {
        val s = sirkyPlateb(w.toFloat(), min.toFloat())
        val popis = "w=$w min=$min: $s"
        assertEquals(w.toFloat(), s.kombi + s.qr + s.hotove, TOLERANCE, popis)
        assertEquals(kombi.toFloat(), s.kombi, 1f, popis)
        assertEquals(qr.toFloat(), s.qr, 1f, popis)
        assertEquals(hotove.toFloat(), s.hotove, 1f, popis)
    }

    /** Tabulka z docs/57: šířky 411, 360 a 320 dp (W = bez okrajů a dvou mezer). */
    @Test
    fun sirkyPlatebPodleDispleje() {
        // 100 %: 1 : 2 : 2
        overSirky(363, min = 61, kombi = 73, qr = 145, hotove = 145)
        overSirky(312, min = 61, kombi = 62, qr = 125, hotove = 125)
        overSirky(272, min = 61, kombi = 61, qr = 102, hotove = 109)
        // 200 % nelineárně: levé roste na úkor QR
        overSirky(363, min = 98, kombi = 98, qr = 120, hotove = 145)
        overSirky(312, min = 98, kombi = 98, qr = 89, hotove = 125)
        // strop třetiny: 320 dp a lineárních 200 %
        overSirky(272, min = 98, kombi = 91, qr = 72, hotove = 109)
        overSirky(272, min = 112, kombi = 91, qr = 72, hotove = 109)
        overSirky(312, min = 112, kombi = 104, qr = 83, hotove = 125)
        overSirky(363, min = 112, kombi = 112, qr = 106, hotove = 145)
    }

    @Test
    fun uzkyPopisekNezmensiLevePodPetinu() = overSirky(300, min = 10, kombi = 60, qr = 120, hotove = 120)

    private companion object {
        const val TOLERANCE = 0.01f
    }
}
