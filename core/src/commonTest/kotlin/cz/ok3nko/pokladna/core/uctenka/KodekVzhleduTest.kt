package cz.ok3nko.pokladna.core.uctenka

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Kodek textu účtenky: round-trip, odmítnutí vadných hodnot a fuzz (totalita, docs/51 kap. 4.2, 12). */
class KodekVzhleduTest {
    private fun o(
        text: String,
        v: VelikostTextu = VelikostTextu.M,
        t: Boolean = false,
        z: Zarovnani = Zarovnani.STRED,
    ) = OdstavecTextu(text, v, t, z)

    @Test
    fun roundTripVsechnyVarianty() {
        val vse = buildList {
            for (v in VelikostTextu.entries) {
                for (t in listOf(false, true)) {
                    for (z in Zarovnani.entries) add(o("Děkujeme; ahoj: ěščř", v, t, z))
                }
            }
        }
        // každá varianta zvlášť (všech 18 najednou by překročilo limit počtu odstavců)
        for (odstavec in vse) {
            val jeden = listOf(odstavec)
            assertEquals(jeden, KodekVzhledu.dekodujText(KodekVzhledu.zakodujText(jeden)))
        }
        val dva = listOf(o("Prvni\nDruhy radek", VelikostTextu.L, true, Zarovnani.VLEVO), o("a", VelikostTextu.S))
        assertEquals(dva, KodekVzhledu.dekodujText(KodekVzhledu.zakodujText(dva)))
    }

    @Test
    fun presnyTvar() {
        assertEquals("T1", KodekVzhledu.zakodujText(emptyList()))
        assertEquals(
            "T1;M0C5:Ahoj!;L1R3:a;b",
            KodekVzhledu.zakodujText(listOf(o("Ahoj!"), o("a;b", VelikostTextu.L, true, Zarovnani.VPRAVO))),
        )
    }

    @Test
    fun prazdnyKonecJeVyslovnePlatny() {
        assertEquals(emptyList(), KodekVzhledu.dekodujText("T1"))
    }

    @Test
    fun textMuzeObsahovatStrednikDvojteckuALf() {
        val s = "T1;M0L12:a;M0C1:b\nx:y"
        val r = assertNotNull(KodekVzhledu.dekodujText(s))
        assertEquals(listOf(o("a;M0C1:b\nx:y", VelikostTextu.M, false, Zarovnani.VLEVO)), r)
    }

    @Test
    fun neplatneHodnoty() {
        val neplatne = listOf(
            "", "T", "1", "t1", "T2", "T2;M0C1:a", "L1;1;1;AA==", "T1;", "T1;;", "T1x", "T1 ", " T1",
            "T1;M0C1:", "T1;M0C1", "T1;M0C:a", "T1;M0C0:", "T1;M0C0:a", "T1;M0C01:a", "T1;M0C+1:a", "T1;M0C-1:a",
            "T1;M0C1000:a", "T1;M0C0001:a", "T1;M0C201:${"a".repeat(201)}", "T1;X0C1:a", "T1;MxC1:a", "T1;M2C1:a",
            "T1;M0X1:a", "T1;m0C1:a", "T1;M0c1:a", "T1;M0C1;a", "T1;M0C2:a", "T1;M0C1:ab", "T1;M0C1:a;",
            "T1;M0C1:a;M0C1", "T1;M0C2:a ", "T1;M0C1:\r", "T1;M0C1:\t", "T1;M0C1:\u00A0",
            "T1;M0C1:\u0301", "T1;M0C2:\uD83D\uDE00", "T1;M0C1:\uD83D", "T1;M0C1:\u202E", "T1;M0C1:\u0000",
            "T1;M0C1: ", "T1;M0C1:\n",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujText(s), "'${s.replace("\n", "\\n")}'")
    }

