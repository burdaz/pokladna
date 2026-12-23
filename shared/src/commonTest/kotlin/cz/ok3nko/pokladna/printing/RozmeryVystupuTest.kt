package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.uctenka.RozmeryPdf
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Výška řádků podle stylu (S/M/L, tučné) a zarovnání v rastru 384 i 576 a v PDF (docs/51 kap. 6.1, 12). */
class RozmeryVystupuTest {
    private val meridlo = { t: String, s: StylRadku -> t.length * 0.5f * pismoMaleVelke(s) }

    private fun pismoMaleVelke(s: StylRadku) = when (s) {
        StylRadku.MALY, StylRadku.MALY_TUCNY -> 18f
        StylRadku.NORMAL, StylRadku.TUCNY -> 22f
        StylRadku.VELKY, StylRadku.NADPIS -> 30f
    }

    private fun dva(styl: StylRadku) = listOf(
        RadekVystupu.Text("a", styl, Zarovnani.VLEVO),
        RadekVystupu.Text("b", styl, Zarovnani.VLEVO),
    )

    @Test
    fun posunDalsihoRadkuZaleziNaStyluProVsechnyStylyARastry() {
        for (sirka in listOf(384, 576)) {
            val r = RozmeryVystupu.rastr(sirka)
            for (styl in StylRadku.entries) {
                val strana = r.sestav(dva(styl), meridlo)
                val y = strana.prvky.filterIsInstance<PrvekVystupu.Text>().map { it.y }
                val krok = r.pismo(styl) * r.radkovani
                assertEquals(r.okraj.toFloat(), y[0], "první řádek $styl/$sirka")
                assertEquals(r.okraj + krok, y[1], 0.001f, "druhý řádek $styl/$sirka")
                assertEquals(ceil(r.okraj + 2 * krok + r.okraj).toInt(), strana.vyska, "výška $styl/$sirka")
            }
        }
    }

    @Test
    fun konkretniVyskyRadkuVRastru() {
        val ocekavane = mapOf(
            StylRadku.MALY to 20.7f,
            StylRadku.MALY_TUCNY to 20.7f,
            StylRadku.NORMAL to 25.3f,
            StylRadku.TUCNY to 25.3f,
            StylRadku.VELKY to 34.5f,
            StylRadku.NADPIS to 34.5f,
        )
        for (sirka in listOf(384, 576)) {
            val r = RozmeryVystupu.rastr(sirka)
            for ((styl, krok) in ocekavane) {
                val y = r.sestav(dva(styl), meridlo).prvky.filterIsInstance<PrvekVystupu.Text>().map { it.y }
                assertEquals(krok, y[1] - y[0], 0.001f, "$styl/$sirka")
            }
        }
    }

    @Test
    fun poradiVysekRadkuOdMalehoPoVelky() {
        val r = RozmeryVystupu.rastr(384)
        val vyska = StylRadku.entries.associateWith { r.sestav(dva(it), meridlo).vyska }
        assertTrue(vyska.getValue(StylRadku.MALY) < vyska.getValue(StylRadku.NORMAL))
        assertTrue(vyska.getValue(StylRadku.NORMAL) < vyska.getValue(StylRadku.VELKY))
        assertEquals(vyska.getValue(StylRadku.MALY), vyska.getValue(StylRadku.MALY_TUCNY), "tučné výšku nemění")
        assertEquals(vyska.getValue(StylRadku.NORMAL), vyska.getValue(StylRadku.TUCNY))
        assertEquals(vyska.getValue(StylRadku.VELKY), vyska.getValue(StylRadku.NADPIS))
    }

    @Test
    fun dvojiceRadekMaVyskuPodleStyluAStejneYObouCasti() {
        val r = RozmeryVystupu.rastr(576)
        for (styl in StylRadku.entries) {
            val s = r.sestav(
                listOf(RadekVystupu.Dvojice("L", "P", styl), RadekVystupu.Dvojice("L", "P", styl)),
                meridlo,
            )
            val t = s.prvky.filterIsInstance<PrvekVystupu.Text>()
            assertEquals(4, t.size)
            assertEquals(t[0].y, t[1].y)
            assertEquals(t[2].y, t[3].y)
            assertEquals(r.pismo(styl) * r.radkovani, t[2].y - t[0].y, 0.001f, "$styl")
        }
    }

    @Test
    fun smiseneStylyVyskaJeSouctemKroku() {
        val r = RozmeryVystupu.rastr(384)
        val styly = listOf(StylRadku.MALY, StylRadku.VELKY, StylRadku.TUCNY, StylRadku.NADPIS)
        val radky = styly.map { RadekVystupu.Text("x", it, Zarovnani.STRED) }
        val ocekavano = ceil(r.okraj + styly.sumOf { (r.pismo(it) * r.radkovani).toDouble() }.toFloat() + r.okraj)
        assertEquals(ocekavano.toInt(), r.sestav(radky, meridlo).vyska)
    }

    @Test
    fun sirkaRastruMeniJenSirkuObsahuNeVysku() {
        val a = RozmeryVystupu.rastr(384)
        val b = RozmeryVystupu.rastr(576)
        assertEquals(376, a.sirkaObsahu)
        assertEquals(568, b.sirkaObsahu)
        for (styl in StylRadku.entries) {
            assertEquals(a.sestav(dva(styl), meridlo).vyska, b.sestav(dva(styl), meridlo).vyska, "$styl")
        }
    }

    @Test
    fun zarovnaniVRastruProVelkyTucnyText() {
        for (sirka in listOf(384, 576)) {
            val r = RozmeryVystupu.rastr(sirka)
            val sirkaTextu = meridlo("abcd", StylRadku.NADPIS)
            fun x(z: Zarovnani) = r.sestav(listOf(RadekVystupu.Text("abcd", StylRadku.NADPIS, z)), meridlo)
                .prvky.filterIsInstance<PrvekVystupu.Text>().single().x
            assertEquals(r.okraj.toFloat(), x(Zarovnani.VLEVO))
            assertEquals(r.okraj + (r.sirkaObsahu - sirkaTextu) / 2, x(Zarovnani.STRED), 0.001f)
            assertEquals((sirka - r.okraj) - sirkaTextu, x(Zarovnani.VPRAVO), 0.001f)
        }
    }

    @Test
    fun vyskaRadkuVPdfPodleStyluProVsechnyStyly() {
        for (styl in StylRadku.entries) {
            val s = RozmeryPdf.sestav(dva(styl), meridlo)
            val y = s.prvky.filterIsInstance<PrvekVystupu.Text>().map { it.y }
            assertEquals(RozmeryPdf.pismo(styl) * 1.3f, y[1] - y[0], 0.001f, "$styl")
            assertEquals(RozmeryPdf.OKRAJ.toFloat(), y[0])
        }
    }
}
