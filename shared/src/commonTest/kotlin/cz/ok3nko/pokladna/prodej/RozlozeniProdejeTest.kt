package cz.ok3nko.pokladna.prodej

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    // --- výšky a rozložení (tabulky docs/57) ---

    private fun linearne(pismo: Float) = vyskyProdeje(pismo) { it * pismo }

    /** 200 % na Androidu 14+: nelineární převod sp (řádkování podle náhledu 4b). */
    private val nelinearni200 = vyskyProdeje(2f) { sp -> NELINEARNI.getValue(sp) }

    @Test
    fun vyskyBloku() {
        val v100 = linearne(1f)
        assertEquals(listOf(62f, 64f, 52f, 80f, 64f, 230f), v100.bloky())
        assertEquals(50f, v100.radekKosiku)
        val v130 = linearne(1.3f)
        val tabulka130 = listOf(110f, 77f, 63f, 81f, 64f, 230f)
        v130.bloky().forEachIndexed { i, v -> assertEquals(tabulka130[i], v, 1f, "blok $i") }
        assertEquals(65f, v130.radekKosiku, TOLERANCE)
        assertEquals(listOf(110f, 59f, 94f, 64f, 230f), nelinearni200.bloky().filterIndexed { i, _ -> i != 1 })
        assertEquals(73f, nelinearni200.radekKosiku)
    }

    private fun VyskyProdeje.bloky() = listOf(lista, predvolby, zaplaceni, platby, zadani, klavesnice)

    @Test
    fun rozlozeniPodleDispleje() {
        fun over(vyska: Int, vysky: VyskyProdeje, pismo: Float, ocekavano: Rozlozeni) =
            assertEquals(ocekavano, rozlozeniProdeje(vyska.toFloat(), vysky, pismo), "výška $vyska, písmo $pismo")
        val v100 = linearne(1f)
        listOf(836, 722, 698).forEach { over(it, v100, 1f, Rozlozeni.PLNE) }
        over(715, linearne(1.3f), 1.3f, Rozlozeni.PLNE)
        listOf(709, 685).forEach { over(it, nelinearni200, 2f, Rozlozeni.SETRNE) }
        // 360×640: ostrá a TEST ještě jeden řádek, zkouška už ne
        over(568, v100, 1f, Rozlozeni.SETRNE)
        over(538, v100, 1f, Rozlozeni.SETRNE)
        over(520, v100, 1f, Rozlozeni.POSUVNE)
        over(568, nelinearni200, 2f, Rozlozeni.POSUVNE)
        over(496, v100, 1f, Rozlozeni.POSUVNE)
    }

    /** Nad 130 % písma jsou předvolby v liště, i kdyby se vešly. */
    @Test
    fun prahPisma() {
        assertEquals(Rozlozeni.PLNE, rozlozeniProdeje(900f, linearne(1.3f), 1.3f))
        assertEquals(Rozlozeni.SETRNE, rozlozeniProdeje(900f, linearne(1.31f), 1.31f))
    }

    @Test
    fun hranaPresneJednohoRadku() {
        val v = linearne(1f)
        assertEquals(Rozlozeni.PLNE, rozlozeniProdeje(602f, v, 1f))
        assertEquals(Rozlozeni.SETRNE, rozlozeniProdeje(601f, v, 1f))
        assertEquals(Rozlozeni.SETRNE, rozlozeniProdeje(538f, v, 1f))
        assertEquals(Rozlozeni.POSUVNE, rozlozeniProdeje(537f, v, 1f))
    }

    // --- posuvné rozložení ---

    @Test
    fun spodekPodleTabulky() {
        assertEquals(426f, linearne(1f).spodek)
        assertEquals(465f, nelinearni200.spodek)
        assertEquals(504f, linearne(2f).spodek)
    }

    /**
     * V klidu leží „K zaplacení“ i platby (s řádkem o cizí QR i bez něj) celé ve výřezu, a to pro každý displej
     * z tabulky docs/57 a oba převody písma.
     */
    @Test
    fun klidovaPolohaUkazeCastkuAPlatby() {
        val vyrezy = listOf(458, 506, 463, 446, 434, 404, 386, 391, 374)
        for (vysky in listOf(linearne(1f), nelinearni200, linearne(2f))) {
            for (vyrez in vyrezy) {
                for (radekQr in listOf(0f, 56f)) {
                    val spodek = vysky.spodek + radekQr
                    val posun = klidovyPosun(vyrez.toFloat(), spodek)
                    // horní hrana „K zaplacení“ od horní hrany výřezu a spodní hrana plateb
                    val nahore = vyrez + posun - spodek
                    val konecPlateb = nahore + spodek - vysky.zadani - KLAVESY - MEZERA_POD_PLATBAMI
                    val popis = "výřez $vyrez, spodek $spodek"
                    assertTrue(nahore >= 0f, popis)
                    assertTrue(konecPlateb <= vyrez, popis)
                }
            }
        }
    }

    @Test
    fun klidovyPosunJenKdyzSeSpodekNevejde() {
        assertEquals(0f, klidovyPosun(458f, 426f))
        assertEquals(19f, klidovyPosun(446f, 465f))
        assertEquals(70f, klidovyPosun(434f, 504f))
    }

    private companion object {
        const val TOLERANCE = 0.01f

        /** Klávesnice se spodním okrajem. */
        const val KLAVESY = 222f
        const val MEZERA_POD_PLATBAMI = 16f
        val NELINEARNI = mapOf(20 to 33f, 22 to 35f, 24 to 35f, 26 to 38f, 38 to 45f)
    }
}
