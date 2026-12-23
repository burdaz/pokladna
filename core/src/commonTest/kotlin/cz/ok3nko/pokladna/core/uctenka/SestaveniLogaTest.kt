package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Logo v sestavení, rozvržení a textovém výstupu (docs/51 kap. 5, 6.1, Q5 A): řádek 2a hned pod upozorněními a nad
 * hlavičkou prodejce, upozornění zůstávají první a poslední, rychlý tisk logo vynechá.
 */
class SestaveniLogaTest {
    private val logo = LogoUctenky.z(16, 8, ByteArray(16) { 0x5A })!!
    private val sLogem = VzhledUctenky(emptyList(), logo = logo)
    private val meridlo = MeridloTextu { t, _ -> kodoveBody(t).size.toFloat() }

    private fun sestav(v: Vydani) = SestaveniUctenky.sestav(v, TEXTY).radky

    private fun slova(n: Int) = CharArray(n) { if (it % 9 == 8 && it != n - 1) ' ' else 'a' }.concatToString()

    /** Maximum podle kap. 8.1: 8 odstavců, 500 znaků, 16 řádků na 58 mm. */
    private val maximum = List(8) {
        OdstavecTextu(slova(if (it < 4) 62 else 63), VelikostTextu.S, it % 2 == 0, Zarovnani.entries[it % 3])
    }

    @Test
    fun bezLogaZadnyObrazek() {
        assertTrue(sestav(vydani()).none { it is Radek.Obrazek })
        assertTrue(sestav(vydani(vzhled = VzhledUctenky(maximum))).none { it is Radek.Obrazek })
    }

    @Test
    fun logoJePrvniKdyzNeniUpozorneni() {
        val r = sestav(vydani(vzhled = sLogem))
        assertSame(logo, assertIs<Radek.Obrazek>(r[0]).logo)
        assertIs<Radek.Nadpis>(r[1], "hned za logem je hlavička prodejce")
        assertEquals(1, r.count { it is Radek.Obrazek })
    }

    @Test
    fun logoJePodUpozornenimNadHlavickou() {
        val test = sestav(vydani(doklad = doklad(prostredi = EetEnvironment.PLAYGROUND), vzhled = sLogem))
        assertIs<Radek.Upozorneni>(test[0])
        assertIs<Radek.Obrazek>(test[1])
        assertIs<Radek.Nadpis>(test[2])
        val kopie = sestav(vydani(jeKopie = true, vzhled = sLogem))
        assertIs<Radek.Upozorneni>(kopie[0])
        assertIs<Radek.Obrazek>(kopie[1])
        assertIs<Radek.Nadpis>(kopie[2])
        val dTest = doklad(prostredi = EetEnvironment.PLAYGROUND)
        val obe = sestav(vydani(doklad = dTest, jeKopie = true, vzhled = sLogem))
        assertIs<Radek.Upozorneni>(obe[0])
        assertIs<Radek.Upozorneni>(obe[1])
        assertIs<Radek.Obrazek>(obe[2])
        assertIs<Radek.Nadpis>(obe[3])
    }

    @Test
    fun upozorneniJsouPrvniAPosledniISLogemAMaximemTextu() {
        for (prostredi in EetEnvironment.entries) {
            for (kopie in listOf(false, true)) {
                for (typ in listOf(TypTrzby.PRODEJ, TypTrzby.STORNO)) {
                    val celkem = if (typ == TypTrzby.STORNO) -36_000L else 36_000L
                    val d = doklad(
                        typ = typ,
                        prostredi = prostredi,
                        celkem = celkem,
                        stavEet = StavEet.POTVRZENA,
                        pok = POK_UKAZKA,
                        puvodni = if (typ == TypTrzby.STORNO) "2710000100" else null,
                    )
                    val v = vydani(d, if (typ == TypTrzby.STORNO) emptyList() else listOf(MED), jeKopie = kopie)
                    val r = sestav(v.copy(vzhled = VzhledUctenky(maximum, logo = logo)))
                    val upozorneni = prostredi == EetEnvironment.PLAYGROUND
                    val hlavy = (if (upozorneni) 1 else 0) + (if (kopie) 1 else 0)
                    for (i in 0 until hlavy) assertIs<Radek.Upozorneni>(r[i], "$prostredi $kopie $typ [$i]")
                    assertIs<Radek.Obrazek>(r[hlavy], "$prostredi $kopie $typ")
                    if (upozorneni) assertIs<Radek.Upozorneni>(r.last(), "$prostredi $kopie $typ: poslední")
                    assertEquals(1, r.count { it is Radek.Obrazek })
                }
            }
        }
    }

