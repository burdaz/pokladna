package cz.ok3nko.pokladna.prodej

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ProdejViewModelTest {
    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    private class Sestava(val vm: ProdejViewModel, val relace: ProdejRelace, val jadro: FakeJadro)

    private fun TestScope.sestav(j: FakeJadro = FakeJadro(), pomucka: Boolean = false): Sestava {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(med),
            object : NastaveniProdeje {
                override val pomuckaVraceni = pomucka
            },
            vychoziPopisZdroj = { "Zboží" },
        )
        return Sestava(vm, relace, j)
    }

    @Test
    fun selhaniStornaSeVProdejiNezalogujeAleSelhaniProdejeAno() = testVm {
        val log = mutableListOf<String>()
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val vm = ProdejViewModel(FakeZdroj(j), relace, Predvolby(med), object : NastaveniProdeje {}, logger)
        // storno skončí `Selhal`: Prodej ho ani nezaloguje, ani nezobrazí
        j.prodej.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        relace.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
        assertIs<StavProdeje.Selhal>(relace.stav.value)
        assertTrue(log.isEmpty())
        assertEquals(StavProdeje.Volny, vm.uiState.value.stavProdeje)
        // chybu prodeje zalogovat musí (kontrola, že logger jinak funguje)
        relace.novy()
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        vm.pridejPredvolbu(med)
        vm.hotove()
        assertTrue(log.any { it.contains("prodej selhal") })
    }

    @Test
    fun hotoveBezPomuckyProdaJednimTuknutim() = testVm {
        val s = sestav()
        s.vm.pridejPredvolbu(med)
        s.vm.hotove()
        assertEquals(1, s.jadro.prodej.pocetProdeju)
        assertFalse(s.vm.uiState.value.sheetOtevren)
        assertIs<StavProdeje.Hotovo>(s.vm.uiState.value.stavProdeje)
    }

    @Test
    fun hotoveSPomuckouOtevreSheetANeprodava() = testVm {
        val s = sestav(pomucka = true)
        s.vm.pridejPredvolbu(med)
        s.vm.hotove()
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        assertTrue(s.vm.uiState.value.sheetOtevren)
        s.vm.potvrditHotove()
        assertEquals(1, s.jadro.prodej.pocetProdeju)
    }

    @Test
    fun vychoziNastaveniMaPomuckuVypnutou() {
        assertFalse(NastaveniProdejeDocasne().pomuckaVraceni)
    }

    private fun ProdejViewModel.zadej(cislo: String) = cislo.forEach { cislice(it) }

    @Test
    fun cislovnikSklada3Kc() = testVm {
        val s = sestav()
        s.vm.zadej("450")
        assertEquals("450", s.vm.uiState.value.vstup)
        assertEquals(Halere(45_000), s.vm.uiState.value.celkem)
        s.vm.smazPosledni()
        assertEquals("45", s.vm.uiState.value.vstup)
        s.vm.dveNuly()
        assertEquals("4500", s.vm.uiState.value.vstup)
    }

    @Test
    fun uvodniNulyAMaximumCislic() = testVm {
        val s = sestav()
        s.vm.zadej("0007")
        assertEquals("7", s.vm.uiState.value.vstup)
        s.vm.zadej("99999999")
        assertEquals(7, s.vm.uiState.value.vstup.length)
    }

    @Test
    fun predvolbaPridaJednotku() = testVm {
        val s = sestav()
        s.vm.pridejPredvolbu(med)
        s.vm.pridejPredvolbu(med)
        val r = s.vm.uiState.value.kosik.single()
        assertEquals(2, r.mnozstvi)
        assertEquals(Halere(36_000), s.vm.uiState.value.celkem)
        s.vm.odeberJednotku(0)
        assertEquals(1, s.vm.uiState.value.kosik.single().mnozstvi)
    }

    @Test
    fun potvrzeniHotoveSkladaPolozky() = testVm {
        val s = sestav()
        s.vm.pridejPredvolbu(med)
        s.vm.pridejPredvolbu(med)
        s.vm.zadej("50")
        s.vm.otevriHotove()
        s.vm.nastavPrijato(Halere(100_000))
        assertEquals(Halere(100_000 - 41_000), s.vm.uiState.value.vratit)
        s.vm.potvrditHotove()
        assertEquals(1, s.jadro.prodej.pocetProdeju)
        assertIs<StavProdeje.Hotovo>(s.vm.uiState.value.stavProdeje)
    }

    @Test
    fun kosikPrazdnyPoHotovo() = testVm {
        val s = sestav()
        s.vm.pridejPredvolbu(med)
        s.vm.zadej("20")
        s.vm.otevriHotove()
        s.vm.potvrditHotove()
        val st = s.vm.uiState.value
        assertTrue(st.kosik.isEmpty())
        assertEquals("", st.vstup)
        assertFalse(st.sheetOtevren)
        assertNotNull(st.hotovoId)
    }

    @Test
    fun kosikZachovanyPoSelhal() = testVm {
        val s = sestav()
        s.jadro.prodej.prodej = ProdejVysledek.RadaVycerpana
        s.vm.pridejPredvolbu(med)
        s.vm.otevriHotove()
        s.vm.potvrditHotove()
        val st = s.vm.uiState.value
        assertEquals(1, st.kosik.size)
        assertEquals(ChybaProdeje.NELZE_DOKONCIT, st.chyba)
        s.vm.zahodChybu()
        assertEquals(StavProdeje.Volny, s.vm.uiState.value.stavProdeje)
        assertEquals(1, s.vm.uiState.value.kosik.size)
    }

    @Test
    fun prazdnaCastkaHotoveNeotevre() = testVm {
        val s = sestav()
        s.vm.otevriHotove()
        assertFalse(s.vm.uiState.value.sheetOtevren)
    }

    @Test
    fun prijatoMenziNezCenaNelzePotvrdit() = testVm {
        val s = sestav()
        s.vm.zadej("500")
        s.vm.otevriHotove()
        s.vm.nastavPrijato(Halere(10_000))
        assertFalse(s.vm.uiState.value.lzePotvrditHotove)
        s.vm.potvrditHotove()
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.vm.nastavPrijato(null)
        assertTrue(s.vm.uiState.value.lzePotvrditHotove)
    }

    @Test
    fun kartaBlokujeNaplneniACiselnik() = testVm {
        val j = FakeJadro()
        j.casFlow.value = StavCasu(PasmoCasu.KRITICKE, 900, 1, true, true, false, null, emptySet())
        val s = sestav(j)
        assertEquals(KartaProdeje.CAS_BLOKUJE, s.vm.uiState.value.pripravenost?.karta)
        s.vm.zadej("100")
        assertEquals("", s.vm.uiState.value.vstup)
        assertFalse(s.vm.uiState.value.prodejDostupny)
    }

    @Test
    fun chybejiciPokladnaJeOnboardingAChybaCteniNe() = testVm {
        val j = FakeJadro()
        j.cteniPokladny = CtenaPokladna.Zadna
        assertEquals(KartaProdeje.ONBOARDING, sestav(j).vm.uiState.value.pripravenost?.karta)
        val k = FakeJadro()
        k.cteniPokladny = CtenaPokladna.Nedostupna
        assertEquals(null, sestav(k).vm.uiState.value.pripravenost?.karta)
    }

    @Test
    fun dbNedostupnaKarta() = testVm {
        val j = FakeJadro()
        j.zdraviFlow.value = ZdraviDb.POSKOZENA
        assertEquals(KartaProdeje.DB_NEDOSTUPNA, sestav(j).vm.uiState.value.pripravenost?.karta)
    }

    @Test
    fun jadroNeotevrenoPripravenostNull() = testVm {
        val zdroj = FakeZdroj()
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(),
            object : NastaveniProdeje {},
        )
        assertEquals(null, vm.uiState.value.pripravenost)
        assertFalse(vm.uiState.value.prodejDostupny)
    }

    @Test
    fun poslednTrzbaPoRestartu() = testVm {
        val j = FakeJadro()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004"))
        val s = sestav(j)
        assertEquals("2710000004", s.vm.uiState.value.posledni?.poradCis)
    }

    @Test
    fun zavriUpozorneniAPrepocetCasu() = testVm {
        val s = sestav()
        val u = UpozorneniPriOtevreni.PrerusenePokusy(2)
        s.vm.zavriUpozorneni(u)
        assertEquals(listOf<UpozorneniPriOtevreni>(u), s.jadro.potvrzena)
        s.vm.priNavratuDoPopredi()
        assertEquals(1, s.jadro.pocetPrepoctuCasu)
    }

    @Test
    fun zkusZapsatZnackuVolaCoreAPoFalseHlasi() = testVm {
        val s = sestav()
        s.jadro.zarizeni.znackaVysledek = false
        s.vm.zkusZapsatZnacku()
        assertEquals(1, s.jadro.zarizeni.pocetZnacka)
        assertTrue(s.vm.uiState.value.znackaSelhala)
        assertFalse(s.vm.uiState.value.znackaBezi)
        s.jadro.zarizeni.znackaVysledek = true
        s.vm.zkusZapsatZnacku()
        assertFalse(s.vm.uiState.value.znackaSelhala)
    }

    @Test
    fun zkusZapsatZnackuDvojiTukSeZahodi() = testVm {
        val s = sestav()
        val brana = kotlinx.coroutines.CompletableDeferred<Unit>()
        s.jadro.zarizeni.branaZnacka = brana
        s.vm.zkusZapsatZnacku()
        assertTrue(s.vm.uiState.value.znackaBezi)
        s.vm.zkusZapsatZnacku()
        assertEquals(1, s.jadro.zarizeni.pocetZnacka)
        brana.complete(Unit)
        assertFalse(s.vm.uiState.value.znackaBezi)
    }

    @Test
    fun vsechnyVetveVysledkuMajiChybu() {
        val mapovani = mapOf<ProdejVysledek<Any?>, ChybaProdeje>(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI) to ChybaProdeje.ZARIZENI_CEKA,
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_DLOUHODOBE) to ChybaProdeje.TREZOR,
            ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.OVERIT_DATUM, null) to ChybaProdeje.CAS,
            ProdejVysledek.RestartRady to ChybaProdeje.RESTART_RADY,
            ProdejVysledek.ProstrediNepovoleno to ChybaProdeje.PROSTREDI_NEPOVOLENO,
            ProdejVysledek.ZaplacenoPredRestartem to ChybaProdeje.ZAPLACENO_PRED_RESTARTEM,
            ProdejVysledek.Nenakonfigurovano to ChybaProdeje.NENAKONFIGUROVANO,
            ProdejVysledek.NeplatnaData to ChybaProdeje.NELZE_DOKONCIT,
            ProdejVysledek.RadaVycerpana to ChybaProdeje.NELZE_DOKONCIT,
            ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) to ChybaProdeje.DB_NEDOSTUPNA,
            ProdejVysledek.Chyba("X") to ChybaProdeje.CHYBA,
            ProdejVysledek.Chyba("X", plneUloziste = true) to ChybaProdeje.PLNE_ULOZISTE,
            ProdejVysledek.JenOvereni to ChybaProdeje.CHYBA_PROGRAMU,
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.SoucetPolozek) to ChybaProdeje.CHYBA_PROGRAMU,
            ProdejVysledek.RezervaceExistuje("1") to ChybaProdeje.CHYBA_PROGRAMU,
            ProdejVysledek.RezervaceNeplatna to ChybaProdeje.CHYBA_PROGRAMU,
            ProdejVysledek.UzVyrizeno(null) to ChybaProdeje.CHYBA_PROGRAMU,
            ProdejVysledek.NesouladCastky to ChybaProdeje.CHYBA_PROGRAMU,
            ProdejVysledek.StornoNelze(DuvodStorna.NENI_PRODEJ) to ChybaProdeje.CHYBA_PROGRAMU,
        )
        mapovani.forEach { (v, ocekavano) -> assertEquals(ocekavano, v.naChybu(), v.toString()) }
    }
}
