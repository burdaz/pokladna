package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ověření a normalizace vlastního textu (docs/51 kap. 6.2, 8.1, 12). */
class ValidaceVzhleduTest {
    private fun o(text: String, v: VelikostTextu = VelikostTextu.M) = OdstavecTextu(text, v)

    private fun over(vararg odstavce: OdstavecTextu) = ValidaceVzhledu.odstavce(odstavce.toList())

    /** Text přesně [n] znaků ze slov po 8 písmenech (nikdy nekončí mezerou). */
    private fun slova(n: Int) = CharArray(n) { if (it % 9 == 8 && it != n - 1) ' ' else 'a' }.concatToString()

    @Test
    fun orezOkrajuAMezerNaKonciRadkuCrlfAPrazdneOdstavce() {
        val v = over(
            o("  ahoj  \r\n  svete \r\n\n  x  \n "),
            o("   \n  "),
            o(""),
            o("\r\rdruhy\r"),
        )
        assertEquals(emptyList(), v.chyby)
        assertEquals(listOf("ahoj\n  svete\n\n  x", "druhy"), v.odstavce?.map { it.text })
    }

    @Test
    fun atributyZustanou() {
        val v = ValidaceVzhledu.odstavce(listOf(OdstavecTextu(" a ", VelikostTextu.L, true, Zarovnani.VPRAVO)))
        assertEquals(listOf(OdstavecTextu("a", VelikostTextu.L, true, Zarovnani.VPRAVO)), v.odstavce)
    }

    @Test
    fun prazdnySeznamJePlatny() {
        val v = ValidaceVzhledu.odstavce(emptyList())
        assertEquals(emptyList(), v.odstavce)
        assertEquals(emptyList(), v.chyby)
    }

    @Test
    fun hranicePoctuOdstavcu() {
        assertNotNull(ValidaceVzhledu.odstavce(List(8) { o("a") }).odstavce)
        val v = ValidaceVzhledu.odstavce(List(9) { o("a") })
        assertNull(v.odstavce)
        assertEquals(listOf<ChybaVzhledu>(ChybaVzhledu.PrilisOdstavcu(8)), v.chyby)
    }

    @Test
    fun hraniceDelkyOdstavce() {
        assertNotNull(over(o(slova(200))).odstavce)
        val v = over(o(slova(201)))
        assertTrue(ChybaVzhledu.OdstavecDlouhy(0) in v.chyby)
        // mezery na okrajích se do délky nepočítají
        assertNotNull(over(o("  " + slova(200) + "  ")).odstavce)
    }

    @Test
    fun hraniceZnakuCelkem() {
        val z500 = listOf(166, 167, 167).map { o(slova(it), VelikostTextu.S) }
        val ok = ValidaceVzhledu.odstavce(z500)
        assertEquals(emptyList(), ok.chyby)
        val z501 = z500.dropLast(1) + o(slova(168), VelikostTextu.S)
        assertEquals(listOf<ChybaVzhledu>(ChybaVzhledu.PrilisZnaku(500)), ValidaceVzhledu.odstavce(z501).chyby)
    }

    @Test
    fun hraniceVystupnichRadkuPoZalomeni() {
        // slovo o 22 znacích zabere na L celý řádek: 8 slov v odstavci = 8 řádků
        val osm = ("a".repeat(22) + " ").repeat(8).trim()
        val dva = listOf(o(osm, VelikostTextu.L), o(osm, VelikostTextu.L))
        assertEquals(16, ValidaceVzhledu.radku(dva))
        assertEquals(emptyList(), ValidaceVzhledu.odstavce(dva).chyby)
        val v = ValidaceVzhledu.odstavce(dva + o("x"))
        assertEquals(listOf<ChybaVzhledu>(ChybaVzhledu.PrilisRadku(17, 16)), v.chyby)
    }

    @Test
    fun sirkaZalomeniPodleVelikosti() {
        fun radku(velikost: VelikostTextu, delka: Int) = ValidaceVzhledu.radku(listOf(o("a".repeat(delka), velikost)))
        assertEquals(1, radku(VelikostTextu.S, 40))
        assertEquals(2, radku(VelikostTextu.S, 41))
        assertEquals(1, radku(VelikostTextu.M, 32))
        assertEquals(2, radku(VelikostTextu.M, 33))
        assertEquals(1, radku(VelikostTextu.L, 22))
        assertEquals(2, radku(VelikostTextu.L, 23))
    }

    @Test
    fun prazdnyRadekJeJedenVystupniRadekAVicSeSlouci() {
        assertEquals(3, ValidaceVzhledu.radku(listOf(o("a\n\nb"))))
        assertEquals(3, ValidaceVzhledu.radku(listOf(o("a\n\n\n\nb"))))
        assertEquals(1, ValidaceVzhledu.radku(listOf(o("a\n\n\n"))), "prázdné řádky na konci se ořežou")
    }

    @Test
    fun znakMimoSaduSPozici() {
        val v = over(o("ok"), o("ab😀c"))
        assertNull(v.odstavce)
        assertEquals(listOf<ChybaVzhledu>(ChybaVzhledu.ZnakMimoSadu(1, 2)), v.chyby)
        assertEquals(
            listOf<ChybaVzhledu>(ChybaVzhledu.ZnakMimoSadu(0, 1), ChybaVzhledu.ZnakMimoSadu(0, 3)),
            over(o("a\u00A0b×c")).chyby,
        )
    }

    @Test
    fun pocetChybZnakuJeOmezeny() {
        val v = over(o("😀".repeat(100)), o("😀".repeat(50)))
        assertEquals(ValidaceVzhledu.MAX_CHYB_ZNAKU, v.chyby.count { it is ChybaVzhledu.ZnakMimoSadu })
    }

    @Test
    fun kombinujiciZnakMaVlastniChybu() {
        val v = over(o("ab\u0301c"))
        assertEquals(listOf<ChybaVzhledu>(ChybaVzhledu.KombinujiciZnak(0, 2)), v.chyby)
        assertEquals(listOf("ábc"), over(o("ábc")).odstavce?.map { it.text }, "složená diakritika je v pořádku")
    }

    @Test
    fun crJeKonecRadkuTabulatorSeOdmita() {
        assertNotNull(over(o("a\rb")).odstavce, "CR je konec řádku")
        assertNull(over(o("a\tb")).odstavce)
    }

    @Test
    fun znakChybiVDruhemOdstavciPoPrazdnem() {
        // čísla odstavců jsou podle vstupu, ne podle výsledku
        val v = over(o("  "), o("x\u200Bz"))
        assertEquals(listOf<ChybaVzhledu>(ChybaVzhledu.ZnakMimoSadu(1, 1)), v.chyby)
    }

    @Test
    fun vysledekBezTextuVToString() {
        val s = over(o("tajne")).toString()
        assertTrue(!s.contains("tajne"), s)
        assertTrue(!o("tajne").toString().contains("tajne"))
    }
}
