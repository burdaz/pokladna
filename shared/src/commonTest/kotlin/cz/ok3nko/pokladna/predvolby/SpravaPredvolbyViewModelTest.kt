package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePredvolby
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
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

class SpravaPredvolbyViewModelTest {
    private val med = PredvolbaRadek(1, "Med", Halere(18_000), true)
    private val propolis = PredvolbaRadek(2, "Propolis", Halere(25_000), true)
    private val svicka = PredvolbaRadek(3, "Svíčka", Halere(9_000), true)
    private val stara = PredvolbaRadek(4, "Stará", Halere(1_000), false)

    private fun sestav(vararg r: PredvolbaRadek): Pair<SpravaPredvolbyViewModel, FakePredvolby> {
        val p = FakePredvolby(*r)
        return SpravaPredvolbyViewModel(FakeZdroj(FakeJadro(predvolby = p))) to p
    }

    private fun SpravaPredvolbyViewModel.nazvy() = uiState.value.aktivni.map { it.nazev }

    @Test
    fun nacteAktivniAArchivovaneOddelene() = testVm {
        val (vm, _) = sestav(med, propolis, stara)
        val s = vm.uiState.value
        assertEquals(NacteniPredvoleb.HOTOVO, s.nacteni)
        assertEquals(listOf("Med", "Propolis"), vm.nazvy())
        assertEquals(listOf("Stará"), s.archivovane.map { it.nazev })
    }

    @Test
    fun prazdnySeznamJeHotovoBezChyby() = testVm {
        val (vm, _) = sestav()
        val s = vm.uiState.value
        assertEquals(NacteniPredvoleb.HOTOVO, s.nacteni)
        assertTrue(s.aktivni.isEmpty())
        assertNull(s.chyba)
    }

    @Test
    fun pridaniUlozeniPredvolbuNaKonec() = testVm {
        val (vm, _) = sestav(med)
        vm.pridat()
        vm.zmenNazev("Čaj")
        vm.zmenCenu("80")
        vm.ulozit()
        assertNull(vm.uiState.value.editor)
        assertEquals(listOf("Med", "Čaj"), vm.nazvy())
        assertEquals(Halere(8_000), vm.uiState.value.aktivni.last().cena)
    }

    @Test
    fun cenaSJinymZnakemNezCisliciSeOdmitneANeulozi() = testVm {
        val znaky = listOf("12,50", "12.50", "12,", "12 Kč", "1 200", " 12", "-12", "+12", "1e3", "٣")
        val mimoRozsah = listOf("0", "000", "", "10000000")
        for (vstup in znaky + mimoRozsah) {
            val (vm, _) = sestav(med)
            vm.pridat()
            vm.zmenNazev("Čaj")
            vm.zmenCenu(vstup)
            vm.ulozit()
            val e = assertNotNull(vm.uiState.value.editor, vstup)
            assertTrue(e.chybaCeny, vstup)
            assertFalse(e.chybaNazvu, vstup)
            assertEquals(vstup, e.cenaKc)
            assertEquals(listOf("Med"), vm.nazvy(), vstup)
        }
    }

    @Test
    fun vadnaCenaPriUpraveNechaPuvodniAPoOpraveSeUlozi() = testVm {
        val (vm, _) = sestav(med)
        vm.upravit(med)
        vm.zmenCenu("12,50")
        vm.ulozit()
        assertTrue(assertNotNull(vm.uiState.value.editor).chybaCeny)
        assertEquals(med.cena, vm.uiState.value.aktivni.single().cena)
        vm.zmenCenu("12")
        assertFalse(assertNotNull(vm.uiState.value.editor).chybaCeny)
        vm.ulozit()
        assertNull(vm.uiState.value.editor)
        assertEquals(Halere(1_200), vm.uiState.value.aktivni.single().cena)
    }

    @Test
    fun cenaZCislicSeUloziVCelychKorunach() = testVm {
        val ceny = listOf("1" to 100L, "0080" to 8_000L, "000000012" to 1_200L, "9999999" to 999_999_900L)
        for ((vstup, cena) in ceny) {
            val (vm, _) = sestav()
            vm.pridat()
            vm.zmenNazev("Čaj")
            vm.zmenCenu(vstup)
            vm.ulozit()
            assertEquals(Halere(cena), vm.uiState.value.aktivni.single().cena, vstup)
        }
    }

    @Test
    fun upravaPredvyplniAUlozi() = testVm {
        val (vm, _) = sestav(med)
        vm.upravit(med)
        assertEquals("180", vm.uiState.value.editor?.cenaKc)
        vm.zmenNazev("Med lipový")
        vm.zmenCenu("200")
        vm.ulozit()
        assertNull(vm.uiState.value.editor)
        assertEquals("Med lipový", vm.uiState.value.aktivni.single().nazev)
        assertEquals(Halere(20_000), vm.uiState.value.aktivni.single().cena)
    }

