package cz.ok3nko.pokladna.vratka

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeProdej.VratkaVolani
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ParametryQr
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.hotovoStorno
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.vratka_err_storage_full
import cz.ok3nko.pokladna.resources.vratka_err_storage_full_transfer
import cz.ok3nko.pokladna.storno.ChybaStorna
import cz.ok3nko.pokladna.storno.StornoViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Vratka bez dokladu (C3-REQ23, docs/36 kap. 4.2 bod 7, docs/38 kap. 6, zadání kontrolora-eet 6.4). */
class VratkaViewModelTest {
    private class S(
        val vm: VratkaViewModel,
        val jadro: FakeJadro,
        val relace: ProdejRelace,
        val udalosti: MutableList<UdalostVratky>,
        val log: MutableList<String>,
    )

    private fun TestScope.sestav(
        j: FakeJadro = FakeJadro(),
        relace: ProdejRelace = ProdejRelace(FakeZdroj(j), backgroundScope),
        limit: Halere? = null,
        limitTok: MutableStateFlow<Halere> = MutableStateFlow(limit ?: NastaveniProdeje.VYCHOZI_LIMIT_VRATKY),
    ): S {
        val log = mutableListOf<String>()
        val nastaveni = object : NastaveniProdeje {
            override val limitVratkyBezDokladu: StateFlow<Halere> = limitTok
        }
        val vm = VratkaViewModel(
            zdroj = FakeZdroj(j),
            relace = relace,
            nastaveni = nastaveni,
            sestaveni = SestaveniInfo(overeneProTest(true)),
            logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test"),
        )
        val u = mutableListOf<UdalostVratky>()
        backgroundScope.launch { vm.udalosti.collect { u += it } }
        return S(vm, j, relace, u, log)
    }

    private fun S.zadejAPotvrd(castka: String = "100") {
        vm.zmenVstup(castka)
        vm.vratit()
        vm.potvrd()
    }

    // --- zadání a validace ---

    @Test
    fun vychoziJeHotoveJineZarizeniBezCislaAPrazdnaCastkaTlacitkoZakazano() = testVm {
        val st = sestav().vm.uiState.value
        assertEquals(ZpusobVraceni.HOTOVE, st.zpusob)
        assertEquals(DuvodBezVazby.JINE_ZARIZENI, st.duvod)
        assertFalse(st.lzeVratit)
        assertEquals(Halere(100_000), st.limit)
    }

    @Test
    fun castkaHotoveJenCeleKcPrevodSHaleri() = testVm {
        val s = sestav()
        s.vm.zmenVstup("24,50")
        assertEquals(ChybaCastky.HALERE_HOTOVE, s.vm.uiState.value.chybaCastky)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        assertEquals(Halere(2_450), s.vm.uiState.value.castka)
        assertTrue(s.vm.uiState.value.lzeVratit)
        // zpět na hotově: částka se nepřepisuje, haléře ukáže chyba (vede na převod)
        s.vm.zvolZpusob(ZpusobVraceni.HOTOVE)
        assertEquals("24,50", s.vm.uiState.value.vstup)
        assertEquals(ChybaCastky.HALERE_HOTOVE, s.vm.uiState.value.chybaCastky)
        assertNull(s.vm.uiState.value.castka)
    }

