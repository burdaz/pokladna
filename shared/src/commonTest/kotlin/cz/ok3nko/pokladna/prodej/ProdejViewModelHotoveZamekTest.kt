package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Košík platí od ťuknutí na Hotově: prodej čeká na ověření času a co obsluha ťukne mezitím, nesmí změnit prodané
 * položky ani částku (dřív 125, Hotově, ⌫ → tržba 12 Kč).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProdejViewModelHotoveZamekTest {
    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    /** Čtení jádra v relaci jde na povel zrušit (`CancellationException` projde až do ViewModelu). */
    private class ZdrojRelace(private val zdroj: ZdrojJadra) : ZdrojJadra {
        var zrusit = false
        override val stav: StateFlow<StavJadra>
            get() = if (zrusit) throw CancellationException("zrušeno") else zdroj.stav
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    private class S(
        val vm: ProdejViewModel,
        val relace: ProdejRelace,
        val jadro: FakeJadro,
        val zdroj: FakeZdroj,
        val zdrojRelace: ZdrojRelace,
    ) {
        val ui get() = vm.uiState.value
    }

    private fun TestScope.sestav(pomucka: Boolean = false): S {
        val j = FakeJadro()
        val zdroj = FakeZdroj(j)
        val zdrojRelace = ZdrojRelace(zdroj)
        val relace = ProdejRelace(zdrojRelace, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(med),
            object : NastaveniProdeje {
                override val pomuckaVraceni = pomucka
            },
            qrZapnuto = true,
            vychoziPopisZdroj = { "Zboží" },
        )
        return S(vm, relace, j, zdroj, zdrojRelace)
    }

    private fun ProdejViewModel.zadej(cislo: String) = cislo.forEach { cislice(it) }

    /** Jiné čtení drží `Mutex` relace, ověření času na něj čeká do dokončení vrácené brány. */
    private fun TestScope.podrzOvereni(s: S): CompletableDeferred<Unit> {
        val brana = CompletableDeferred<Unit>()
        backgroundScope.launch { s.relace.vykonej { brana.await() } }
        return brana
    }

    /** Vše, čím obsluha mění košík nebo začíná platbu. */
    private val tuknuti: List<Pair<String, (ProdejViewModel) -> Unit>> = listOf(
        "⌫" to { it.smazPosledni() },
        "5" to { it.cislice('5') },
        "00" to { it.dveNuly() },
        "Přidat" to { it.pridat() },
        "předvolba" to { it.pridejPredvolbu(med) },
        "− u předvolby" to { it.odeberJednotku(0) },
        "QR" to { it.qr() },
        "QR + Hotově" to { it.qr(Halere(10_000)) },
        "druhé Hotově" to { it.hotove() },
        "otevřít okno Hotově" to { it.otevriHotove() },
    )

    /** Právě [pocet] prodejů, poslední s [polozky] (název, částka v Kč) a s částkou jejich součtu; žádná QR. */
    private fun S.overProdej(vararg polozky: Pair<String, Long>, pocet: Int = 1, popis: String = "") {
        assertEquals(pocet, jadro.prodej.pocetProdeju, popis)
        assertEquals(
            polozky.map { (nazev, kc) -> nazev to Halere(kc * 100) },
            jadro.prodej.poslednePolozky.map { it.nazev to it.cenaCelkem },
            popis,
        )
        assertEquals(Halere(polozky.sumOf { it.second } * 100), jadro.prodej.posledniCelkem, popis)
        assertEquals(0, jadro.prodej.pocetRezervaci, popis)
    }

    /** Košík i platby jsou volné a ⌫ skutečně změní částku ze 125 na 12 Kč. */
    private fun S.overUvolneni() {
        assertFalse(ui.hotoveSePripravuje)
        assertTrue(ui.lzeMenitKosik)
        assertEquals("125", ui.vstup, "košík po neúspěchu zůstává")
        vm.smazPosledni()
        assertEquals(Halere(1_200), ui.celkem)
    }

    /** Otevření jádra znovu ověří čas (jako po změně hodin). */
    private fun S.otevriJadroZnovu() {
        zdroj.stavFlow.value = StavJadra.Neotevreno
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro)
    }

    // --- 1. ťuknutí po Hotově ---

    @Test
    fun smazaniHnedPoHotoveNezmeniTrzbu() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val brana = podrzOvereni(s)
        s.vm.hotove()
        s.vm.smazPosledni()
        assertEquals(0, s.jadro.prodej.pocetProdeju, "Hotově čeká na ověření času")
        brana.complete(Unit)
        s.overProdej("Zboží" to 125L)
    }

    @Test
    fun cisliceHnedPoHotoveNezmeniTrzbu() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val brana = podrzOvereni(s)
        s.vm.hotove()
        s.vm.cislice('5')
        assertEquals("125", s.ui.vstup)
        assertEquals(0, s.jadro.prodej.pocetProdeju, "Hotově čeká na ověření času")
        brana.complete(Unit)
        s.overProdej("Zboží" to 125L)
        // „5“ se nesmí přenést ani do dalšího nákupu
        assertEquals("", s.ui.vstup)
        assertTrue(s.ui.kosik.isEmpty())
    }

    /** Každé ťuknutí zvlášť, aby se změny navzájem nevyrušily. */
    @Test
    fun zadneTuknutiPoHotoveNezmeniProdaneZbozi() = testVm {
        tuknuti.forEach { (popis, tukni) ->
            val s = sestav()
            s.vm.pridejPredvolbu(med)
            s.vm.zadej("125")
            assertTrue(s.ui.lzeHotove && s.ui.lzeQr && s.ui.lzeMenitKosik, popis)
            val brana = podrzOvereni(s)
            s.vm.hotove()
            assertTrue(s.ui.hotoveSePripravuje, popis)
            assertFalse(s.ui.lzeHotove || s.ui.lzeQr || s.ui.lzeMenitKosik, popis)
            tukni(s.vm)
            assertEquals(Halere(30_500), s.ui.celkem, popis)
            assertEquals("125", s.ui.vstup, popis)
            assertEquals(0, s.jadro.prodej.pocetProdeju, popis)
            brana.complete(Unit)
            s.overProdej("Med" to 180L, "Zboží" to 125L, popis = popis)
            assertFalse(s.ui.sheetOtevren, popis)
            assertFalse(s.ui.hotoveSePripravuje, popis)
            assertTrue(s.ui.kosik.isEmpty(), popis)
        }
    }

    /** Skutečná obrazovka překreslí `uiState` až po ťuknutí: zámek musí platit i nad zastaralým stavem. */
    @Test
    fun zamekPlatiISOpozdenymUiState() {
        val d = StandardTestDispatcher()
        Dispatchers.setMain(d)
        try {
            runTest(d) {
                tuknuti.forEach { (popis, tukni) ->
                    val s = sestav()
                    runCurrent()
                    s.vm.pridejPredvolbu(med)
                    s.vm.zadej("125")
                    runCurrent()
                    val brana = podrzOvereni(s)
                    runCurrent()
                    s.vm.hotove()
                    assertTrue(s.ui.lzeMenitKosik && s.ui.lzeHotove && s.ui.lzeQr, "$popis: uiState je zastaralý")
                    tukni(s.vm)
                    runCurrent()
                    assertEquals("125", s.ui.vstup, popis)
                    assertEquals(0, s.jadro.prodej.pocetProdeju, popis)
                    brana.complete(Unit)
                    runCurrent()
                    s.overProdej("Med" to 180L, "Zboží" to 125L, popis = popis)
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    // --- 2. uvolnění zámku ---

    @Test
    fun poProdejiJdeZadatDalsiNakup() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        s.vm.hotove()
        s.overProdej("Zboží" to 125L)
        s.relace.novy()
        assertTrue(s.ui.lzeMenitKosik)
        s.vm.zadej("60")
        assertEquals(Halere(6_000), s.ui.celkem)
        s.vm.hotove()
        s.overProdej("Zboží" to 60L, pocet = 2)
    }

    @Test
    fun poBlokaciCasemJdeKosikZnovuMenit() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val brana = podrzOvereni(s)
        s.vm.hotove()
        s.jadro.prodej.blokaceCasu = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.OVERIT_DATUM, null)
        brana.complete(Unit)
        assertTrue(s.ui.cas.blokuje)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.overUvolneni()
        s.jadro.prodej.blokaceCasu = null
        s.otevriJadroZnovu() // karta času zmizí, dokud je vidět, tlačítko Hotově je zakázané
        assertTrue(s.ui.lzeHotove)
        s.vm.hotove()
        s.overProdej("Zboží" to 12L)
    }

    /** Čas nejde přečíst, dřívější karta času zůstává: neprodá se a košík je volný. */
    @Test
    fun poChybeCteniCasuSKartouJdeKosikZnovuMenit() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        s.jadro.prodej.blokaceCasu = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.OVERIT_DATUM, null)
        s.vm.hotove()
        assertTrue(s.ui.cas.blokuje)
        s.jadro.prodej.overCasVynuceny = ProdejVysledek.Chyba("cteni")
        val overeni = s.jadro.prodej.pocetOverCas
        s.vm.hotove()
        assertEquals(overeni + 1, s.jadro.prodej.pocetOverCas, "druhé Hotově znovu ověřilo čas")
        assertTrue(s.ui.cas.blokuje)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.overUvolneni()
    }

    /** Samotná chyba čtení času prodej nezastaví (čas znovu hlídá `core`), zboží je z okamžiku ťuknutí. */
    @Test
    fun chybaCteniCasuBezKartyProdaPuvodniKosik() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val brana = podrzOvereni(s)
        s.jadro.prodej.overCasVynuceny = ProdejVysledek.Chyba("cteni")
        s.vm.hotove()
        s.vm.smazPosledni()
        brana.complete(Unit)
        s.overProdej("Zboží" to 125L)
        assertFalse(s.ui.hotoveSePripravuje)
    }

    /** Jádro se během čekání zavře: ověření skončí výjimkou, po otevření jde košík měnit i prodat. */
    @Test
    fun poVyjimcePriCteniCasuJdeKosikZnovuMenit() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val brana = podrzOvereni(s)
        s.vm.hotove()
        s.zdroj.stavFlow.value = StavJadra.Neotevreno
        brana.complete(Unit)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        assertFalse(s.ui.hotoveSePripravuje)
        s.zdroj.stavFlow.value = StavJadra.Otevreno(s.jadro)
        s.overUvolneni()
        s.vm.hotove()
        s.overProdej("Zboží" to 12L)
    }

    /** Zrušené čtení času ukončí celou korutinu Hotově; zámek uvolní jen `finally`. */
    @Test
    fun poZrusenemCteniCasuJdeKosikZnovuMenit() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        s.zdrojRelace.zrusit = true
        s.vm.hotove()
        s.zdrojRelace.zrusit = false
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.overUvolneni()
        s.vm.hotove()
        s.overProdej("Zboží" to 12L)
    }

    @Test
    fun poNeuspesnemProdejiJdeKosikZnovuMenitAProdat() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val uspech = s.jadro.prodej.prodej
        s.jadro.prodej.prodej = ProdejVysledek.NeplatnaData
        val brana = podrzOvereni(s)
        s.vm.hotove()
        s.vm.smazPosledni()
        brana.complete(Unit)
        s.overProdej("Zboží" to 125L)
        assertIs<StavProdeje.Selhal>(s.ui.stavProdeje)
        s.overUvolneni()
        s.jadro.prodej.prodej = uspech
        s.vm.hotove()
        s.overProdej("Zboží" to 12L, pocet = 2)
        assertIs<StavProdeje.Hotovo>(s.ui.stavProdeje)
    }

    // --- 3. pomůcka vracení ---

    @Test
    fun otevreneOknoHotoveDrziKosikAProdaPuvodniCastku() = testVm {
        tuknuti.forEach { (popis, tukni) ->
            val s = sestav(pomucka = true)
            s.vm.pridejPredvolbu(med)
            s.vm.zadej("125")
            val brana = podrzOvereni(s)
            s.vm.hotove()
            tukni(s.vm) // ještě před otevřením okna
            brana.complete(Unit)
            assertTrue(s.ui.sheetOtevren, popis)
            assertFalse(s.ui.hotoveSePripravuje, popis)
            s.vm.nastavPrijato(Halere(50_000))
            assertFalse(s.ui.lzeHotove || s.ui.lzeQr || s.ui.lzeMenitKosik, popis)
            tukni(s.vm)
            assertEquals(Halere(30_500), s.ui.celkem, popis)
            assertEquals("125", s.ui.vstup, popis)
            assertEquals(Halere(50_000), s.ui.prijato, "$popis: zadané Přijato zůstává")
            assertEquals(0, s.jadro.prodej.pocetProdeju, popis)
            assertTrue(s.ui.lzePotvrditHotove, popis)
            s.vm.potvrditHotove()
            s.overProdej("Med" to 180L, "Zboží" to 125L, popis = popis)
            assertFalse(s.ui.sheetOtevren, popis)
        }
    }

    @Test
    fun poZavreniOknaHotoveJdeKosikMenitAProdatZnovu() = testVm {
        val s = sestav(pomucka = true)
        s.vm.zadej("125")
        s.vm.hotove()
        assertTrue(s.ui.sheetOtevren)
        s.vm.zavriHotove()
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.overUvolneni()
        s.vm.hotove()
        s.vm.potvrditHotove()
        s.overProdej("Zboží" to 12L)
    }

    /** Čas se zablokuje až s otevřeným oknem: neprodá se, okno jde zavřít a košík je volný. */
    @Test
    fun blokaceCasemPriOtevrenemOkneNeprodaAOknoJdeZavrit() = testVm {
        val s = sestav(pomucka = true)
        s.vm.zadej("125")
        s.vm.hotove()
        assertTrue(s.ui.sheetOtevren)
        s.jadro.prodej.blokaceCasu = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.OVERIT_DATUM, null)
        s.otevriJadroZnovu()
        assertTrue(s.ui.cas.blokuje)
        s.vm.potvrditHotove()
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.vm.zavriHotove()
        assertFalse(s.ui.sheetOtevren)
        s.overUvolneni()
    }

    // --- 4. číselník neproblikne ---

    @Test
    fun ciselnikJeVidetPoCelouDobuProdeje() = testVm {
        val s = sestav()
        s.vm.zadej("125")
        val stavy = mutableListOf<ProdejUiState>()
        backgroundScope.launch { s.vm.uiState.collect { stavy += it } }
        val brana = podrzOvereni(s)
        val ulozeni = CompletableDeferred<Unit>()
        s.jadro.prodej.brana = ulozeni
        s.vm.hotove()
        assertTrue(s.ui.hotoveSePripravuje)
        brana.complete(Unit)
        assertIs<StavProdeje.Probiha>(s.ui.stavProdeje)
        s.vm.smazPosledni()
        s.vm.pridat()
        s.vm.pridejPredvolbu(med)
        assertEquals("125", s.ui.vstup, "zámek drží i během ukládání")
        assertTrue(s.ui.kosik.isEmpty())
        ulozeni.complete(Unit)
        assertIs<StavProdeje.Hotovo>(s.ui.stavProdeje)
        s.overProdej("Zboží" to 125L)
        assertTrue(stavy.any { it.hotoveSePripravuje } && stavy.any { it.probiha }, "zachycené mezistavy")
        assertTrue(stavy.all { it.ciselnikVidet })
        // mezi zámkem z ťuknutí a prodejem není mezera, ve které by šel košík měnit
        val odTuknuti = stavy.dropWhile { !it.hotoveSePripravuje }
        assertTrue(odTuknuti.none { it.lzeMenitKosik })
    }
}