    @Test
    fun neplatnyVstupOznaciPoleAEditorZustane() = testVm {
        val (vm, p) = sestav()
        vm.pridat()
        vm.ulozit()
        val e = assertNotNull(vm.uiState.value.editor)
        assertTrue(e.chybaNazvu)
        assertTrue(e.chybaCeny)
        assertNull(e.chyba)
        assertTrue(vm.uiState.value.aktivni.isEmpty())
        // oprava jednoho pole smaže jen jeho chybu
        vm.zmenNazev("Med")
        assertFalse(assertNotNull(vm.uiState.value.editor).chybaNazvu)
        assertTrue(assertNotNull(vm.uiState.value.editor).chybaCeny)
        assertEquals(0, p.volaniSerad.size)
    }

    @Test
    fun jenNazevNeplatnyOznaciJenNazev() = testVm {
        val (vm, _) = sestav()
        vm.pridat()
        vm.zmenCenu("10")
        vm.ulozit()
        val e = assertNotNull(vm.uiState.value.editor)
        assertTrue(e.chybaNazvu)
        assertFalse(e.chybaCeny)
    }

    @Test
    fun dbNedostupnaPriUlozeniZustaneVEditoruSChybou() = testVm {
        val (vm, p) = sestav()
        vm.pridat()
        vm.zmenNazev("Med")
        vm.zmenCenu("10")
        p.vynucenyVysledek = PredvolbyVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        vm.ulozit()
        assertEquals(ChybaPredvoleb.DB_NEDOSTUPNA, vm.uiState.value.editor?.chyba)
        assertFalse(vm.uiState.value.bezi)
    }

    @Test
    fun dbNedostupnaPriNacteniUkazeChybuAZkusitZnovuJiOdstrani() = testVm {
        val p = FakePredvolby(med)
        p.vynucenyVysledek = PredvolbyVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        val vm = SpravaPredvolbyViewModel(FakeZdroj(FakeJadro(predvolby = p)))
        assertEquals(NacteniPredvoleb.CHYBA, vm.uiState.value.nacteni)
        assertEquals(ChybaPredvoleb.DB_NEDOSTUPNA, vm.uiState.value.chyba)
        p.vynucenyVysledek = null
        vm.nacti()
        assertEquals(NacteniPredvoleb.HOTOVO, vm.uiState.value.nacteni)
        assertNull(vm.uiState.value.chyba)
        assertEquals(listOf("Med"), vm.nazvy())
    }

    @Test
    fun chybaPriNacteniJeChybaNeprazdnySeznam() = testVm {
        val p = FakePredvolby()
        p.vynucenyVysledek = PredvolbyVysledek.Chyba("X")
        val vm = SpravaPredvolbyViewModel(FakeZdroj(FakeJadro(predvolby = p)))
        assertEquals(NacteniPredvoleb.CHYBA, vm.uiState.value.nacteni)
        assertEquals(ChybaPredvoleb.CHYBA, vm.uiState.value.chyba)
    }

    @Test
    fun doOtevreniJadraSeCekaAPakSeNacte() = testVm {
        val zdroj = FakeZdroj(StavJadra.Neotevreno)
        val vm = SpravaPredvolbyViewModel(zdroj)
        assertEquals(NacteniPredvoleb.NACITA, vm.uiState.value.nacteni)
        assertNull(vm.uiState.value.chyba)
        zdroj.stavFlow.value = StavJadra.Otevira
        assertEquals(NacteniPredvoleb.NACITA, vm.uiState.value.nacteni)
        zdroj.stavFlow.value = StavJadra.Otevreno(FakeJadro(predvolby = FakePredvolby(med)))
        assertEquals(NacteniPredvoleb.HOTOVO, vm.uiState.value.nacteni)
        assertEquals(listOf("Med"), vm.nazvy())
    }

    @Test
    fun selhaniOtevreniJadraJeDbNedostupna() = testVm {
        val vm = SpravaPredvolbyViewModel(FakeZdroj(StavJadra.Chyba(OtevreniVysledek.ChybaIo(1))))
        assertEquals(NacteniPredvoleb.CHYBA, vm.uiState.value.nacteni)
        assertEquals(ChybaPredvoleb.DB_NEDOSTUPNA, vm.uiState.value.chyba)
    }