    @Test
    fun nulaANeplatnaCastka() = testVm {
        val s = sestav()
        s.vm.zmenVstup("0")
        assertEquals(ChybaCastky.NULA, s.vm.uiState.value.chybaCastky)
        s.vm.zmenVstup("1,2,3")
        assertEquals(ChybaCastky.NEPLATNA, s.vm.uiState.value.chybaCastky)
        s.vm.zmenVstup("")
        assertNull(s.vm.uiState.value.chybaCastky)
        assertFalse(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun formatCislaPodleDuvoduSOriznutim() {
        // JINE_ZARIZENI: 1–25 znaků [0-9a-zA-Z.,:;/#_ -]
        for (c in listOf("A", "A-12/3", "a.b,c:d;e/f#g_h i-j", "x".repeat(25), "  A-1  ", "")) {
            assertNull(zkontrolujCislo(c, DuvodBezVazby.JINE_ZARIZENI), c)
        }
        for (c in listOf("x".repeat(26), "a*b", "č", "a\tb")) {
            assertEquals(ChybaCisla.FORMAT, zkontrolujCislo(c, DuvodBezVazby.JINE_ZARIZENI), c)
        }
        // PRODEJ_NEDOSTUPNY: přesně 10 číslic
        for (c in listOf("2610000123", " 2610000123 ", "")) {
            assertNull(zkontrolujCislo(c, DuvodBezVazby.PRODEJ_NEDOSTUPNY), c)
        }
        for (c in listOf("261000012", "26100001234", "261000012A", "2610 00123")) {
            assertEquals(ChybaCisla.FORMAT, zkontrolujCislo(c, DuvodBezVazby.PRODEJ_NEDOSTUPNY), c)
        }
    }

    @Test
    fun neplatneCisloBlokujeTlacitkoAZmenaDuvoduFormatPrepocita() = testVm {
        val s = sestav()
        s.vm.zmenVstup("100")
        s.vm.zmenCislo("123")
        assertTrue(s.vm.uiState.value.lzeVratit) // JINE_ZARIZENI: „123“ je platné
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        assertTrue(s.vm.uiState.value.chybaCisla) // 10 číslic
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.zmenCislo("2610000123")
        assertTrue(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun cisloSeOrizneAPrazdneJeNull() = testVm {
        val s = sestav()
        s.vm.zmenVstup("100")
        s.vm.zmenCislo("   ")
        s.vm.vratit()
        assertNull(s.vm.uiState.value.dialog?.cislo)
        s.vm.zavriDialog()
        s.vm.zmenCislo("  A-12  ")
        s.vm.vratit()
        s.vm.potvrd()
        val ocekavano = VratkaVolani(Halere(10_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "A-12")
        assertEquals(ocekavano, s.jadro.prodej.vratkaVolani.single())
    }

    // --- měkký limit ---

    @Test
    fun podLimitemBeznePotvrzeniNadLimitemDialogBezDokladu() = testVm {
        val s = sestav()
        s.vm.zmenVstup("1000") // přesně limit = ještě pod („nad“ je přísně větší)
        s.vm.vratit()
        assertFalse(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        s.vm.zavriDialog()
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zmenVstup("1000,01")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        // dialog sám nic nevolá
        assertTrue(s.jadro.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun nastavenyLimitSeRespektuje() = testVm {
        val s = sestav(limit = Halere(50_000))
        s.vm.zmenVstup("501")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        assertEquals(Halere(50_000), s.vm.uiState.value.limit)
        s.vm.zavriDialog()
        s.vm.zmenVstup("500")
        s.vm.vratit()
        assertFalse(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
    }

    @Test
    fun nadLimitemDoplnitCisloZavreDialogAZadaniZustane() = testVm {
        val s = sestav()
        s.vm.zmenVstup("2000")
        s.vm.vratit()
        val d = assertNotNull(s.vm.uiState.value.dialog)
        assertTrue(d.nadLimit)
        assertNull(d.cislo)
        s.vm.doplnitCislo()
        assertNull(s.vm.uiState.value.dialog)
        assertEquals("2000", s.vm.uiState.value.vstup)
        s.vm.zmenCislo("A-77")
        s.vm.vratit()
        assertEquals("A-77", assertNotNull(s.vm.uiState.value.dialog).cislo)
    }

    @Test
    fun limitJeTokZeNastaveniAHodnotaNulaNeboZapornaPadaNaVychozi() = testVm {
        val tok = MutableStateFlow(Halere(50_000))
        val s = sestav(limitTok = tok)
        assertEquals(Halere(50_000), s.vm.uiState.value.limit)
        tok.value = Halere(200_000)
        assertEquals(Halere(200_000), s.vm.uiState.value.limit)
        for (neplatny in listOf(Halere(0), Halere(-100))) {
            tok.value = neplatny
            assertEquals(NastaveniProdeje.VYCHOZI_LIMIT_VRATKY, s.vm.uiState.value.limit)
        }
        // změna limitu za běhu se projeví při dalším „Vrátit“
        tok.value = Halere(10_000)
        s.vm.zmenVstup("101")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
    }

    @Test
    fun behemUkladaniAvNejasnemStavuJeZadaniZamcene() = testVm {
        for (nejasny in listOf(false, true)) {
            val j = FakeJadro()
            if (nejasny) {
                j.prodej.vyjimkaPriVratce = IllegalStateException("x")
            } else {
                j.prodej.branaQr = CompletableDeferred()
            }
            val s = sestav(j)
            s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
            s.vm.zmenCislo("2610000123")
            s.zadejAPotvrd("100")
            assertTrue(s.vm.uiState.value.ukladam || s.vm.uiState.value.nejasny)
            val pred = s.vm.uiState.value
            s.vm.zmenVstup("999")
            s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
            s.vm.zvolDuvod(DuvodBezVazby.JINE_ZARIZENI)
            s.vm.zmenCislo("X")
            s.vm.bezCisla()
            s.vm.vratit()
            val po = s.vm.uiState.value
            assertEquals(pred.vstup, po.vstup)
            assertEquals(pred.zpusob, po.zpusob)
            assertEquals(pred.duvod, po.duvod)
            assertEquals(pred.cislo, po.cislo)
            assertNull(po.dialog)
            // jádro dostalo přesně potvrzený příkaz (volání se zapíše až po uvolnění brány)
            j.prodej.branaQr?.complete(Unit)
            assertEquals(
                VratkaVolani(Halere(10_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123"),
                j.prodej.vratkaVolani.single(),
            )
        }
    }

    @Test
    fun potvrdPosilaHodnotyZDialoguAPoNavratuZadaniOdemcene() = testVm {
        val s = sestav()
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.vm.zmenCislo(" 2610000123 ")
        s.vm.zmenVstup("12,34")
        s.vm.vratit()
        val d = assertNotNull(s.vm.uiState.value.dialog)
        s.vm.potvrd()
        assertEquals(
            VratkaVolani(d.castka, d.zpusob, d.duvod, d.cislo),
            s.jadro.prodej.vratkaVolani.single(),
        )
        assertEquals(
            VratkaVolani(Halere(1_234), ZpusobVraceni.PREVOD, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123"),
            s.jadro.prodej.vratkaVolani.single(),
        )
    }

    @Test
    fun doplnitCisloDaFokusPoliAPriznakJeJednorazovy() = testVm {
        val s = sestav()
        s.vm.zmenVstup("2000")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        s.vm.doplnitCislo()
        assertNull(s.vm.uiState.value.dialog)
        assertTrue(s.vm.uiState.value.fokusCisla)
        s.vm.fokusVyrizen()
        assertFalse(s.vm.uiState.value.fokusCisla)
    }

    @Test
    fun dvojiTukPotvrdPresZahajRelaceZDruheObrazovky() = testVm {
        // druhá instance obrazovky (jiný ViewModel nad stejnou relací) nemůže spustit vratku, dokud první běží
        val j = FakeJadro()
        j.prodej.branaQr = CompletableDeferred()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val a = sestav(j, relace)
        val b = sestav(j, relace)
        a.vm.zmenVstup("100")
        a.vm.vratit()
        b.vm.zmenVstup("100")
        b.vm.vratit()
        a.vm.potvrd()
        // `b` převzal běžící vratku (zamčené zadání), dialog už dávno držel zmrazený příkaz: druhé volání je Obsazeno
        b.vm.potvrd()
        assertEquals(ChybaStorna.OBSAZENO, b.vm.uiState.value.chyba)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    // --- operace ---

    @Test
    fun uspechPosleUdalostSDuvodemAPredaJadru() = testVm {
        val s = sestav()
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.vm.zmenCislo("2610000123")
        s.zadejAPotvrd("100")
        assertEquals(
            VratkaVolani(Halere(10_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123"),
            s.jadro.prodej.vratkaVolani.single(),
        )
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(10, DuvodBezVazby.PRODEJ_NEDOSTUPNY)), s.udalosti)
    }

    @Test
    fun dvojiTukJeJednoVolani() = testVm {
        val j = FakeJadro()
        j.prodej.branaQr = CompletableDeferred()
        val s = sestav(j)
        s.vm.zmenVstup("100")
        s.vm.vratit()
        s.vm.potvrd()
        s.vm.potvrd()
        assertTrue(s.vm.uiState.value.ukladam)
        assertFalse(s.vm.uiState.value.lzeVratit)
        j.prodej.branaQr!!.complete(Unit)
        s.vm.potvrd()
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    @Test
    fun poChybeSeVratkaDohledaPresPosledniTrzbu() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        s.jadro.prodej.posledniPoVratce = ProdejVysledek.Ok(hotovoStorno(21, 10_000))
        s.zadejAPotvrd("100")
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(21, DuvodBezVazby.JINE_ZARIZENI)), s.udalosti)
        assertNull(s.vm.uiState.value.chyba)
    }

    @Test
    fun poDbNedostupnaSeVratkaTakeDohleda() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        s.jadro.prodej.posledniPoVratce = ProdejVysledek.Ok(hotovoStorno(22, 10_000))
        s.zadejAPotvrd("100")
        assertEquals(1, s.udalosti.size)
    }

    @Test
    fun dohledaniZamitneJinouCastkuNeboNeniNic() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        s.jadro.prodej.posledniPoVratce = ProdejVysledek.Ok(hotovoStorno(23, 5_000))
        s.zadejAPotvrd("100")
        assertTrue(s.udalosti.isEmpty())
        assertEquals(ChybaStorna.CHYBA, s.vm.uiState.value.chyba)
    }

    @Test
    fun nejasnaVratkaMaOverZnovuKteryVysledekPrevezme() = testVm {
        val s = sestav()
        s.jadro.prodej.vyjimkaPriVratce = IllegalStateException("x")
        s.zadejAPotvrd("100")
        assertTrue(s.vm.uiState.value.nejasny)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(24, 10_000))
        s.vm.overZnovu()
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(24, DuvodBezVazby.JINE_ZARIZENI)), s.udalosti)
    }

    // --- výsledky ---

    @Test
    fun prodejVPokladneSTrzbouNabidneDetailTeTrzby() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, TrzbaId(77))
        s.vm.zmenCislo("2610000123")
        s.zadejAPotvrd("100")
        assertEquals(VyjimkaVratky.PRODEJ_V_POKLADNE, s.vm.uiState.value.vyjimka)
        assertEquals(77L, s.vm.uiState.value.prodejKDetailu)
        s.vm.zavriHlasku()
        assertNull(s.vm.uiState.value.prodejKDetailu)
    }

    @Test
    fun prodejVPokladneBezTrzbyNemaDetail() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE)
        s.vm.zmenCislo("2610000123")
        s.zadejAPotvrd("100")
        assertNull(s.vm.uiState.value.prodejKDetailu)
    }

    @Test
    fun prodejVPokladneNabidneHistoriiAVratkuNeopakuje() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE)
        s.vm.zmenCislo("2610000123")
        s.zadejAPotvrd("100")
        assertEquals(VyjimkaVratky.PRODEJ_V_POKLADNE, s.vm.uiState.value.vyjimka)
        assertNull(s.vm.uiState.value.chyba)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertTrue(s.udalosti.isEmpty())
    }

