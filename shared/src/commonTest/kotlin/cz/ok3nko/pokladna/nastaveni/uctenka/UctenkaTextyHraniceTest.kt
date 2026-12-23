package cz.ok3nko.pokladna.nastaveni.uctenka

import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Hranice limitů, konce řádků, předvyplnění, souběh uložení a načtení editoru (docs/51 kap. 8.2, 10, 12). */
class UctenkaTextyHraniceTest {
    private val vzor = TextyVzoru(
        texty = testTextyUctenky().copy(testovaciProstredi = "VZOR – NENÍ DOKLAD", eetCeka = "EET: VZOR"),
        prodejce = "Název prodejce",
        adresa = "Adresa prodejce",
        polozka1 = "A",
        polozka2 = "B",
        cislo = "VZOR",
    )

    private fun sestav(j: FakeJadro = FakeJadro()) =
        UctenkaTextyViewModel(FakeZdroj(j), { vzor }, hodiny = { 1_800_000_000L }) to j

    private fun UctenkaTextyViewModel.napis(text: String, velikost: VelikostTextu = VelikostTextu.M): Int {
        pridej()
        val id = stav.value.odstavce.last().id
        zmenText(id, text)
        zmenVelikost(id, velikost)
        return id
    }

    /** Odstavec o [n] tvrdých řádcích (každý 1 znak), tedy přesně [n] výstupních řádků. */
    private fun radky(n: Int) = List(n) { "x" }.joinToString("\n")

    // ---------------------------------------------------------------- hranice 8 / 500 / 16

    @Test
    fun osmOdstavcuSeUlozi() = testVm {
        val (vm, j) = sestav()
        repeat(8) { vm.napis("Odstavec ${it + 1}") }
        val s = vm.stav.value
        assertEquals(8, s.odstavce.size)
        assertTrue(s.lzeUlozit)
        vm.uloz()
        assertEquals(8, j.vzhledUctenky.ulozene.single().size)
        assertEquals(VysledekUlozeniTextu.ULOZENO, vm.stav.value.vysledek)
    }

    @Test
    fun presneP500ZnakuProjdeA501Ne() = testVm {
        val (vm, _) = sestav()
        repeat(4) { vm.napis("$it".repeat(100), VelikostTextu.S) }
        val posledni = vm.napis("p".repeat(100), VelikostTextu.S)
        assertEquals(500, vm.stav.value.znaku)
        assertFalse(vm.stav.value.prekrocenZnaku)
        assertFalse(vm.stav.value.prekrocenRadku, "předpoklad: 5 × 100 znaků S se vejde do 16 řádků")
        assertTrue(vm.stav.value.lzeUlozit)
        vm.zmenText(posledni, "p".repeat(101))
        assertEquals(501, vm.stav.value.znaku)
        assertTrue(vm.stav.value.prekrocenZnaku)
        assertFalse(vm.stav.value.prekrocenRadku)
        assertTrue(vm.stav.value.chyby.isEmpty(), "limit celku není chyba karty")
        assertFalse(vm.stav.value.lzeUlozit)
    }

    @Test
    fun presne16RadkuProjdeA17Ne() = testVm {
        val (vm, _) = sestav()
        vm.napis(radky(15), VelikostTextu.S)
        val b = vm.napis("y", VelikostTextu.S)
        assertEquals(16, vm.stav.value.radku)
        assertFalse(vm.stav.value.prekrocenRadku)
        assertTrue(vm.stav.value.lzeUlozit)
        vm.zmenText(b, "y\ny")
        assertEquals(17, vm.stav.value.radku)
        assertTrue(vm.stav.value.prekrocenRadku)
        assertFalse(vm.stav.value.lzeUlozit)
        vm.zmenText(b, "y")
        assertTrue(vm.stav.value.lzeUlozit)
    }