    @Test
    fun cenaSHalerisePriUpraveNeusekneAUlozisePuvodni() = testVm {
        val sHaleri = PredvolbaRadek(1, "Med", Halere(18_050), true)
        val (vm, _) = sestav(sHaleri)
        vm.upravit(sHaleri)
        assertTrue(assertNotNull(vm.uiState.value.editor).cenaZamcena)
        vm.zmenCenu("5")
        vm.zmenNazev("Med lipový")
        vm.ulozit()
        val ulozena = vm.uiState.value.aktivni.single()
        assertEquals("Med lipový", ulozena.nazev)
        assertEquals(Halere(18_050), ulozena.cena)
    }

    @Test
    fun cenaVCelychKcNeniZamcena() = testVm {
        val (vm, _) = sestav(med)
        vm.upravit(med)
        assertFalse(assertNotNull(vm.uiState.value.editor).cenaZamcena)
    }

    @Test
    fun upravaPredvolbyCoMezitimZmizelaZavreEditorAUkazeChybuVSeznamu() = testVm {
        val (vm, _) = sestav()
        vm.upravit(med)
        vm.zmenCenu("200")
        vm.ulozit()
        assertNull(vm.uiState.value.editor)
        assertEquals(ChybaPredvoleb.NEEXISTUJE, vm.uiState.value.chyba)
        assertFalse(vm.uiState.value.bezi)
    }

    @Test
    fun nadLimitAktivnichPredvolebJePrilisMnoho() = testVm {
        val plno = (1L..200L).map { PredvolbaRadek(it, "P$it", Halere(100), true) }
        val (vm, _) = sestav(*plno.toTypedArray())
        vm.pridat()
        vm.zmenNazev("Další")
        vm.zmenCenu("1")
        vm.ulozit()
        assertEquals(ChybaPredvoleb.PRILIS_MNOHO, vm.uiState.value.editor?.chyba)
    }

    // --- souběh: fake suspenduje, dispatcher není Unconfined ---

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun souBeh(blok: suspend TestScope.() -> Unit) {
        val d = StandardTestDispatcher()
        Dispatchers.setMain(d)
        try {
            runTest(d) { blok() }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun druheTuknutiNaSipkuPocasZapisuSeIgnorujeAPotomPocitaZAktualnihoPoradi() = souBeh {
        val (vm, p) = sestav(med, propolis, svicka)
        advanceUntilIdle()
        val brana = CompletableDeferred<Unit>()
        p.branaSerad = brana
        vm.posunDolu(med)
        runCurrent()
        assertTrue(vm.uiState.value.bezi)
        // zastaralé pořadí [med, propolis, svicka]: bez ochrany by vzniklo [1, 3, 2] s ignorovaným prvním posunem
        vm.posunDolu(propolis)
        runCurrent()
        assertEquals(listOf(listOf(2L, 1L, 3L)), p.volaniSerad)
        brana.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.bezi)
        assertEquals(listOf("Propolis", "Med", "Svíčka"), vm.nazvy())
        p.branaSerad = null
        vm.posunDolu(med)
        advanceUntilIdle()
        assertEquals(listOf(listOf(2L, 1L, 3L), listOf(2L, 3L, 1L)), p.volaniSerad)
        assertEquals(listOf("Propolis", "Svíčka", "Med"), vm.nazvy())
    }

    @Test
    fun bezUvolniAzPoZnovunacteniSeznamu() = souBeh {
        val (vm, p) = sestav(med, propolis)
        advanceUntilIdle()
        val cteni = CompletableDeferred<Unit>()
        p.branaCteni = cteni
        vm.posunDolu(med)
        runCurrent()
        // serad už doběhl, seznam se ještě čte: další posun se musí ignorovat
        assertEquals(1, p.volaniSerad.size)
        assertTrue(vm.uiState.value.bezi)
        vm.posunNahoru(med)
        runCurrent()
        assertEquals(1, p.volaniSerad.size)
        cteni.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.bezi)
        assertEquals(listOf("Propolis", "Med"), vm.nazvy())
    }

