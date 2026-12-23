package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RozvrzeniTest {
    private val znaky = MeridloTextu { t, _ -> kodoveBody(t).size.toFloat() }

    private fun texty(u: Uctenka, sirka: Float, m: MeridloTextu = znaky) =
        Rozvrzeni.rozvrhni(u, sirka, m).map { (it as RadekVystupu.Text).text }

    private fun uc(vararg r: Radek) = Uctenka(r.toList())

    @Test
    fun zalamujePoSlovech() {
        val r = texty(uc(Radek.Text("jedna dva tri ctyri")), 9f)
        assertEquals(listOf("jedna dva", "tri ctyri"), r)
    }

    @Test
    fun dlouheSlovoSeLamePoKodovychBodech() {
        val r = texty(uc(Radek.Text("😀😀😀😀😀")), 2f)
        assertEquals(listOf("😀😀", "😀😀", "😀"), r)
        r.forEach { assertTrue(it.none { c -> c.isSurrogate() } || it.length % 2 == 0, "pár se nesmí rozdělit") }
    }

    @Test
    fun dlouheSlovoPoKratsiCastiNavazujeDalsimSlovem() {
        val r = texty(uc(Radek.Text("abc defghijkl mn")), 4f)
        assertEquals(listOf("abc", "defg", "hijk", "l mn"), r)
    }

    @Test
    fun uzkeMeridloNeZacykli() {
        // každý znak je širší než řádek: na řádku je jediný kódový bod
        val r = texty(uc(Radek.Text("abc")), 1f, MeridloTextu { t, _ -> kodoveBody(t).size * 5f })
        assertEquals(listOf("a", "b", "c"), r)
    }

    @Test
    fun meridloSeRidiStylem() {
        val siroke = MeridloTextu { t, s -> kodoveBody(t).size * if (s == StylRadku.TUCNY) 2f else 1f }
        assertEquals(listOf("ab cd"), texty(uc(Radek.Text("ab cd")), 5f, siroke))
        assertEquals(listOf("ab", "cd"), texty(uc(Radek.Text("ab cd", tucne = true)), 5f, siroke))
    }

    @Test
    fun nadpisJeNaStredAMaStylNadpis() {
        val r = Rozvrzeni.rozvrhni(uc(Radek.Nadpis("Novák")), 20f, znaky).single()
        assertIs<RadekVystupu.Text>(r)
        assertEquals(StylRadku.NADPIS, r.styl)
        assertEquals(Zarovnani.STRED, r.zarovnani)
    }

    @Test
    fun hodnotaSeVejdeNaJedenRadek() {
        val r = Rozvrzeni.rozvrhni(uc(Radek.Hodnota("Popis", "12,00")), 20f, znaky).single()
        assertIs<RadekVystupu.Dvojice>(r)
        assertEquals("Popis" to "12,00", r.vlevo to r.vpravo)
    }

    @Test
    fun hodnotaSeNevejdeHodnotaVpravoNaDalsiRadek() {
        val r = Rozvrzeni.rozvrhni(uc(Radek.Hodnota("Doklad č. 2710000123", "7. 1. 2027 15:32")), 32f, znaky)
        assertEquals(2, r.size)
        assertIs<RadekVystupu.Text>(r[0])
        val druhy = r[1]
        assertIs<RadekVystupu.Text>(druhy)
        assertEquals(Zarovnani.VPRAVO, druhy.zarovnani)
    }

    @Test
    fun polozkaMaDetailACastkuNaPoslednimRadkuNazvu() {
        val r = Rozvrzeni.rozvrhni(uc(Radek.Polozka("Káva", "2 × 40,00", "80,00")), 32f, znaky).single()
        assertIs<RadekVystupu.Dvojice>(r)
        assertEquals("Káva", r.vlevo)
        assertEquals("2 × 40,00   80,00", r.vpravo)
    }

    @Test
    fun kodSeLamePouzeZaPomlckou() {
        val r = texty(uc(Radek.Kod("POK", "aaaa-bbbb-cccc")), 10f)
        assertEquals(listOf("POK", "aaaa-bbbb-", "cccc"), r)
    }

    @Test
    fun kodSKratkymUsekemSeNelamePoSlovech() {
        val r = texty(uc(Radek.Kod("POK", "aaaabbbbcc-dd")), 6f)
        assertEquals(listOf("POK", "aaaabb", "bbcc-", "dd"), r)
    }

    @Test
    fun upozorneniMaDvojitouCaruNahoreIDole() {
        val r = Rozvrzeni.rozvrhni(uc(Radek.Upozorneni("KOPIE")), 20f, znaky)
        assertEquals(3, r.size)
        assertTrue((r[0] as RadekVystupu.Cara).dvojita)
        assertTrue((r[2] as RadekVystupu.Cara).dvojita)
    }

    @Test
    fun oddelovacJeJednoducha() {
        val r = Rozvrzeni.rozvrhni(uc(Radek.Oddelovac), 20f, znaky).single()
        assertEquals(false, (r as RadekVystupu.Cara).dvojita)
    }

    @Test
    fun formatCastky() {
        assertEquals("0,00", FormatUctenky.castka(0))
        assertEquals("0,05", FormatUctenky.castka(5))
        assertEquals("123,45", FormatUctenky.castka(12_345))
        assertEquals("1 234,50", FormatUctenky.castka(123_450))
        assertEquals("-1 234,50", FormatUctenky.castka(-123_450))
        assertEquals("1 000 000,00", FormatUctenky.castka(100_000_000))
        assertEquals("99 999 999,99", FormatUctenky.castka(9_999_999_999))
        assertEquals("-0,40", FormatUctenky.castka(-40))
        FormatUctenky.castka(Long.MIN_VALUE)
        FormatUctenky.castka(Long.MAX_VALUE)
    }

    @Test
    fun formatMnozstvi() {
        assertEquals("1", FormatUctenky.mnozstvi(1000))
        assertEquals("1,5", FormatUctenky.mnozstvi(1500))
        assertEquals("0,25", FormatUctenky.mnozstvi(250))
        assertEquals("0,001", FormatUctenky.mnozstvi(1))
        assertEquals("-2", FormatUctenky.mnozstvi(-2000))
        assertEquals("-0,5", FormatUctenky.mnozstvi(-500))
        assertEquals("12", FormatUctenky.mnozstvi(12_000))
        FormatUctenky.mnozstvi(Long.MIN_VALUE)
    }

    @Test
    fun formatDatumJeBezNulNaZacatku() {
        assertEquals("7. 1. 2027 15:32", FormatUctenky.datum(1_799_332_320))
    }

    @Test
    fun formatDatumJeTotalniIMimoRok0Az9999() {
        FormatUctenky.datum(0)
        FormatUctenky.datum(253_402_300_800) // 1. 1. 10000
        FormatUctenky.datum(-62_167_219_200 - 86_400 * 366) // rok -1
        FormatUctenky.datum(-1_000_000_000_000)
        FormatUctenky.datum(1_000_000_000_000)
        assertEquals("1. 1. 10000 01:00", FormatUctenky.datum(253_402_300_800))
    }

    private fun styly(velikost: VelikostTextu, tucne: Boolean) = Rozvrzeni
        .rozvrhni(uc(Radek.Text("a", velikost = velikost, tucne = tucne)), 40f, znaky)
        .map { (it as RadekVystupu.Text).styl }

    @Test
    fun velikostATucneDavajiSestStylu() {
        assertEquals(listOf(StylRadku.MALY), styly(VelikostTextu.S, false))
        assertEquals(listOf(StylRadku.MALY_TUCNY), styly(VelikostTextu.S, true))
        assertEquals(listOf(StylRadku.NORMAL), styly(VelikostTextu.M, false))
        assertEquals(listOf(StylRadku.TUCNY), styly(VelikostTextu.M, true))
        assertEquals(listOf(StylRadku.VELKY), styly(VelikostTextu.L, false))
        assertEquals(listOf(StylRadku.NADPIS), styly(VelikostTextu.L, true))
    }

    @Test
    fun meridloDostaneStylPodleVelikostiProZalomeni() {
        // velké písmo je dvakrát širší: 5 znaků na řádku místo 10
        val m = MeridloTextu { t, s -> kodoveBody(t).size * if (s == StylRadku.VELKY) 2f else 1f }
        val u = uc(Radek.Text("aaa bbb", velikost = VelikostTextu.L))
        assertEquals(listOf("aaa", "bbb"), texty(u, 6f, m))
        assertEquals(listOf("aaa bbb"), texty(uc(Radek.Text("aaa bbb")), 7f, m))
    }

    @Test
    fun prazdnyRadekVTextuJeJedenPrazdnyVystupniRadekAVicSeSlouci() {
        assertEquals(listOf("a", "", "b"), texty(uc(Radek.Text("a\n\nb")), 40f))
        assertEquals(listOf("a", "", "b"), texty(uc(Radek.Text("a\n\n\n\n\nb")), 40f))
        assertEquals(listOf("a", "", "b"), texty(uc(Radek.Text("a\r\n \r\n\t\r\nb")), 40f))
        // na začátku a na konci se prázdné řádky zahodí
        assertEquals(listOf("a"), texty(uc(Radek.Text("\n\na\n\n")), 40f))
        assertEquals(emptyList(), texty(uc(Radek.Text(" \n ")), 40f))
    }

    @Test
    fun zalomeniPoSlovechVKazdemRadkuOdstavceZvlast() {
        assertEquals(listOf("aaa bbb", "ccc ddd", "", "eee"), texty(uc(Radek.Text("aaa bbb ccc ddd\n\neee")), 7f))
    }

    @Test
    fun novyRadekVTextuJeKonecOdstavce() {
        assertEquals(listOf("Děkujeme", "za nákup"), texty(uc(Radek.Text("Děkujeme\nza nákup")), 40f))
        assertEquals(listOf("a b", "c"), texty(uc(Radek.Text("a b\r\nc")), 40f))
        assertEquals(listOf("jedna dva", "tri"), texty(uc(Radek.Text("jedna dva\ntri")), 20f))
        assertEquals(listOf("aaaa", "bbbb", "c"), texty(uc(Radek.Text("aaaa\nbbbb c")), 4f))
    }
}
