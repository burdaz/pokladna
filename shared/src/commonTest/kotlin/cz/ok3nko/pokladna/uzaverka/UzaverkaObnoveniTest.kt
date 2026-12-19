@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.uzaverka

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class UzaverkaObnoveniTest {
    private fun navrh(prodejHotove: Long = 420_000): NavrhUzaverky = TestovaciTovarny.navrhUzaverky(
        souhrn = TestovaciTovarny.souhrnTrzeb(pocetProdeju = 2, prodejHotove = Halere(prodejHotove)),
    )

    private fun TestScope.vm(j: FakeJadro, log: MutableList<String>? = null): UzaverkaViewModel {
        val logger = log?.let { Logger(StaticConfig(logWriterList = listOf(ZachytLogu(it))), "Test") }
        return UzaverkaViewModel(FakeZdroj(j), backgroundScope, logger, ted = { 1_800_000_000L })
    }

    // --- DB otevřená později ---

    @Test
    fun uzaverkaSeNacteSamaPoOtevreniDb() = testVm {
        val zdroj = FakeZdroj()
        val v = UzaverkaViewModel(zdroj, backgroundScope)
        assertEquals(ChybaNacteni.CEKA_NA_DB, v.uiState.value.chyba)
        assertNull(v.uiState.value.navrh)
        zdroj.stavFlow.value = StavJadra.Otevreno(FakeJadro())
        assertNull(v.uiState.value.chyba)
        assertTrue(v.uiState.value.navrh != null)
        assertEquals(FazeUzaverky.NAVRH, v.uiState.value.faze)
    }

    @Test
    fun seznamADetailSeNactouSamyPoOtevreniDb() = testVm {
        val zdroj = FakeZdroj()
        val seznam = UzaverkySeznamViewModel(zdroj)
        val detail = DetailUzaverkyViewModel(1, zdroj)
        assertEquals(ChybaUzaverek.CEKA_NA_DB, seznam.uiState.value.chyba)
        assertEquals(ChybaUzaverek.CEKA_NA_DB, detail.uiState.value.chyba)
        val j = FakeJadro()
        j.uzaverky.ulozene += TestovaciTovarny.uzaverka(id = 1)
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertNull(seznam.uiState.value.chyba)
        assertEquals(1, seznam.uiState.value.radky.size)
        assertNull(detail.uiState.value.chyba)
        assertEquals(1L, detail.uiState.value.uzaverka?.id)
    }

    // --- návrat na obrazovku ---

    @Test
    fun navratObnoviNavrhAZachovaHotovost() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        v.zmenPocatek("2000")
        v.zmenKonec("6000")
        j.uzaverky.nastavNavrh(UzaverkaVysledek.Ok(navrh(prodejHotove = 500_000)))
        v.priNavratu()
        assertEquals(listOf<Duration?>(null, 0.seconds), j.uzaverky.navrhVolani)
        assertEquals(Halere(500_000), v.uiState.value.navrh?.souhrn?.prodejHotove)
        assertEquals("2000", v.uiState.value.pocatek)
        assertEquals("6000", v.uiState.value.konec)
        assertEquals(Halere(-100_000), v.uiState.value.rozdil)
        assertTrue(v.uiState.value.limitNula.not() || v.uiState.value.faze == FazeUzaverky.NAVRH)
    }

    @Test
    fun navratZrusiHlaskuOtevreneRezervace() = testVm {
        val j = FakeJadro()
        j.uzaverky.uzavriVysledek = UzaverkaVysledek.OtevrenaRezervace("2610000150")
        val v = vm(j)
        v.otevriDialog()
        v.potvrdUzavreni()
        assertEquals(HlaskaUzaverky.OtevrenaRezervace("2610000150"), v.uiState.value.hlaska)
        v.priNavratu()
        assertNull(v.uiState.value.hlaska)
    }

    @Test
    fun navratVDnesZnovuNactePrehled() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        v.zmenZalozku(ZalozkaUzaverky.DNES)
        assertEquals(1, j.uzaverky.pocetPrehleduDne)
        v.priNavratu()
        assertEquals(2, j.uzaverky.pocetPrehleduDne)
        assertEquals(1, j.uzaverky.navrhVolani.size)
    }

    @Test
    fun navratBehemUkladaniNicNedela() = testVm {
        val j = FakeJadro()
        val brana = kotlinx.coroutines.CompletableDeferred<Unit>()
        j.uzaverky.branaUzavri = brana
        val v = vm(j)
        v.otevriDialog()
        v.potvrdUzavreni()
        v.priNavratu()
        assertEquals(1, j.uzaverky.navrhVolani.size)
        brana.complete(Unit)
        assertEquals(FazeUzaverky.HOTOVO, v.uiState.value.faze)
    }

    @Test
    fun nepovedeneObnoveniDaChybuBezNavrhuAHotovostiZustanou() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        v.zmenPocatek("2000")
        v.zmenKonec("6000")
        j.uzaverky.nastavNavrh(UzaverkaVysledek.Chyba("x"))
        v.priNavratu()
        val st = v.uiState.value
        assertNull(st.navrh)
        assertNull(st.rozdil)
        assertEquals(ChybaNacteni.CHYBA, st.chyba)
        assertEquals(FazeUzaverky.NAVRH, st.faze)
        assertEquals("2000", st.pocatek)
        assertEquals("6000", st.konec)
        // Zkusit znovu bez doslání (návrh už jednou byl) a rozdíl se vrátí
        j.uzaverky.nastavNavrh(UzaverkaVysledek.Ok(navrh()))
        v.zkusitZnovu()
        assertEquals(0.seconds, j.uzaverky.navrhVolani.last())
        assertTrue(v.uiState.value.navrh != null)
        assertEquals(Halere(-20_000), v.uiState.value.rozdil)
    }

    @Test
    fun textNacitaniPodleLimitu() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        assertFalse(v.uiState.value.limitNula)
        val brana = kotlinx.coroutines.CompletableDeferred<Unit>()
        j.uzaverky.branaNavrhu = brana
        v.priNavratu()
        assertTrue(v.uiState.value.limitNula)
        assertEquals(FazeUzaverky.NACITA, v.uiState.value.faze)
        brana.complete(Unit)
        assertEquals(FazeUzaverky.NAVRH, v.uiState.value.faze)
    }

    // --- výjimky z core ---

    @Test
    fun vyjimkaZNavrhuNeshodiVmALogMaJenTyp() = testVm {
        val log = mutableListOf<String>()
        val j = FakeJadro()
        j.uzaverky.vyjimka = IllegalStateException("tajne 123456 Kč")
        val v = vm(j, log)
        assertEquals(ChybaNacteni.CHYBA, v.uiState.value.chyba)
        assertEquals(FazeUzaverky.NAVRH, v.uiState.value.faze)
        v.zmenZalozku(ZalozkaUzaverky.DNES)
        assertTrue(v.uiState.value.chybaDnes)
        val text = log.joinToString("\n")
        assertTrue("IllegalStateException" in text, text)
        assertFalse("tajne" in text || "123456" in text, text)
    }

    @Test
    fun vyjimkaZSeznamuADetailuJeChyba() = testVm {
        val j = FakeJadro()
        j.uzaverky.vyjimka = IllegalStateException("x")
        assertEquals(ChybaUzaverek.CHYBA, UzaverkySeznamViewModel(FakeZdroj(j)).uiState.value.chyba)
        assertEquals(ChybaUzaverek.CHYBA, DetailUzaverkyViewModel(1, FakeZdroj(j)).uiState.value.chyba)
    }

    // --- seznam: chyba další stránky ---

    @Test
    fun chybaDalsiStrankyJeVidetelnaAZmiziPriUspechu() = testVm {
        val j = FakeJadro()
        for (i in 1..60L) j.uzaverky.ulozene += TestovaciTovarny.uzaverka(id = i)
        val v = UzaverkySeznamViewModel(FakeZdroj(j))
        j.uzaverky.seznamVynucen = UzaverkaVysledek.Chyba("x")
        v.dalsiStranka()
        assertTrue(v.uiState.value.chybaDalsi)
        assertEquals(50, v.uiState.value.radky.size)
        j.uzaverky.seznamVynucen = null
        v.dalsiStranka()
        assertFalse(v.uiState.value.chybaDalsi)
        assertEquals(60, v.uiState.value.radky.size)
    }

    // --- řádky fronty ---

    @Test
    fun odmitnutaTrzbaStarsiNez48hNeniVObouRadcich() {
        val f = TestovaciTovarny.stavFronty {
            it.copy(cekajici = 3, odmitnute = 1, po24h = 3, po48h = 1)
        }
        val r = radkyFronty(f)
        assertEquals(1, r.nezaevidovano)
        assertEquals(2, r.pres24)
        assertEquals(1, r.pres48)
        assertTrue(r.zobrazit)
        assertTrue(r.odesilaSeDal)
    }

    @Test
    fun jenOdmitnutaTrzbaNetvrdiZeSeOdesilaDal() {
        val r = radkyFronty(TestovaciTovarny.stavFronty { it.copy(odmitnute = 1, po24h = 1, po48h = 1) })
        assertTrue(r.zobrazit)
        assertEquals(1, r.pres48)
        assertFalse(r.odesilaSeDal)
    }

    /** Uzávěrka mluví o nepotvrzených, ne o čekajících: odmítnutá ve lhůtě 24–48 h se ze součtu nesmí ztratit. */
    @Test
    fun odmitnutaMezi24A48hZustavaVNepotvrzenych() {
        val f = TestovaciTovarny.stavFronty {
            it.copy(cekajici = 1, odmitnute = 1, po24h = 3, odmitnutePo24h = 1, vBudoucnosti = 1)
        }
        val r = radkyFronty(f)
        assertEquals(2, r.pres24)
        assertEquals(0, r.pres48)
    }

    @Test
    fun neaktivniFrontaNeniTicha() {
        val f = TestovaciTovarny.stavFronty { it.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.ZAVRENO)) }
        val r = radkyFronty(f)
        assertEquals(ChipFronty.OdesilaniVypnuto, r.chip)
        assertTrue(r.zobrazit)
        assertTrue(r.stavOdesilani)
        assertFalse(r.odesilaSeDal)
    }

    @Test
    fun nepocitanaFrontaNeniTicha() {
        val r = radkyFronty(StavFronty.POCATECNI)
        assertEquals(ChipFronty.Zjistuji, r.chip)
        assertTrue(r.zobrazit)
        assertFalse(r.odesilaSeDal)
    }

    @Test
    fun klidnaFrontaSeNeukazeABlokaceZakazeDovetek() {
        assertFalse(radkyFronty(TestovaciTovarny.stavFronty()).zobrazit)
        val blok = radkyFronty(
            TestovaciTovarny.stavFronty { it.copy(cekajici = 1, po24h = 1, blokace = setOf(Blokace.SYSTEMOVA)) },
        )
        assertTrue(blok.zobrazit)
        assertFalse(blok.odesilaSeDal)
        assertEquals(Blokace.SYSTEMOVA, blok.blokace)
    }

    // --- datum v rozsahu ---

    @Test
    fun rozsahAPotvrzenaSDatemJenKdyzJeJinyDen() {
        val t = 1_797_341_520L
        val (od, doCasu) = okrajeRozsahu(t, t + 60, den = t)
        assertFalse('.' in od || '.' in doCasu)
        val (od2, do2) = okrajeRozsahu(t, t + 2 * 86_400, den = t)
        assertTrue('.' in od2 && '.' in do2)
        // celá směna z dřívějšího dne (uzavírá se až dnes): bez data by vypadala jako dnešní
        val (od3, do3) = okrajeRozsahu(t, t + 60, den = t + 2 * 86_400)
        assertTrue('.' in od3 && '.' in do3)
        assertFalse('.' in casNepotvrzene(t, t + 60))
        assertTrue('.' in casNepotvrzene(t, t + 2 * 86_400))
    }
}