    @Test
    fun zavrenyEditorSeZChybyUlozeniZnovuNeotevre() = souBeh {
        val (vm, p) = sestav()
        advanceUntilIdle()
        vm.pridat()
        vm.zmenNazev("Med")
        vm.zmenCenu("10")
        val brana = CompletableDeferred<Unit>()
        p.branaZapis = brana
        vm.ulozit()
        runCurrent()
        vm.zavritEditor()
        p.vynucenyVysledek = PredvolbyVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        brana.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.editor)
        assertFalse(vm.uiState.value.bezi)
    }

    @Test
    fun potvrzeniArchivacePocasZapisuNesmazeDialog() = souBeh {
        val (vm, p) = sestav(med, propolis)
        advanceUntilIdle()
        val brana = CompletableDeferred<Unit>()
        p.branaSerad = brana
        vm.posunDolu(med)
        runCurrent()
        vm.pozadatArchivaci(propolis)
        vm.potvrditArchivaci()
        assertEquals(propolis, vm.uiState.value.kArchivaci)
        brana.complete(Unit)
        advanceUntilIdle()
        vm.potvrditArchivaci()
        advanceUntilIdle()
        assertNull(vm.uiState.value.kArchivaci)
        assertEquals(listOf("Propolis"), vm.uiState.value.archivovane.map { it.nazev })
    }

    @Test
    fun archivaceVyzadujePotvrzeni() = testVm {
        val (vm, _) = sestav(med, propolis)
        vm.pozadatArchivaci(med)
        assertEquals(med, vm.uiState.value.kArchivaci)
        assertEquals(listOf("Med", "Propolis"), vm.nazvy())
        vm.zrusitArchivaci()
        assertNull(vm.uiState.value.kArchivaci)
        assertEquals(listOf("Med", "Propolis"), vm.nazvy())
        vm.pozadatArchivaci(med)
        vm.potvrditArchivaci()
        assertNull(vm.uiState.value.kArchivaci)
        assertEquals(listOf("Propolis"), vm.nazvy())
        assertEquals(listOf("Med"), vm.uiState.value.archivovane.map { it.nazev })
    }

    @Test
    fun obnoveniVratiPredvolbuNaKonecAktivnich() = testVm {
        val (vm, _) = sestav(med, propolis, stara)
        vm.obnov(stara)
        assertEquals(listOf("Med", "Propolis", "Stará"), vm.nazvy())
        assertTrue(vm.uiState.value.archivovane.isEmpty())
    }

    @Test
    fun obnoveniNadLimitUkazeChybu() = testVm {
        val (vm, p) = sestav(med, stara)
        p.vynucenyVysledek = PredvolbyVysledek.PrilisMnoho
        vm.obnov(stara)
        assertEquals(ChybaPredvoleb.PRILIS_MNOHO, vm.uiState.value.chyba)
    }

    @Test
    fun posunDoluPosleSpravnePoradi() = testVm {
        val (vm, p) = sestav(med, propolis, svicka)
        vm.posunDolu(med)
        assertEquals(listOf(listOf(2L, 1L, 3L)), p.volaniSerad)
        assertEquals(listOf("Propolis", "Med", "Svíčka"), vm.nazvy())
    }

    @Test
    fun posunNahoruPosleSpravnePoradi() = testVm {
        val (vm, p) = sestav(med, propolis, svicka)
        vm.posunNahoru(svicka)
        assertEquals(listOf(listOf(1L, 3L, 2L)), p.volaniSerad)
        assertEquals(listOf("Med", "Svíčka", "Propolis"), vm.nazvy())
    }

    @Test
    fun poslediNelzePosunoutDoluAPrvniNahoru() = testVm {
        val (vm, p) = sestav(med, propolis)
        vm.posunNahoru(med)
        vm.posunDolu(propolis)
        assertTrue(p.volaniSerad.isEmpty())
        assertEquals(listOf("Med", "Propolis"), vm.nazvy())
    }

    @Test
    fun selhaniSeraditNechaSkutecnyStavAUkazeChybu() = testVm {
        val (vm, p) = sestav(med, propolis)
        p.vynucenyVysledek = PredvolbyVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        vm.posunDolu(med)
        // `vsechny` je při vynuceném výsledku také chyba → karta chyby; po opravě „Zkusit znovu“ ukáže původní pořadí
        assertEquals(ChybaPredvoleb.DB_NEDOSTUPNA, vm.uiState.value.chyba)
        p.vynucenyVysledek = null
        vm.nacti()
        assertEquals(listOf("Med", "Propolis"), vm.nazvy())
        assertNull(vm.uiState.value.chyba)
    }

    @Test
    fun archivovaneSeRozbalujiPrepinacem() = testVm {
        val (vm, _) = sestav(med, stara)
        assertFalse(vm.uiState.value.archivovaneRozbaleno)
        vm.prepnoutArchivovane()
        assertTrue(vm.uiState.value.archivovaneRozbaleno)
        vm.prepnoutArchivovane()
        assertFalse(vm.uiState.value.archivovaneRozbaleno)
    }

    @Test
    fun zavreniEditoruZahodiRozpracovanyVstup() = testVm {
        val (vm, _) = sestav()
        vm.pridat()
        vm.zmenNazev("Med")
        vm.zavritEditor()
        assertNull(vm.uiState.value.editor)
    }
}
