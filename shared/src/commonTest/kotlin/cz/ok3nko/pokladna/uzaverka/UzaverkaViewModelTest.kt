@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.uzaverka

import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class UzaverkaViewModelTest {
    private class S(val vm: UzaverkaViewModel, val j: FakeJadro, val udalosti: MutableList<UdalostUzaverky>)

    private fun kc(k: Long) = Halere(k * 100)

    private fun navrh(
        prodejHotove: Long = 420_000,
        prodejQr: Long = 0,
        pocetProdeju: Int = 3,
        pocatek: Halere? = null,
        ceka: Int = 0,
        odmitnuto: Int = 0,
    ): NavrhUzaverky = TestovaciTovarny.navrhUzaverky(
        souhrn = TestovaciTovarny.souhrnTrzeb(
            pocetProdeju = pocetProdeju,
            prodejHotove = Halere(prodejHotove),
            prodejQr = Halere(prodejQr),
            eetCeka = ceka,
            eetOdmitnuto = odmitnuto,
        ),
        navrhPocatku = pocatek,
    )

    private fun TestScope.sestav(
        navrh: NavrhUzaverky = navrh(),
        log: MutableList<String>? = null,
        scope: CoroutineScope = backgroundScope,
        priprav: FakeJadro.() -> Unit = {},
    ): S {
        val j = FakeJadro()
        j.uzaverky.nastavNavrh(UzaverkaVysledek.Ok(navrh))
        j.priprav()
        val logger = log?.let { Logger(StaticConfig(logWriterList = listOf(ZachytLogu(it))), "Test") }
        val vm = UzaverkaViewModel(FakeZdroj(j), scope, logger, ted = { 1_800_000_000L })
        val u = mutableListOf<UdalostUzaverky>()
        backgroundScope.launch { vm.udalosti.collect { u += it } }
        return S(vm, j, u)
    }

    private fun S.uzavri() {
        vm.otevriDialog()
        vm.potvrdUzavreni()
    }

    @Test
    fun nacitaBehemDoslaniPakNavrh() = testVm {
        val brana = CompletableDeferred<Unit>()
        val s = sestav { uzaverky.branaNavrhu = brana }
        assertEquals(FazeUzaverky.NACITA, s.vm.uiState.value.faze)
        assertNull(s.vm.uiState.value.navrh)
        brana.complete(Unit)
        assertEquals(FazeUzaverky.NAVRH, s.vm.uiState.value.faze)
        assertTrue(s.vm.uiState.value.navrh != null)
        // první návrh se skutečným doslaním (limit z `core`)
        assertEquals(listOf<Duration?>(null), s.j.uzaverky.navrhVolani)
    }

    @Test
    fun navrhSelhal() = testVm {
        val s = sestav { uzaverky.nastavNavrh(UzaverkaVysledek.Chyba("x")) }
        assertEquals(ChybaNacteni.CHYBA, s.vm.uiState.value.chyba)
        assertEquals(FazeUzaverky.NAVRH, s.vm.uiState.value.faze)
        s.j.uzaverky.nastavNavrh(UzaverkaVysledek.Ok(navrh()))
        s.vm.zkusitZnovu()
        assertNull(s.vm.uiState.value.chyba)
        assertTrue(s.vm.uiState.value.navrh != null)
    }

    @Test
    fun jadroNeniOtevrene() = testVm {
        val vm = UzaverkaViewModel(FakeZdroj(), backgroundScope)
        assertEquals(ChybaNacteni.CEKA_NA_DB, vm.uiState.value.chyba)
    }

    @Test
    fun pocatekSePredvyplniAHlavickaZnaPredchoziUzaverku() = testVm {
        val s = sestav(navrh(pocatek = kc(2_000))) {
            uzaverky.ulozene += TestovaciTovarny.uzaverka(id = 3, vytvoreno = 1_700_000_000L)
        }
        assertEquals("2000", s.vm.uiState.value.pocatek)
        assertEquals(PredchoziUzaverka.Cas(1_700_000_000L), s.vm.uiState.value.predchozi)
        val prvni = sestav()
        assertEquals(PredchoziUzaverka.Zadna, prvni.vm.uiState.value.predchozi)
    }

    // --- každá větev UzaverkaVysledek ---

    @Test
    fun okVedeNaDetail() = testVm {
        val s = sestav()
        s.uzavri()
        assertEquals(FazeUzaverky.HOTOVO, s.vm.uiState.value.faze)
        assertEquals(listOf<UdalostUzaverky>(UdalostUzaverky.Ulozena(7)), s.udalosti)
    }

    @Test
    fun otevrenaRezervaceNabidneQr() = testVm {
        val s = sestav { uzaverky.uzavriVysledek = UzaverkaVysledek.OtevrenaRezervace("2610000150") }
        s.uzavri()
        assertEquals(HlaskaUzaverky.OtevrenaRezervace("2610000150"), s.vm.uiState.value.hlaska)
        assertEquals(FazeUzaverky.NAVRH, s.vm.uiState.value.faze)
        assertTrue(s.udalosti.isEmpty())
    }

    @Test
    fun neaktualniNactePoZnovuBezDoslaniAHotovostiZustanou() = testVm {
        val druhy = navrh(prodejHotove = 500_000)
        val s = sestav {
            uzaverky.uzavriVysledek = UzaverkaVysledek.Neaktualni
            uzaverky.navrhy = mutableListOf(UzaverkaVysledek.Ok(navrh()), UzaverkaVysledek.Ok(druhy))
        }
        s.vm.zmenPocatek("2000")
        s.vm.zmenKonec("6000")
        // proti prvnímu návrhu: 6 000 − (2 000 + 4 200)
        assertEquals(Halere(-20_000), s.vm.uiState.value.rozdil)
        s.uzavri()
        val st = s.vm.uiState.value
        // nový návrh je ten druhý a rozdíl je přepočtený proti němu: 6 000 − (2 000 + 5 000)
        assertEquals(Halere(500_000), st.navrh?.souhrn?.prodejHotove)
        assertEquals(Halere(-100_000), st.rozdil)
        assertEquals(HlaskaUzaverky.Neaktualni, st.hlaska)
        assertEquals(listOf(null, 0.seconds), s.j.uzaverky.navrhVolani)
        assertEquals("2000", st.pocatek)
        assertEquals("6000", st.konec)
        // dialog až po dalším stisku
        assertFalse(st.dialog)
        assertEquals(FazeUzaverky.NAVRH, st.faze)
        assertEquals(1, s.j.uzaverky.uzavriVolani.size)
    }

    @Test
    fun neplatnyVstupOznaciPole() = testVm {
        val s = sestav { uzaverky.uzavriVysledek = UzaverkaVysledek.NeplatnyVstup(listOf("hotovostKonec")) }
        s.vm.zmenKonec("6000")
        s.uzavri()
        assertNull(s.vm.uiState.value.chybaPocatek)
        assertEquals(ChybaHotovosti.NEPLATNA, s.vm.uiState.value.chybaKonec)
        assertEquals(FazeUzaverky.NAVRH, s.vm.uiState.value.faze)
    }

    @Test
    fun jenOvereni() = testVm {
        val s = sestav { uzaverky.uzavriVysledek = UzaverkaVysledek.JenOvereni }
        s.uzavri()
        assertEquals(HlaskaUzaverky.JenOvereni, s.vm.uiState.value.hlaska)
        assertEquals(FazeUzaverky.NAVRH, s.vm.uiState.value.faze)
    }

    @Test
    fun dbNedostupnaAChybaNactouNavrhZnovuAHotovostiZustanou() = testVm {
        for (v in listOf<UzaverkaVysledek<Nothing>>(
            UzaverkaVysledek.DbNedostupna(ZdraviDb.ZAVRENA),
            UzaverkaVysledek.Chyba("x"),
        )) {
            val s = sestav { uzaverky.uzavriVysledek = v }
            s.vm.zmenPocatek("100")
            s.vm.zmenKonec("200")
            s.uzavri()
            assertEquals(HlaskaUzaverky.Neulozena, s.vm.uiState.value.hlaska)
            assertEquals(listOf(null, 0.seconds), s.j.uzaverky.navrhVolani)
            assertEquals("100", s.vm.uiState.value.pocatek)
            assertEquals("200", s.vm.uiState.value.konec)
            assertEquals(FazeUzaverky.NAVRH, s.vm.uiState.value.faze)
            assertTrue(s.udalosti.isEmpty())
        }
    }

    // --- souběh ---

    @Test
    fun dvojiStiskJeJednoUzavri() = testVm {
        val brana = CompletableDeferred<Unit>()
        val s = sestav { uzaverky.branaUzavri = brana }
        s.vm.otevriDialog()
        s.vm.potvrdUzavreni()
        s.vm.potvrdUzavreni()
        s.vm.otevriDialog()
        s.vm.potvrdUzavreni()
        assertEquals(FazeUzaverky.UZAVIRA, s.vm.uiState.value.faze)
        assertEquals(1, s.j.uzaverky.uzavriVolani.size)
        brana.complete(Unit)
        assertEquals(1, s.j.uzaverky.uzavriVolani.size)
        assertEquals(FazeUzaverky.HOTOVO, s.vm.uiState.value.faze)
    }

    @Test
    fun uzavriDokonciIPoZavreniObrazovky() = testVm {
        val brana = CompletableDeferred<Unit>()
        val s = sestav { uzaverky.branaUzavri = brana }
        s.vm.otevriDialog()
        s.vm.potvrdUzavreni()
        // odchod z obrazovky = zrušení scope ViewModelu; aplikační scope běží dál
        s.vm.viewModelScope.cancel()
        brana.complete(Unit)
        assertEquals(FazeUzaverky.HOTOVO, s.vm.uiState.value.faze)
        assertEquals(1, s.j.uzaverky.uzavriVolani.size)
    }

    @Test
    fun dialogSeNeotevrePriChybeVPoli() = testVm {
        val s = sestav()
        s.vm.zmenKonec("12,5")
        s.vm.otevriDialog()
        assertFalse(s.vm.uiState.value.dialog)
        s.vm.zmenKonec("")
        s.vm.otevriDialog()
        assertTrue(s.vm.uiState.value.dialog)
        s.vm.zavriDialog()
        s.vm.potvrdUzavreni()
        assertTrue(s.j.uzaverky.uzavriVolani.isEmpty())
    }

    // --- hotovost ---

    @Test
    fun hotovostSePredaCelaProzdneJeNull() = testVm {
        val prazdne = sestav()
        prazdne.uzavri()
        assertNull(prazdne.j.uzaverky.uzavriVolani.single().pocatek)
        assertNull(prazdne.j.uzaverky.uzavriVolani.single().konec)

        val s = sestav()
        s.vm.zmenPocatek("2 000")
        s.vm.zmenKonec("99999999")
        s.uzavri()
        assertEquals(kc(2_000), s.j.uzaverky.uzavriVolani.single().pocatek)
        assertEquals(kc(99_999_999), s.j.uzaverky.uzavriVolani.single().konec)
    }

    @Test
    fun halereANadMaximumOdmitnuty() = testVm {
        val s = sestav()
        s.vm.zmenPocatek("12,50")
        assertEquals(ChybaHotovosti.NEPLATNA, s.vm.uiState.value.chybaPocatek)
        s.vm.zmenPocatek("100000000")
        assertEquals(ChybaHotovosti.MIMO_ROZSAH, s.vm.uiState.value.chybaPocatek)
        s.vm.zmenKonec("-5")
        assertEquals(ChybaHotovosti.NEPLATNA, s.vm.uiState.value.chybaKonec)
        s.vm.zmenKonec("abc")
        assertEquals(ChybaHotovosti.NEPLATNA, s.vm.uiState.value.chybaKonec)
        s.vm.otevriDialog()
        assertFalse(s.vm.uiState.value.dialog)
        s.vm.zmenPocatek("0")
        s.vm.zmenKonec("")
        assertNull(s.vm.uiState.value.chybaPocatek)
        assertNull(s.vm.uiState.value.chybaKonec)
    }

    @Test
    fun parsovaniHotovosti() {
        assertEquals(Hotovost.Prazdna, parsujHotovost(""))
        assertEquals(Hotovost.Prazdna, parsujHotovost("  "))
        assertEquals(Hotovost.Ok(Halere(0)), parsujHotovost("0"))
        assertEquals(Hotovost.Ok(Halere(0)), parsujHotovost("000"))
        assertEquals(Hotovost.Ok(Halere(200_000)), parsujHotovost("2\u00A0000"))
        assertEquals(Hotovost.Ok(Halere(9_999_999_900)), parsujHotovost("99999999"))
        assertEquals(Hotovost.Chyba(ChybaHotovosti.MIMO_ROZSAH), parsujHotovost("100000000"))
        assertEquals(Hotovost.Ok(Halere(100)), parsujHotovost("000000001"))
        assertEquals(Hotovost.Chyba(ChybaHotovosti.NEPLATNA), parsujHotovost("1,5"))
        assertEquals(Hotovost.Chyba(ChybaHotovosti.NEPLATNA), parsujHotovost("1.5"))
        assertEquals(Hotovost.Chyba(ChybaHotovosti.NEPLATNA), parsujHotovost("+1"))
    }

    @Test
    fun rozdilSediChybiPrebyvaIsHalerAmi() = testVm {
        // očekáváno = počátek 2 000 Kč + hotově 6 120,50 Kč = 8 120,50 Kč
        val s = sestav(navrh(prodejHotove = 612_050))
        s.vm.zmenPocatek("2000")
        assertNull(s.vm.uiState.value.rozdil)
        s.vm.zmenKonec("8120")
        assertEquals(Halere(-50), s.vm.uiState.value.rozdil)
        s.vm.zmenKonec("8000")
        assertEquals(Halere(-12_050), s.vm.uiState.value.rozdil)
        s.vm.zmenKonec("8200")
        assertEquals(Halere(7_950), s.vm.uiState.value.rozdil)
        // „sedí“ nastane jen u celých Kč (tady očekávaná hotovost haléře má)
        val sedi = sestav(navrh(prodejHotove = 612_000))
        sedi.vm.zmenPocatek("2000")
        sedi.vm.zmenKonec("8120")
        assertEquals(Halere(0), sedi.vm.uiState.value.rozdil)
        // chybná hodnota rozdíl zruší
        sedi.vm.zmenKonec("8,5")
        assertNull(sedi.vm.uiState.value.rozdil)
    }

    @Test
    fun qrSeNikdyNepocitaDoOcekavaneHotovosti() = testVm {
        // jen QR platby: hotovost se nezměnila, rozdíl je proti samotnému počátku
        val jenQr = sestav(navrh(prodejHotove = 0, prodejQr = 150_000))
        jenQr.vm.zmenPocatek("1000")
        jenQr.vm.zmenKonec("1000")
        assertEquals(Halere(0), jenQr.vm.uiState.value.rozdil)
        // kombinovaná platba: hotová část 600 Kč, QR 400 Kč; očekávaná jen počátek + hotová část
        val komb = sestav(navrh(prodejHotove = 60_000, prodejQr = 40_000))
        komb.vm.zmenPocatek("1000")
        komb.vm.zmenKonec("1600")
        assertEquals(Halere(0), komb.vm.uiState.value.rozdil)
        komb.vm.zmenKonec("2000")
        assertEquals(Halere(40_000), komb.vm.uiState.value.rozdil)
    }

    // --- záložka Dnes ---

    @Test
    fun dnesJeJenPrehledBezNavrhuAFronty() = testVm {
        val s = sestav {
            uzaverky.dnes = UzaverkaVysledek.Ok(TestovaciTovarny.souhrnTrzeb(pocetProdeju = 2))
        }
        val navrhPred = s.vm.uiState.value.navrh
        s.vm.zmenZalozku(ZalozkaUzaverky.DNES)
        val st = s.vm.uiState.value
        assertEquals(2, st.dnes?.pocetProdeju)
        assertFalse(st.dnesNacita)
        assertEquals(1, s.j.uzaverky.pocetPrehleduDne)
        assertEquals(1, s.j.uzaverky.navrhVolani.size)
        assertEquals(navrhPred, st.navrh)
        // v záložce Dnes nejde uzavřít
        s.vm.otevriDialog()
        assertFalse(s.vm.uiState.value.dialog)
    }

    @Test
    fun dnesChyba() = testVm {
        val s = sestav { uzaverky.dnes = UzaverkaVysledek.Chyba("x") }
        s.vm.zmenZalozku(ZalozkaUzaverky.DNES)
        assertTrue(s.vm.uiState.value.chybaDnes)
        s.j.uzaverky.dnes = UzaverkaVysledek.Ok(TestovaciTovarny.souhrnTrzeb())
        s.vm.zkusitZnovu()
        assertFalse(s.vm.uiState.value.chybaDnes)
    }

    // --- log ---

    @Test
    fun logObsahujeJenTypVysledkuAId() = testVm {
        val log = mutableListOf<String>()
        val souhrn = TestovaciTovarny.souhrnTrzeb(pocetProdeju = 1, prodejHotove = Halere(123_456))
        val kombinace = listOf<UzaverkaVysledek<Uzaverka>>(
            UzaverkaVysledek.Ok(TestovaciTovarny.uzaverka(id = 42, souhrn = souhrn)),
            UzaverkaVysledek.OtevrenaRezervace("2610000150"),
            UzaverkaVysledek.Neaktualni,
            UzaverkaVysledek.NeplatnyVstup(listOf("hotovostKonec")),
            UzaverkaVysledek.JenOvereni,
            UzaverkaVysledek.DbNedostupna(ZdraviDb.POSKOZENA),
            UzaverkaVysledek.Chyba("Tajne 987654"),
        )
        for (v in kombinace) {
            val s = sestav(navrh(prodejHotove = 123_456, prodejQr = 654_321), log) { uzaverky.uzavriVysledek = v }
            s.vm.zmenPocatek("77777")
            s.vm.zmenKonec("88888")
            s.uzavri()
        }
        val text = log.joinToString("\n")
        assertTrue("Ok id=42" in text, text)
        assertTrue("OtevrenaRezervace" in text, text)
        assertEquals(kombinace.size, log.count { "uzavreni vysledek=" in it }, text)
        // žádné částky (součty, zadané hotovosti), číslo dokladu ani text chyby
        val zakazano = listOf("123456", "1234,56", "654321", "77777", "88888", "2610000150", "Tajne", "987654", "Kč")
        for (zakazane in zakazano) {
            assertFalse(zakazane in text, "$zakazane v logu: $text")
        }
    }

    @Test
    fun souctyCelkemJeHotoveAQr() {
        val s = TestovaciTovarny.souhrnTrzeb(
            pocetProdeju = 3,
            pocetStoren = 1,
            prodejHotove = Halere(60_000),
            prodejQr = Halere(40_000),
            stornoHotove = Halere(-8_000),
            stornoPrevod = Halere(-5_000),
        )
        assertEquals(Halere(52_000), s.celkemHotove())
        assertEquals(Halere(35_000), s.celkemQr())
        assertEquals(Halere(87_000), s.celkem())
        // QR (prodej ani převod storna) není v očekávané hotovosti
        assertEquals(Halere(100_000 + 60_000 - 8_000), s.ocekavanaHotovost(Halere(100_000)))
        val jenQr = TestovaciTovarny.souhrnTrzeb(pocetProdeju = 1, prodejQr = Halere(25_000))
        assertEquals(Halere(0), jenQr.celkemHotove())
        assertEquals(jenQr.celkemQr(), jenQr.celkem())
        assertEquals(Halere(7_000), jenQr.ocekavanaHotovost(Halere(7_000)))
    }

    // --- prázdná směna a EET ---

    @Test
    fun prazdnaSmenaPodlePoctuProdejuAStoren() {
        assertTrue(TestovaciTovarny.souhrnTrzeb().jePrazdny())
        assertTrue(TestovaciTovarny.souhrnTrzeb(pocetPropadlych = 3).jePrazdny())
        assertFalse(TestovaciTovarny.souhrnTrzeb(pocetProdeju = 1).jePrazdny())
        assertFalse(TestovaciTovarny.souhrnTrzeb(pocetStoren = 1).jePrazdny())
    }

    @Test
    fun odmitnutaJeNezaevidovana() {
        val odm = TestovaciTovarny.trzbaKratce(stav = cz.ok3nko.pokladna.core.model.StavEet.ODMITNUTA)
        val ceka = TestovaciTovarny.trzbaKratce(stav = cz.ok3nko.pokladna.core.model.StavEet.CEKA)
        assertEquals(StavNepotvrzene.NEZAEVIDOVANO, odm.stavNepotvrzene())
        assertEquals(StavNepotvrzene.CEKA, ceka.stavNepotvrzene())
    }

    @Test
    fun aDalsiPodleSouctu() {
        fun navrhSPocty(vSeznamu: Int, ceka: Int, odmitnuto: Int) = TestovaciTovarny.navrhUzaverky(
            souhrn = TestovaciTovarny.souhrnTrzeb(eetCeka = ceka, eetOdmitnuto = odmitnuto),
            nepotvrzene = List(vSeznamu) { TestovaciTovarny.trzbaKratce(id = it + 1L) },
        )
        assertFalse(navrhSPocty(49, 40, 9).maDalsiNepotvrzene())
        assertFalse(navrhSPocty(0, 0, 0).maDalsiNepotvrzene())
        assertTrue(navrhSPocty(50, 41, 10).maDalsiNepotvrzene())
        assertFalse(navrhSPocty(50, 40, 10).maDalsiNepotvrzene())
        assertEquals(51, navrhSPocty(50, 41, 10).souhrn.nepotvrzeno())
    }
}
