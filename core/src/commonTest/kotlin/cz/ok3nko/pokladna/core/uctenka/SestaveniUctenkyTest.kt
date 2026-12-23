package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Sestavení účtenky s vlastním textem na konci (docs/51 kap. 5, 12). */
class SestaveniUctenkyTest {
    private fun o(
        text: String,
        v: VelikostTextu = VelikostTextu.M,
        t: Boolean = false,
        z: Zarovnani = Zarovnani.STRED,
    ) = OdstavecTextu(text, v, t, z)

    private fun radky(v: Vydani) = SestaveniUctenky.sestav(v, TEXTY).radky

    /** Zjednodušený popis řádku pro porovnání pořadí. */
    private fun popis(r: Radek): String = when (r) {
        Radek.Oddelovac -> "---"
        is Radek.Upozorneni -> "!${r.text}"
        is Radek.Text -> "T:${r.text}"
        is Radek.Nadpis -> "N:${r.text}"
        is Radek.Hodnota -> "H:${r.popis}"
        is Radek.Polozka -> "P:${r.nazev}"
        is Radek.Kod -> "K:${r.popis}"
        is Radek.Obrazek -> "O"
    }

    @Test
    fun konecJeOddelovacOdstavceOddelovacZaBlokemEet() {
        val r = radky(vydani(vzhled = VzhledUctenky(listOf(o("Dekujeme"), o("Dobre chut", z = Zarovnani.VLEVO)))))
        val p = r.map(::popis)
        assertEquals(
            listOf("T:EJ 181 · pokladna MOBIL-K7M3", "---", "T:Dekujeme", "T:Dobre chut", "---"),
            p.takeLast(5),
        )
    }

    @Test
    fun atributyOdstavceSeNeztraci() {
        val r = radky(vydani(vzhled = VzhledUctenky(listOf(o("Velky", VelikostTextu.L, true, Zarovnani.VPRAVO)))))
        val t = assertIs<Radek.Text>(r[r.size - 2])
        assertEquals("Velky", t.text)
        assertEquals(VelikostTextu.L, t.velikost)
        assertTrue(t.tucne)
        assertEquals(Zarovnani.VPRAVO, t.zarovnani)
    }

    @Test
    fun zadnyVzhledNemaZadnyKonec() {
        val r = radky(vydani(vzhled = VzhledUctenky.ZADNY)).map(::popis)
        assertEquals("T:EJ 181 · pokladna MOBIL-K7M3", r.last())
    }

    @Test
    fun vyslovnePrazdnyKonecAPoskozeniNicNetiskne() {
        val bez = radky(vydani()).map(::popis)
        assertEquals(bez, radky(vydani(vzhled = VzhledUctenky(emptyList()))).map(::popis))
        assertEquals(bez, radky(vydani(vzhled = VzhledUctenky(emptyList(), poskozeno = true))).map(::popis))
    }

    @Test
    fun pateckaProdejceSeNaUctenkuPrimoNetiskne() {
        val s = PRODEJCE.copy(paticka = "Stará patička")
        val r = radky(vydani(prodejce = s)).map(::popis)
        assertFalse(r.any { it.contains("Stará patička") })
        assertEquals(radky(vydani()).map(::popis), r)
    }

    @Test
    fun zalozniPateckaJakoJedenOdstavecMStred() {
        // jak ho dosadí evidence ze `text_paticka`: dnešní vzhled, jen s oddělovačem i pod textem
        val v = vydani(vzhled = VzhledUctenky(listOf(OdstavecTextu("Děkujeme"))))
        val p = radky(v).map(::popis)
        assertEquals(listOf("---", "T:Děkujeme", "---"), p.takeLast(3))
    }

    @Test
    fun upozorneniJsouPrvniAPosledniIsMaximemTextu() {
        val osm = List(8) { o("Řádek číslo $it", VelikostTextu.L, true) }
        val v = vydani(
            doklad = doklad(prostredi = EetEnvironment.PLAYGROUND),
            jeKopie = true,
            vzhled = VzhledUctenky(osm),
        )
        val r = radky(v)
        assertEquals("!${TEXTY.testovaciProstredi}", popis(r.first()))
        assertEquals("!${TEXTY.kopie}", popis(r[1]))
        assertEquals("!${TEXTY.testovaciProstredi}", popis(r.last()))
        // vlastní text leží mezi oddělovači před dolním upozorněním
        val dolni = r.lastIndex
        assertEquals(Radek.Oddelovac, r[dolni - 1])
        assertEquals("T:Řádek číslo 7", popis(r[dolni - 2]))
        assertEquals(Radek.Oddelovac, r[dolni - 10])
    }

    @Test
    fun jenVydaniUrcujeVzhled() {
        // stejné vydání bez vzhledu a s ním se liší jen o oddělovač + odstavce + oddělovač
        val a = radky(vydani()).size
        val b = radky(vydani(vzhled = VzhledUctenky(listOf(o("a"), o("b"), o("c"))))).size
        assertEquals(a + 5, b)
    }
}