    @Test
    fun prusvihZEmulatoruVlastniProdejKazdyStornoNelzeUkazeVysledekNahore() = testVm {
        // emulátor: vratka 10 Kč hotově, PRODEJ_NEDOSTUPNY, číslo vlastního prodeje → core vrací
        // `StornoNelze(PRODEJ_V_POKLADNE)` (ověřeno v `ProdejServiceImpl.kontrolaBezVazby`: `cisloVTetoDb.prodej`).
        // Dřív se karta kreslila pod polem čísla na konci posuvného formuláře, tedy mimo obrazovku; teď je výsledek
        // v `VratkaUiState.maVysledek` (UI ho staví nahoru a formulář k němu odroluje).
        for (duvod in DuvodStorna.entries) {
            val s = sestav()
            s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(duvod)
            s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
            s.vm.zmenCislo("2600000030")
            s.zadejAPotvrd("10")
            assertEquals(
                VratkaVolani(Halere(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2600000030"),
                s.jadro.prodej.vratkaVolani.single(),
            )
            val st = s.vm.uiState.value
            assertTrue(st.maVysledek, duvod.name)
            assertTrue(st.vyjimka != null || st.chyba != null, duvod.name)
        }
    }

    @Test
    fun nezmenenaHodnotaPoleVysledekNesmaze() = testVm {
        // textové pole po zavření dialogu hlásí stejnou hodnotu znovu: výsledek (karta) z obrazovky nesmí zmizet
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE)
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.vm.zmenCislo("2600000030")
        s.zadejAPotvrd("10")
        assertEquals(VyjimkaVratky.PRODEJ_V_POKLADNE, s.vm.uiState.value.vyjimka)
        s.vm.zmenCislo("2600000030")
        s.vm.zmenVstup("10")
        assertEquals(VyjimkaVratky.PRODEJ_V_POKLADNE, s.vm.uiState.value.vyjimka)
        // skutečná změna hodnoty výsledek zruší
        s.vm.zmenCislo("2600000031")
        assertNull(s.vm.uiState.value.vyjimka)
    }

    @Test
    fun cisloTetoPokladnyNabidneVratkuBezCisla() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
        s.vm.zmenCislo("A-1")
        s.zadejAPotvrd("100")
        assertEquals(VyjimkaVratky.CISLO_TETO_POKLADNY, s.vm.uiState.value.vyjimka)
        // nabídka, ne automatika: číslo zůstalo, dokud obsluha nezvolí „Vratka bez čísla“
        assertEquals("A-1", s.vm.uiState.value.cislo)
        assertEquals(1, s.jadro.prodej.vratkaVolani.size)
        s.vm.bezCisla()
        assertEquals("", s.vm.uiState.value.cislo)
        assertNull(s.vm.uiState.value.vyjimka)
    }