    @Test
    fun prazdneOdstavceNeniDoLimituZapocitane() = testVm {
        val (vm, _) = sestav()
        vm.napis(radky(16), VelikostTextu.S)
        repeat(7) { vm.napis("   \n  ") }
        assertEquals(16, vm.stav.value.radku)
        assertEquals(16 + 15, vm.stav.value.znaku)
        assertTrue(vm.stav.value.lzeUlozit)
    }

    // ---------------------------------------------------------------- konce řádků, ořez, znaky

    @Test
    fun crlfACrSeUlozisJakoLf() = testVm {
        val (vm, j) = sestav()
        vm.napis("  A\r\nB\rC  ")
        vm.uloz()
        assertEquals("A\nB\nC", j.vzhledUctenky.ulozene.single().single().text)
    }

    @Test
    fun crlfVUlozenemTextuNeniZmena() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(listOf(OdstavecTextu("A\nB")))
        val (vm, _) = sestav(j)
        val id = vm.stav.value.odstavce.first().id
        vm.zmenText(id, "A\r\nB")
        assertFalse(vm.stav.value.zmeneno, "CRLF je totéž co LF")
        vm.zmenText(id, "  A\nB  ")
        assertFalse(vm.stav.value.zmeneno, "okrajové mezery se při ukládání ořežou")
        vm.zmenText(id, "A\nC")
        assertTrue(vm.stav.value.zmeneno)
    }

    @Test
    fun kombinujiciZnakPoCrlfMaPoziciVNormalizovanemTextu() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("A\r\nCafe\u0301")
        val chyby = vm.stav.value.chyby[id]
        assertEquals(1, chyby?.size)
        val k = chyby?.single() as ChybaOdstavceUi.KombinujiciZnak
        // text po převodu CRLF → LF je „A\nCafe´“; pozice (od 1) leží uvnitř textu a ne za ním
        assertTrue(k.pozice in 1..7, "pozice ${k.pozice}")
        assertFalse(vm.stav.value.lzeUlozit)
    }

    @Test
    fun jenMezeryAKonceRadkuNejsouZmenaAUlozitSeNeda() = testVm {
        val (vm, j) = sestav()
        vm.napis("  \r\n \n ")
        assertFalse(vm.stav.value.zmeneno)
        assertFalse(vm.stav.value.lzeUlozit)
        vm.uloz()
        assertTrue(j.vzhledUctenky.ulozene.isEmpty())
    }

    // ---------------------------------------------------------------- předvyplnění ze záložní patičky

    @Test
    fun zaloznaPatickaPrijdeJakoJedenOdstavecBezZmenyAPoUlozeniSeNacitaNovyText() = testVm {
        val j = FakeJadro()
        // core vrací při uloženém NULL a staré patičce jediný odstavec (M, netučně, na střed) bez „poškozeno“
        j.vzhledUctenky.vzhled = VzhledUctenky(listOf(OdstavecTextu("Stará patička")))
        val (vm, _) = sestav(j)
        val s = vm.stav.value
        assertEquals(1, s.odstavce.size)
        assertEquals("Stará patička", s.odstavce[0].text)
        assertEquals(VelikostTextu.M, s.odstavce[0].velikost)
        assertFalse(s.odstavce[0].tucne)
        assertEquals(Zarovnani.STRED, s.odstavce[0].zarovnani)
        assertFalse(s.zmeneno)
        assertFalse(s.lzeUlozit, "bez zásahu se záložní patička neukládá")
        assertFalse(s.poskozeno)
        assertTrue(j.vzhledUctenky.ulozene.isEmpty())
        vm.zmenText(s.odstavce[0].id, "Nový text")
        vm.uloz()
        assertEquals(listOf("Nový text"), j.vzhledUctenky.ulozene.single().map { it.text })
        // po uložení core patičku vynuluje: další otevření editoru čte už jen nový text
        val (dalsi, _) = sestav(j)
        assertEquals(listOf("Nový text"), dalsi.stav.value.odstavce.map { it.text })
        assertFalse(dalsi.stav.value.zmeneno)
    }

    @Test
    fun poUlozeniNeniCoZahodit() = testVm {
        val (vm, _) = sestav()
        vm.napis("Rozpracované")
        vm.uloz()
        assertFalse(vm.stav.value.zmeneno)
        vm.pozadavekZpet()
        assertTrue(vm.stav.value.odejit)
        assertFalse(vm.stav.value.dialogOdchodu)
    }

    @Test
    fun poUlozeniAZmeneSeZnovuPtaNaZahozeni() = testVm {
        val (vm, _) = sestav()
        vm.napis("Rozpracované")
        vm.uloz()
        // po uložení se karty vytvoří znovu (nová id), pracuje se s aktuální
        vm.zmenText(vm.stav.value.odstavce.single().id, "Rozpracované víc")
        assertTrue(vm.stav.value.zmeneno)
        vm.pozadavekZpet()
        assertTrue(vm.stav.value.dialogOdchodu)
        assertFalse(vm.stav.value.odejit)
    }

    // ---------------------------------------------------------------- souběh

    @Test
    fun ulozeniBehemNacitaniNicNeulozi() = testVm {
        val zdroj = FakeZdroj()
        val j = FakeJadro()
        val vm = UctenkaTextyViewModel(zdroj, { vzor }, hodiny = { 1_800_000_000L })
        vm.uloz()
        vm.pridej()
        vm.zmenText(0, "Text")
        assertEquals(FazeEditoru.NACITANI, vm.stav.value.faze)
        assertTrue(vm.stav.value.odstavce.isEmpty())
        assertFalse(vm.stav.value.lzeUlozit)
        assertFalse(vm.stav.value.lzePridat)
        assertTrue(j.vzhledUctenky.ulozene.isEmpty())
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertEquals(FazeEditoru.EDITACE, vm.stav.value.faze)
        assertTrue(vm.stav.value.odstavce.isEmpty(), "předchozí klepnutí se po načtení nepřehrála")
        assertTrue(j.vzhledUctenky.ulozene.isEmpty())
    }

    @Test
    fun dvojiteKlepnutiNaUlozitOdesleJedenZapis() = testVm {
        val j = FakeJadro()
        val brana = CompletableDeferred<Unit>()
        j.vzhledUctenky.brana = brana
        val (vm, _) = sestav(j)
        val id = vm.napis("Text")
        vm.uloz()
        assertTrue(vm.stav.value.uklada)
        assertFalse(vm.stav.value.lzeUlozit)
        vm.uloz()
        assertEquals(1, j.vzhledUctenky.ulozene.size, "druhé klepnutí během ukládání se zahodí")
        // během ukládání se pole nemění a zpět se nevyvolá dialog ani odchod
        vm.zmenText(id, "Jiný")
        vm.zmenTucne(id, true)
        vm.pridej()
        vm.pozadavekZpet()
        val s = vm.stav.value
        assertEquals("Text", s.odstavce.single().text)
        assertFalse(s.odstavce.single().tucne)
        assertFalse(s.dialogOdchodu)
        assertFalse(s.odejit)
        brana.complete(Unit)
        assertFalse(vm.stav.value.uklada)
        assertEquals(VysledekUlozeniTextu.ULOZENO, vm.stav.value.vysledek)
        assertEquals(1, j.vzhledUctenky.ulozene.size)
        vm.uloz()
        assertEquals(1, j.vzhledUctenky.ulozene.size, "po uložení není co ukládat")
    }

    @Test
    fun zkusitZnovuPoDokonceniNactenihoEditoruNenacitaDvakrat() = testVm {
        val (vm, j) = sestav()
        assertEquals(1, j.vzhledUctenky.pocetCteni)
        vm.nacti()
        vm.nacti()
        assertEquals(1, j.vzhledUctenky.pocetCteni, "načtený editor se nepřepíše (zmizely by rozpracované změny)")
        assertNull(vm.stav.value.fokusId)
    }
}