    @Test
    fun delkaSeOveriPredRozebiranim() {
        // nad limitem je hodnota odmítnuta i když má jinak platný začátek
        val platny = "T1;M0C5:Ahoj!"
        assertNotNull(KodekVzhledu.dekodujText(platny))
        assertNull(KodekVzhledu.dekodujText(platny + " ".repeat(KodekVzhledu.MAX_DELKA_TEXTU)))
        assertNull(KodekVzhledu.dekodujText("T1" + ";".repeat(KodekVzhledu.MAX_DELKA_TEXTU)))
        assertNull(KodekVzhledu.dekodujText("T1" + "9".repeat(100_000)))
    }

    @Test
    fun limityPoctuZnakuARadku() {
        fun hodnota(odstavce: List<OdstavecTextu>) = KodekVzhledu.zakodujText(odstavce)
        val osm = List(8) { o("a") }
        assertNotNull(KodekVzhledu.dekodujText(hodnota(osm)))
        assertNull(KodekVzhledu.dekodujText(hodnota(osm + o("a"))), "9 odstavců")
        val trikrat200 = List(3) { o("a".repeat(200)) }
        assertNull(KodekVzhledu.dekodujText(hodnota(trikrat200)), "600 znaků")
        val radky = List(8) { o("a\nb\nc") }
        assertNull(KodekVzhledu.dekodujText(hodnota(radky)), "24 výstupních řádků")
    }

    @Test
    fun pocetJednotekNeniPocetKodovychBodu() {
        // nepovolené znaky mimo BMP se odmítnou, ať je n jakékoli
        assertNull(KodekVzhledu.dekodujText("T1;M0C2:😀"))
        assertNull(KodekVzhledu.dekodujText("T1;M0C1:😀"))
    }

    @Test
    fun fuzzNahodneRetezceNikdyNehazi() {
        val abeceda = "T1;SML01CRL:abc ěšč\n9\uD83D\u0301\u00A0".toList()
        val r = Random(20261223)
        repeat(20_000) {
            val s = buildString {
                if (r.nextInt(3) > 0) append("T1")
                repeat(r.nextInt(0, 80)) { append(abeceda[r.nextInt(abeceda.size)]) }
            }
            overTotalitu(s)
        }
    }

    @Test
    fun fuzzMutacePlatnychHodnot() {
        val r = Random(42)
        val zaklad = listOf(
            KodekVzhledu.zakodujText(listOf(o("Děkujeme za nákup", VelikostTextu.L, true), o("Přijďte zas"))),
            KodekVzhledu.zakodujText(listOf(o("a\nb", VelikostTextu.S, false, Zarovnani.VPRAVO))),
            KodekVzhledu.zakodujText(emptyList()),
        )
        val abeceda = "T1;SMLCR019:ab \n\u0301é".toList()
        repeat(20_000) {
            val s = StringBuilder(zaklad[r.nextInt(zaklad.size)])
            repeat(r.nextInt(1, 4)) {
                when (r.nextInt(4)) {
                    0 -> if (s.isNotEmpty()) s.setCharAt(r.nextInt(s.length), abeceda[r.nextInt(abeceda.size)])
                    1 -> s.insert(r.nextInt(s.length + 1), abeceda[r.nextInt(abeceda.size)])
                    2 -> if (s.isNotEmpty()) s.deleteAt(r.nextInt(s.length))
                    else -> if (s.isNotEmpty()) s.setLength(r.nextInt(s.length))
                }
            }
            overTotalitu(s.toString())
        }
    }

    /** Nikdy výjimka; je-li výsledek platný, je kanonický (kódování dá tutéž hodnotu) a projde validací. */
    private fun overTotalitu(s: String) {
        val r = KodekVzhledu.dekodujText(s) ?: return
        assertEquals(s, KodekVzhledu.zakodujText(r), "kanonický tvar")
        assertEquals(r, ValidaceVzhledu.odstavce(r).odstavce, "platná hodnota projde validací beze změny")
    }
}