    @Test
    fun puvodniCisloOdmitnutoCoreJeChybaUPoleAZmenaCislaJiZrusi() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        s.vm.zmenCislo("2610000999")
        s.zadejAPotvrd("100")
        assertEquals(VyjimkaVratky.CISLO_ODMITNUTO, s.vm.uiState.value.vyjimka)
        assertTrue(s.vm.uiState.value.chybaCisla)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.zmenCislo("")
        assertFalse(s.vm.uiState.value.chybaCisla)
        assertTrue(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun poPrevysujeZbytekSeVratkaBezCislaNenabizi() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        s.zadejAPotvrd("100")
        assertNull(s.vm.uiState.value.vyjimka)
        // obecná hláška (chyba programu, `vratkaBezVazby` ho nevrací), žádná nabídka vratky bez čísla
        assertEquals(ChybaStorna.CHYBA_PROGRAMU, s.vm.uiState.value.chyba)
    }

    @Test
    fun ostatniVysledkyMajiHlasku() = testVm {
        val ocekavano = listOf(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah) to ChybaStorna.CASTKA_MIMO_ROZSAH,
            ProdejVysledek.NeplatnaData to ChybaStorna.NEPLATNA_DATA,
            ProdejVysledek.RestartRady to ChybaStorna.RESTART_RADY,
            ProdejVysledek.RadaVycerpana to ChybaStorna.RADA_VYCERPANA,
            ProdejVysledek.Nenakonfigurovano to ChybaStorna.NENAKONFIGUROVANO,
            ProdejVysledek.JenOvereni to ChybaStorna.JEN_OVERENI,
            ProdejVysledek.ProstrediNepovoleno to ChybaStorna.PROSTREDI_NEPOVOLENO,
            ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) to ChybaStorna.DB_NEDOSTUPNA,
            ProdejVysledek.Chyba("X") to ChybaStorna.CHYBA,
            ProdejVysledek.Chyba("X", plneUloziste = true) to ChybaStorna.PLNE_ULOZISTE,
        )
        assertEquals(Res.string.vratka_err_storage_full, textChybyVratky(ChybaStorna.PLNE_ULOZISTE)) // ne větev else
        for ((v, chyba) in ocekavano) {
            val s = sestav()
            s.jadro.prodej.vratkaVysledek = v
            s.zadejAPotvrd("100")
            assertEquals(chyba, s.vm.uiState.value.chyba, v.toString())
            assertNull(s.vm.uiState.value.vyjimka)
        }
    }

    /** Převod se posílá před potvrzením: text varuje před druhým odesláním. */
    @Test
    fun plneUlozisteUPrevoduVarujePredDruhymOdeslanim() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Chyba("X", plneUloziste = true)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.zadejAPotvrd("100")
        assertEquals(ChybaStorna.PLNE_ULOZISTE_PREVOD, s.vm.uiState.value.chyba)
        assertEquals(
            Res.string.vratka_err_storage_full_transfer,
            textChybyVratky(ChybaStorna.PLNE_ULOZISTE_PREVOD),
        )
    }

    @Test
    fun neverohodnyCasUkazeKartuCasuAVratkaSeNezopakuje() = testVm {
        val s = sestav()
        s.jadro.prodej.blokaceCasu = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_CASEM_FS, null)
        s.zadejAPotvrd("100")
        assertEquals(ChybaStorna.CAS, s.vm.uiState.value.chyba)
        assertNotNull(s.vm.uiState.value.cas.karta)
        assertEquals(1, s.jadro.prodej.vratkaVolani.size)
    }

    // --- automat operací ---

    @Test
    fun jinaOperaceBeziVratkaSeNeprovedeAHlasiObsazeno() = testVm {
        val j = FakeJadro()
        j.prodej.branaQr = CompletableDeferred()
        val s = sestav(j)
        launch { s.relace.rezervujQr(listOf(polozka()), Halere(10_000), ParametryQr(null, null, true)) }
        assertEquals(StavProdeje.Probiha(TypOperace.QR_REZERVACE), s.relace.stav.value)
        s.zadejAPotvrd("100")
        assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
        j.prodej.branaQr!!.complete(Unit)
    }

    @Test
    fun cizieUlozenaVratkaUkazeKartuAOtevrePotvrzeniBezDuvodu() = testVm {
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        relace.vratkaBezVazby(Halere(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, null)
        assertIs<StavProdeje.Hotovo>(relace.stav.value)
        val s = sestav(j, relace)
        assertEquals(10L, s.vm.uiState.value.ulozeno)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.otevriUlozene()
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(10, null)), s.udalosti)
        assertNull(s.vm.uiState.value.ulozeno)
    }

    @Test
    fun cizieNejasnaVratkaMaFunkcniOverZnovu() = testVm {
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        relace.vratkaBezVazby(Halere(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, null)
        val s = sestav(j, relace)
        assertTrue(s.vm.uiState.value.nejasny)
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(31, 1_000))
        s.vm.overZnovu()
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(31, null)), s.udalosti)
    }

    @Test
    fun stornoObrazovkaVratkuNeprevezmeAVratkaNeprevezmeStorno() = testVm {
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        j.prodej.branaQr = CompletableDeferred()
        relace.vratkaBezVazby(Halere(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, null)
        val storno = StornoViewModel(5, FakeZdroj(j), relace, SestaveniInfo(overeneProTest(true)))
        assertFalse(storno.uiState.value.ukladam)
        assertNull(storno.uiState.value.ulozeno)
        j.prodej.branaQr!!.complete(Unit)
        assertNull(storno.uiState.value.ulozeno)
        // a naopak: běžící storno obrazovka vratky nepřevezme
        relace.novy()
        j.prodej.branaQr = CompletableDeferred()
        relace.storno(TrzbaId(5), Halere(1_000), ZpusobVraceni.HOTOVE)
        val s = sestav(j, relace)
        assertFalse(s.vm.uiState.value.ukladam)
        j.prodej.branaQr!!.complete(Unit)
        assertNull(s.vm.uiState.value.ulozeno)
    }

    // --- log ---

    @Test
    fun logObsahujeJenIdAVysledekBezCastekACisla() = testVm {
        val s = sestav()
        s.vm.zmenCislo("TAJNE-4711")
        s.zadejAPotvrd("1234")
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
        s.relace.novy()
        s.vm.zmenVstup("5678")
        s.vm.vratit()
        s.vm.potvrd()
        assertTrue(s.log.isNotEmpty())
        assertTrue(s.log.none { it.contains("1234") || it.contains("5678") || it.contains("4711") })
    }
}
