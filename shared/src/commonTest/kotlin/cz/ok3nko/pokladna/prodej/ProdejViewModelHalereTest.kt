package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.PripominkaHotovosti
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Předvolby s haléřovou cenou (U9): hotově se platí celé Kč (docs/06 kap. 5.1), QR přesná částka. */
class ProdejViewModelHalereTest {
    private object BezPredvoleb : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(emptyList(), true))
    }

    private class S(val vm: ProdejViewModel, val jadro: FakeJadro) {
        val stav get() = vm.uiState.value
        val prodej get() = jadro.prodej
    }

    private fun TestScope.sestav(pomucka: Boolean = false): S {
        val j = FakeJadro()
        val zdroj = FakeZdroj(j)
        val vm = ProdejViewModel(
            zdroj,
            ProdejRelace(zdroj, backgroundScope),
            BezPredvoleb,
            object : NastaveniProdeje {
                override val pomuckaVraceni = pomucka
            },
            qrZapnuto = true,
            vychoziPopisZdroj = { "Zboží" },
        )
        return S(vm, j)
    }

    private fun S.pridej(halere: Long, id: Long = 1) = vm.pridejPredvolbu(Predvolba(id, "Zboží $id", Halere(halere)))

    @Test
    fun hotoveSeProdaZaCeleKorunyPolovinaNahoru() = testVm {
        val pripady = listOf(2_449L to 2_400L, 2_450L to 2_500L, 2_451L to 2_500L, 2_400L to 2_400L, 50L to 100L)
        for ((cena, hotove) in pripady) {
            val s = sestav()
            s.pridej(cena)
            assertEquals(Halere(cena), s.stav.celkem, "součet zůstává přesný")
            assertEquals(Halere(hotove), s.stav.celkemHotove)
            s.vm.hotove()
            assertEquals(Halere(hotove), s.prodej.posledniCelkem, "cena $cena")
            // UI posílá jen zboží; položku „Zaokrouhlení“ přidává core
            assertEquals(listOf(Halere(cena)), s.prodej.poslednePolozky.map { it.cenaCelkem })
        }
    }

    /** Zaokrouhluje se součet, ne řádky: 3 × 24,50 + 0,40 = 73,90 → 74 (po kusech by bylo 75). */
    @Test
    fun zaokrouhlujeSeAzSoucet() = testVm {
        val s = sestav()
        repeat(3) { s.pridej(2_450) }
        s.pridej(40, id = 2)
        s.vm.hotove()
        assertEquals(Halere(7_400), s.prodej.posledniCelkem)
    }

    @Test
    fun haleryKterySeSectouNaCeleKorunySeNezaokrouhluji() = testVm {
        val s = sestav()
        repeat(2) { s.pridej(2_450) }
        s.vm.hotove()
        assertEquals(Halere(4_900), s.prodej.posledniCelkem)
    }

    @Test
    fun prijatoAVratitPocitajiSeZaokrouhlenou() = testVm {
        val s = sestav(pomucka = true)
        s.pridej(2_450)
        s.vm.hotove()
        assertTrue(s.stav.sheetOtevren)
        s.vm.nastavPrijato(Halere(5_000))
        assertEquals(Halere(2_500), s.stav.vratit)
        // přesný součet nestačí, k úhradě je 25 Kč
        s.vm.nastavPrijato(Halere(2_450))
        assertFalse(s.stav.lzePotvrditHotove)
        s.vm.nastavPrijato(Halere(2_500))
        assertEquals(Halere(0), s.stav.vratit)
        assertTrue(s.stav.lzePotvrditHotove)
    }

    @Test
    fun prijatoStaciIKdyzSeZaokrouhliloDolu() = testVm {
        val s = sestav(pomucka = true)
        s.pridej(2_040)
        s.vm.hotove()
        s.vm.nastavPrijato(Halere(2_000))
        assertTrue(s.stav.lzePotvrditHotove)
        assertEquals(Halere(0), s.stav.vratit)
        s.vm.potvrditHotove()
        assertEquals(Halere(2_000), s.prodej.posledniCelkem)
    }

    /** 0,49 Kč se zaokrouhlí na 0 a tržba 0 Kč neexistuje: Hotově nejde, QR ano. */
    @Test
    fun podPulKorunyJdeJenQr() = testVm {
        val s = sestav()
        s.pridej(49)
        assertFalse(s.stav.lzeHotove)
        assertTrue(s.stav.lzeQr)
        s.vm.hotove()
        assertEquals(0, s.prodej.pocetProdeju)
    }

    /** Po neúspěchu při plném úložišti zůstane košík i zaokrouhlená částka a opakování pošle totéž. */
    @Test
    fun opakovaniPoPlnemUlozistiPosleStejnouCastku() = testVm {
        val s = sestav()
        s.pridej(25_050)
        val ok = s.prodej.prodej
        s.prodej.prodej = ProdejVysledek.Chyba("x", plneUloziste = true)
        s.vm.hotove()
        assertEquals(ChybaProdeje.PLNE_ULOZISTE, s.stav.chyba)
        assertEquals(Halere(25_050), s.stav.celkem)
        assertEquals(Halere(25_100), s.stav.celkemHotove)
        s.prodej.prodej = ok
        s.vm.hotove()
        assertEquals(2, s.prodej.pocetProdeju)
        assertEquals(Halere(25_100), s.prodej.posledniCelkem)
        assertEquals(listOf(Halere(25_050)), s.prodej.poslednePolozky.map { it.cenaCelkem })
    }

    @Test
    fun qrZustavaPresne() = testVm {
        val s = sestav()
        s.pridej(2_450)
        s.vm.qr()
        assertEquals(Halere(2_450), s.prodej.rezervujVolani.single().second)
    }

    /** Ručně přidané i naťukané částky: `core` dostane položky v pořadí zadání, hotově se zaokrouhlí součet. */
    @Test
    fun haleroveZboziARucniRadkyJdouDoCoreVPoradi() = testVm {
        for (platbaQr in listOf(false, true)) {
            val s = sestav()
            s.pridej(2_450)
            repeat(2) {
                s.vm.cislice('6')
                s.vm.cislice('0')
                s.vm.pridat()
            }
            s.vm.cislice('6')
            s.vm.cislice('0')
            assertEquals(Halere(20_450), s.stav.celkem)
            assertEquals(Halere(20_500), s.stav.celkemHotove)
            val polozky = if (platbaQr) {
                s.vm.qr()
                assertEquals(Halere(20_450), s.prodej.rezervujVolani.single().second)
                s.prodej.rezervujVolani.single().first
            } else {
                s.vm.hotove()
                assertEquals(Halere(20_500), s.prodej.posledniCelkem)
                s.prodej.poslednePolozky
            }
            assertEquals(listOf(2_450L, 6_000L, 6_000L, 6_000L), polozky.map { it.cenaCelkem.hodnota })
        }
    }

    /** QR + Hotově: haléře zůstávají v celku rezervace, naťukaná částka je v něm právě jednou. */
    @Test
    fun kombinaceSHaleriNeseNatukanouCastkuVCelku() = testVm {
        for (pridat in listOf(false, true)) {
            val s = sestav()
            s.pridej(2_450)
            s.vm.cislice('6')
            s.vm.cislice('0')
            if (pridat) s.vm.pridat()
            s.vm.qr(Halere(5_000))
            val (polozky, celkem) = s.prodej.rezervujVolani.single()
            assertEquals(Halere(8_450), celkem)
            assertEquals(listOf(2_450L, 6_000L), polozky.map { it.cenaCelkem.hodnota })
            assertEquals(listOf(Halere(5_000)), s.prodej.rezervujCastHotove)
        }
    }

    private class Doplaceni(val celkem: Long, val prevzato: Long, val tlacitko: Long, val doplatek: Long?)

    /** Texty po „Jen zrušit QR“ (docs/50 kap. 4.2) musí mluvit o stejné částce jako tlačítko Hotově. */
    @Test
    fun doplatekPrevzateHotovostiSediSTlacitkemHotove() = testVm {
        val pripady = listOf(
            Doplaceni(celkem = 25_000, prevzato = 10_000, tlacitko = 25_000, doplatek = 15_000),
            Doplaceni(celkem = 25_050, prevzato = 10_000, tlacitko = 25_100, doplatek = 15_100),
            Doplaceni(celkem = 25_049, prevzato = 10_000, tlacitko = 25_000, doplatek = 15_000),
            Doplaceni(celkem = 25_050, prevzato = 25_000, tlacitko = 25_100, doplatek = 100),
            // nic nezbývá, věta o dobrání se vynechá
            Doplaceni(celkem = 25_049, prevzato = 25_000, tlacitko = 25_000, doplatek = null),
        )
        for (d in pripady) {
            val s = sestav()
            s.pridej(d.celkem)
            val hotove = Halere(d.prevzato)
            val popis = "celkem ${d.celkem}, převzato ${d.prevzato}"
            assertEquals(Halere(d.tlacitko), s.stav.celkemHotove, popis)
            assertEquals(s.stav.celkemHotove, celyNakupHotove(Halere(d.celkem - d.prevzato), hotove), popis)
            val doplatek = doplatek(PripominkaHotovosti(hotove, Halere(d.celkem)))
            assertEquals(d.doplatek?.let { Halere(it) }, doplatek, popis)
        }
    }
}