    @Test
    fun logoNemeniOstatniRadky() {
        val bez = sestav(vydani())
        val s = sestav(vydani(vzhled = sLogem))
        assertEquals(bez.size + 1, s.size)
        for (i in bez.indices) assertEquals(bez[i]::class, s[i + 1]::class, "řádek $i")
    }

    @Test
    fun poskozenyVzhledNemaLogo() {
        val r = sestav(vydani(vzhled = VzhledUctenky(emptyList(), poskozeno = true)))
        assertTrue(r.none { it is Radek.Obrazek })
    }

    @Test
    fun rozvrzeniPredaObrazekBezZmenyAVNaleznemPoradi() {
        val u = Uctenka(listOf(Radek.Upozorneni("TEST"), Radek.Obrazek(logo), Radek.Nadpis("Novák")))
        val r = Rozvrzeni.rozvrhni(u, 32f, meridlo)
        assertIs<RadekVystupu.Cara>(r[0])
        assertIs<RadekVystupu.Text>(r[1])
        assertIs<RadekVystupu.Cara>(r[2])
        assertSame(logo, assertIs<RadekVystupu.Obrazek>(r[3]).logo)
        assertIs<RadekVystupu.Text>(r[4])
        assertEquals(5, r.size)
    }

    @Test
    fun rozvrzeniNezalamujeAniNemeniObrazekPriUzkeSirce() {
        val u = Uctenka(listOf(Radek.Obrazek(logo)))
        for (sirka in listOf(1f, 8f, 32f, 1000f)) {
            val r = Rozvrzeni.rozvrhni(u, sirka, meridlo)
            assertEquals(1, r.size)
            assertSame(logo, assertIs<RadekVystupu.Obrazek>(r[0]).logo)
        }
    }

    @Test
    fun textovaUctenkaLogoVynecha() {
        val u = SestaveniUctenky.sestav(vydani(vzhled = sLogem), TEXTY)
        val bez = SestaveniUctenky.sestav(vydani(), TEXTY)
        for (znaku in listOf(32, 48)) {
            assertEquals(TextovaUctenka.vykresli(bez, znaku), TextovaUctenka.vykresli(u, znaku))
            assertEquals(TextovaUctenka.vykresliAscii(bez, znaku), TextovaUctenka.vykresliAscii(u, znaku))
        }
        val s = TextovaUctenka.vykresliAscii(u, 32)
        assertEquals("Vcelarstvi Novak", s.lines().first().trim(), "bez prázdného řádku na místě loga")
    }

    @Test
    fun textovaUctenkaSLogemAUpozornenimZacinaCarou() {
        val v = vydani(doklad = doklad(prostredi = EetEnvironment.PLAYGROUND), vzhled = sLogem)
        val s = TextovaUctenka.vykresli(SestaveniUctenky.sestav(v, TEXTY), 32).lines()
        assertEquals("=".repeat(32), s[0])
        assertNotEquals("", s[1].trim(), "logo nezanechá prázdný řádek")
    }

    @Test
    fun obrazekProchaziPrevodemNaAscii() {
        val u = SestaveniUctenky.sestav(vydani(vzhled = sLogem), TEXTY)
        val pr = BezDiakritiky.preved(u)
        assertSame(logo, assertIs<Radek.Obrazek>(pr.radky[0]).logo)
    }
}
