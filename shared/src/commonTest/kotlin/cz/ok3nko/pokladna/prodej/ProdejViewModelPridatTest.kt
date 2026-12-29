package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** „Přidat“ (docs/57): naťukaná částka jako další řádek; platby nesou `kosik + rozepsana`. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProdejViewModelPridatTest {
    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    private class S(val vm: ProdejViewModel, val relace: ProdejRelace, val jadro: FakeJadro) {
        val ui get() = vm.uiState.value
        val prodej get() = jadro.prodej
    }

    private fun TestScope.sestav(j: FakeJadro = FakeJadro(), popis: suspend () -> String = { "Zboží" }): S {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(med),
            object : NastaveniProdeje {},
            qrZapnuto = true,
            vychoziPopisZdroj = popis,
        )
        return S(vm, relace, j)
    }

    private fun ProdejViewModel.zadej(cislo: String) = cislo.forEach { cislice(it) }

    private fun S.pridej(cislo: String) {
        vm.zadej(cislo)
        vm.pridat()
    }

    private fun List<NovaPolozka>.strucne() = map { it.nazev to it.cenaCelkem.hodnota }

    @Test
    fun pridanaINatukanaCastkaJdouDoHotove() = testVm {
        val s = sestav()
        s.pridej("125")
        s.vm.zadej("60")
        assertEquals(1, s.ui.kosik.size)
        assertEquals(Halere(6_000), s.ui.rozepsana?.cenaKs)
        assertEquals(Halere(18_500), s.ui.celkem)
        s.vm.hotove()
        assertEquals(listOf("Zboží" to 12_500L, "Zboží" to 6_000L), s.prodej.poslednePolozky.strucne())
        assertEquals(Halere(18_500), s.prodej.posledniCelkem)
        assertTrue(s.ui.kosik.isEmpty())
        assertNull(s.ui.rozepsana)
        assertEquals("", s.ui.vstup)
    }

    @Test
    fun sPridatIBezNejPosleStejne() = testVm {
        val vysledky = listOf(false, true).map { stisknout ->
            val s = sestav()
            s.vm.pridejPredvolbu(med)
            s.vm.zadej("60")
            if (stisknout) s.vm.pridat()
            s.vm.hotove()
            s.prodej.poslednePolozky.strucne() to s.prodej.posledniCelkem
        }
        assertEquals(vysledky[0], vysledky[1])
    }

    @Test
    fun dveStejneCastkyJsouDvaRadkyASPredvolbouSeNeslouci() = testVm {
        val s = sestav()
        s.vm.pridejPredvolbu(Predvolba(7, "Zboží", Halere(6_000)))
        s.pridej("60")
        s.pridej("60")
        assertEquals(listOf(7L, null, null), s.ui.kosik.map { it.predvolbaId })
        assertEquals(listOf(1, 1, 1), s.ui.kosik.map { it.mnozstvi })
        s.vm.odeberJednotku(2)
        assertEquals(listOf(7L, null), s.ui.kosik.map { it.predvolbaId })
    }

    /** Opačné pořadí: předvolba přidaná po ručním řádku stejného názvu a ceny ho nezvýší. */
    @Test
    fun predvolbaSeNeslouciSDrivejsimRucnimRadkem() = testVm {
        val s = sestav()
        s.pridej("60")
        repeat(2) { s.vm.pridejPredvolbu(Predvolba(7, "Zboží", Halere(6_000))) }
        assertEquals(listOf(null, 7L), s.ui.kosik.map { it.predvolbaId })
        assertEquals(listOf(1, 2), s.ui.kosik.map { it.mnozstvi })
        assertEquals(Halere(18_000), s.ui.celkem)
    }

    @Test
    fun dvojiTuknutiPridaJedenRadekABezCastkyNic() = testVm {
        val s = sestav()
        assertFalse(s.ui.lzePridat)
        s.vm.pridat()
        assertTrue(s.ui.kosik.isEmpty())
        s.vm.zadej("60")
        assertTrue(s.ui.lzePridat)
        s.vm.pridat()
        s.vm.pridat()
        assertEquals(1, s.ui.kosik.size)
        assertFalse(s.ui.lzePridat)
    }

    @Test
    fun selhaniHotoveAZruseniQrNechajiKosikINatukanou() = testVm {
        val s = sestav()
        s.pridej("125")
        s.vm.zadej("60")
        val ok = s.prodej.prodej
        s.prodej.prodej = ProdejVysledek.NeplatnaData
        s.vm.hotove()
        val prvni = s.prodej.poslednePolozky.strucne()
        assertEquals(1, s.ui.kosik.size)
        assertEquals("60", s.ui.vstup)
        s.vm.qr()
        s.vm.zeptejSeNaZruseniQr(assertNotNull(s.ui.nedokoncenaQr))
        s.vm.zrusQr()
        assertEquals(1, s.ui.kosik.size)
        assertEquals("60", s.ui.vstup)
        s.prodej.prodej = ok
        s.vm.hotove()
        assertEquals(prvni, s.prodej.poslednePolozky.strucne())
    }

    @Test
    fun rezervaceQrNeseNatukanouJakoPosledniPolozku() = testVm {
        for (castHotove in listOf(0L, 10_000L)) {
            val s = sestav()
            s.vm.pridejPredvolbu(med)
            s.vm.zadej("60")
            s.vm.qr(Halere(castHotove))
            val (polozky, celkem) = s.prodej.rezervujVolani.single()
            assertEquals(listOf("Med" to 18_000L, "Zboží" to 6_000L), polozky.strucne())
            assertEquals(Halere(24_000), celkem)
        }
    }

    @Test
    fun dokudSePopisNenacetlNatukanaCastkaNejdeZaplatitAniPridat() = testVm {
        val popis = CompletableDeferred<String>()
        val s = sestav(popis = { popis.await() })
        s.vm.pridejPredvolbu(med)
        assertTrue(s.ui.lzeHotove && s.ui.lzeQr, "jen s předvolbou platit jde")
        s.vm.zadej("60")
        assertTrue(s.ui.popisChybi)
        assertFalse(s.ui.lzePridat || s.ui.lzeHotove || s.ui.lzeQr)
        s.vm.pridat()
        s.vm.hotove()
        s.vm.qr()
        assertEquals(1, s.ui.kosik.size)
        assertEquals(0, s.prodej.pocetProdeju)
        assertEquals(0, s.prodej.pocetRezervaci)
        popis.complete("Zboží")
        assertTrue(s.ui.lzePridat && s.ui.lzeHotove && s.ui.lzeQr)
        s.vm.pridat()
        s.vm.zadej("20")
        s.jadro.nastaveni.udaje =
            UdajeProdejce("Jan", null, "Praha", null, null, "Med květový", "19-2000145399/0800", null)
        s.vm.priNavratuDoPopredi()
        assertEquals("Zboží", s.ui.kosik.last().nazev, "přidaný řádek popis nemění")
        assertEquals("Med květový", s.ui.rozepsana?.nazev)
    }

    @Test
    fun kosikMaNejvys199RadkuANatukanaSeJesteVejde() = testVm {
        val s = sestav()
        repeat(MAX_RADKU) { s.pridej("1") }
        assertEquals(MAX_RADKU, s.ui.kosik.size)
        assertFalse(s.ui.lzePridatRadek)
        s.vm.zadej("2")
        assertFalse(s.ui.lzePridat)
        s.vm.pridat()
        s.vm.pridejPredvolbu(med)
        assertEquals(MAX_RADKU, s.ui.kosik.size)
        assertEquals("2", s.ui.vstup)
        s.vm.hotove()
        assertEquals(MAX_RADKU + 1, s.prodej.poslednePolozky.size)
        assertEquals(Halere((MAX_RADKU + 2) * 100L), s.prodej.posledniCelkem)
    }

    /** Limit platí i pro nové předvolby a QR nese stejných 200 položek; po „−“ jde zase přidat. */
    @Test
    fun plnyKosikZPredvolebZaplatiQrAPoOdebraniUvolniMisto() = testVm {
        val s = sestav()
        repeat(MAX_RADKU + 1) { s.vm.pridejPredvolbu(Predvolba(10L + it, "P$it", Halere(100))) }
        assertEquals(MAX_RADKU, s.ui.kosik.size)
        s.vm.zadej("2")
        s.vm.qr()
        val (polozky, celkem) = s.prodej.rezervujVolani.single()
        assertEquals(MAX_RADKU + 1, polozky.size)
        assertEquals("Zboží" to 200L, polozky.strucne().last())
        assertEquals(Halere((MAX_RADKU + 2) * 100L), celkem)
        s.vm.zeptejSeNaZruseniQr(assertNotNull(s.ui.nedokoncenaQr))
        s.vm.zrusQr()
        s.vm.odeberJednotku(0)
        assertTrue(s.ui.lzePridat)
        s.vm.pridat()
        assertEquals(MAX_RADKU, s.ui.kosik.size)
        assertEquals(Halere(200), s.ui.kosik.last().cenaKs)
        assertEquals("", s.ui.vstup)
    }

    /** Skutečná obrazovka překreslí `uiState` až po ťuknutí: rychlá ťuknutí nic nezdvojí ani neztratí. */
    @Test
    fun rychlaTuknutiSOpozdenymUiStatePlatiPresneZadanouCastku() {
        val d = StandardTestDispatcher()
        Dispatchers.setMain(d)
        try {
            runTest(d) {
                for (platbaQr in listOf(false, true)) {
                    val s = sestav()
                    runCurrent()
                    s.vm.pridejPredvolbu(med)
                    runCurrent()
                    s.vm.zadej("60")
                    s.vm.pridat()
                    s.vm.pridat()
                    s.vm.zadej("20")
                    assertEquals(Halere(18_000), s.ui.celkem, "uiState je zastaralý")
                    if (platbaQr) s.vm.qr() else s.vm.hotove()
                    runCurrent()
                    val (polozky, celkem) = if (platbaQr) {
                        s.prodej.rezervujVolani.single()
                    } else {
                        assertEquals(1, s.prodej.pocetProdeju)
                        s.prodej.poslednePolozky to s.prodej.posledniCelkem
                    }
                    assertEquals(listOf("Med" to 18_000L, "Zboží" to 6_000L, "Zboží" to 2_000L), polozky.strucne())
                    assertEquals(Halere(26_000), celkem)
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    /** Nejasný prodej: do ověření košík stojí; nalezená tržba vyprázdní i naťukanou částku, nenalezená nechá obojí. */
    @Test
    fun nejasneHotoveDrziKosikDoOvereniANeprodaDvakrat() = testVm {
        for (ulozena in listOf(true, false)) {
            val s = sestav()
            s.pridej("125")
            s.vm.zadej("60")
            s.prodej.prodej = ProdejVysledek.Chyba("x")
            s.prodej.posledniPoProdeji = ProdejVysledek.Chyba("cteni")
            s.vm.hotove()
            assertTrue(s.ui.nejasny)
            s.vm.pridat()
            s.vm.cislice('5')
            s.vm.pridejPredvolbu(med)
            s.vm.hotove()
            s.vm.qr()
            assertEquals(1, s.ui.kosik.size)
            assertEquals("60", s.ui.vstup)
            assertEquals(1, s.prodej.pocetProdeju)
            assertEquals(0, s.prodej.pocetRezervaci)
            s.prodej.posledni = ProdejVysledek.Ok(if (ulozena) hotova(2, celkem = Halere(18_500)) else null)
            s.vm.overZnovu()
            assertFalse(s.ui.nejasny)
            assertEquals(Halere(if (ulozena) 0 else 18_500), s.ui.celkem, "uložená: $ulozena")
            assertEquals(if (ulozena) "" else "60", s.ui.vstup)
            assertEquals(1, s.prodej.pocetProdeju)
        }
    }

    /** Košík změněný po zrušení QR už k ní nepatří: její pozdní „Zaplaceno“ přidané zboží nesmaže. */
    @Test
    fun poZmeneKosikuPozdniZaplacenoZruseneQrKosikNevyprazdni() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        s.vm.qr()
        s.relace.zrusQr("2710000002") // na QR obrazovce
        s.vm.pridat()
        s.vm.zadej("60")
        s.relace.zaplacenoQr("2710000002", Halere(12_500), Halere(0))
        assertEquals(Halere(18_500), s.ui.celkem)
    }

    @Test
    fun pridanoUkazujeNaRadekAPoradiSeNeopakuje() = testVm {
        val s = sestav()
        s.vm.pridejPredvolbu(med)
        assertEquals(Pridano(0, 1), s.ui.pridano)
        s.vm.pridejPredvolbu(med)
        assertEquals(Pridano(0, 2), s.ui.pridano, "sloučená předvolba: index jejího řádku")
        s.pridej("60")
        assertEquals(Pridano(1, 3), s.ui.pridano)
        s.vm.odeberJednotku(1)
        assertNull(s.ui.pridano)
        s.pridej("60")
        assertEquals(Pridano(1, 4), s.ui.pridano)
        s.vm.hotove()
        assertNull(s.ui.pridano)
        s.relace.novy()
        s.pridej("60")
        assertEquals(Pridano(0, 5), s.ui.pridano)
        s.vm.qr()
        s.relace.zaplacenoQr("2710000002", Halere(6_000), Halere(0))
        assertNull(s.ui.pridano)
    }

    @Test
    fun pridatMeziTuknutimNaQrARezervaciNicNezmeni() = testVm {
        val s = sestav()
        s.vm.zadej("60")
        s.prodej.branaQr = CompletableDeferred()
        s.vm.qr()
        s.vm.pridat()
        assertTrue(s.ui.kosik.isEmpty())
        assertEquals("60", s.ui.vstup)
        s.prodej.branaQr!!.complete(Unit)
        s.vm.pridat()
        assertTrue(s.ui.kosik.isEmpty(), "ani s otevřenou QR")
    }

    /** Neví se, zda rezervace vznikla: „Přidat“ stojí, dokud ji čtení nenajde nebo nevyloučí. */
    @Test
    fun nejasnaRezervaceQrDrziNatukanouDoOvereni() = testVm {
        for (vznikla in listOf(true, false)) {
            val s = sestav()
            s.vm.zadej("60")
            s.prodej.rezervuj = ProdejVysledek.Chyba("x")
            s.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
            s.vm.qr()
            assertTrue(s.ui.nejasny)
            s.vm.pridat()
            assertEquals("60", s.ui.vstup)
            s.prodej.otevrenaVynucena = null
            if (vznikla) s.prodej.rezervace = QrRezervace("2710000002", Halere(6_000), Halere(6_000), 1_800_000_000)
            s.vm.overZnovu()
            s.vm.pridat()
            assertEquals(if (vznikla) 0 else 1, s.ui.kosik.size, "vznikla: $vznikla")
            assertEquals(Halere(6_000), s.ui.celkem)
        }
    }

    @Test
    fun poZruseniQrAPridatNeseNovaQrObaRadky() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        s.vm.qr()
        s.vm.zeptejSeNaZruseniQr(assertNotNull(s.ui.nedokoncenaQr))
        s.vm.zrusQr()
        s.vm.pridat()
        s.vm.zadej("60")
        s.vm.qr()
        val (polozky, celkem) = s.prodej.rezervujVolani.last()
        assertEquals(listOf("Zboží" to 12_500L, "Zboží" to 6_000L), polozky.strucne())
        assertEquals(Halere(18_500), celkem)
    }

    /** „Prodat jen za X hotově“: položky se znovu neposílají, košík se vyprázdní jen u QR z něj. */
    @Test
    fun prodejPrevzateHotovostiVyprazdniJenSvujKosik() = testVm {
        val rezervace = QrRezervace("2710000002", Halere(8_500), Halere(18_500), 1_800_000_000)
        val s = sestav()
        s.prodej.rezervuj = ProdejVysledek.Ok(rezervace)
        s.pridej("125")
        s.vm.zadej("60")
        s.vm.qr(Halere(10_000))
        s.vm.zeptejSeNaZruseniQr(assertNotNull(s.ui.nedokoncenaQr))
        s.vm.prodatZaHotove()
        assertEquals(listOf("2710000002"), s.prodej.zrusenaSHotovosti)
        assertEquals(0, s.prodej.pocetProdeju)
        assertTrue(s.ui.kosik.isEmpty())
        assertNull(s.ui.rozepsana)

        val cizi = sestav(FakeJadro().also { it.prodej.rezervace = rezervace })
        cizi.pridej("125")
        cizi.vm.zadej("60")
        cizi.vm.zeptejSeNaZruseniQr(assertNotNull(cizi.ui.nedokoncenaQr))
        cizi.vm.prodatZaHotove()
        assertEquals(listOf("2710000002"), cizi.prodej.zrusenaSHotovosti)
        assertEquals(1, cizi.ui.kosik.size)
        assertEquals("60", cizi.ui.vstup)
    }
}
