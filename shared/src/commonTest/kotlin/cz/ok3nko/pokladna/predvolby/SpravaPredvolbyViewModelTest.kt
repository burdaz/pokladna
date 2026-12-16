package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePredvolby
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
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
    fun cenaPrijmaJenCisliceBezUvodnichNul() = testVm {
        val (vm, _) = sestav()
        vm.pridat()
        vm.zmenCenu("0a1 2,5")
        assertEquals("125", vm.uiState.value.editor?.cenaKc)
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
    fun bezOtevrenehoJadraJeDbNedostupna() = testVm {
        val vm = SpravaPredvolbyViewModel(FakeZdroj(StavJadra.Neotevreno))
        assertEquals(NacteniPredvoleb.CHYBA, vm.uiState.value.nacteni)
        assertEquals(ChybaPredvoleb.DB_NEDOSTUPNA, vm.uiState.value.chyba)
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
