package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePredvolby
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PredvolbyJadroTest {
    private val med = PredvolbaRadek(1, "Med", Halere(18_000), true)

    private val nastaveni = object : NastaveniProdeje {
        override val pomuckaVraceni = false
    }

    private fun TestScope.prodejVm(zdroj: FakeZdroj) = ProdejViewModel(
        zdroj,
        ProdejRelace(zdroj, backgroundScope),
        PredvolbyJadro(zdroj, backgroundScope),
        nastaveni,
        vychoziPopisZdroj = { "Zboží" },
    )

    @Test
    fun beziNeotevrenaEvidenceJeSeznamPrazdnyANenacteny() = testVm {
        val z = PredvolbyJadro(FakeZdroj(StavJadra.Neotevreno), backgroundScope)
        assertEquals(NactenePredvolby.NENACTENO, z.predvolby.value)
    }

    @Test
    fun otevrenaEvidenceNactePredvolbyAPoZmeneSeznamObnovi() = testVm {
        val p = FakePredvolby(med)
        val z = PredvolbyJadro(FakeZdroj(FakeJadro(predvolby = p)), backgroundScope)
        assertTrue(z.predvolby.value.nacteno)
        assertEquals(listOf("Med"), z.predvolby.value.seznam.map { it.nazev })
        p.pridej("Čaj", Halere(8_000))
        assertEquals(listOf("Med", "Čaj"), z.predvolby.value.seznam.map { it.nazev })
        p.archivuj(1)
        assertEquals(listOf("Čaj"), z.predvolby.value.seznam.map { it.nazev })
    }

    @Test
    fun prazdnyOtevrenySeznamJeNactenyAPrazdny() = testVm {
        val z = PredvolbyJadro(FakeZdroj(FakeJadro()), backgroundScope)
        assertEquals(NactenePredvolby(emptyList(), true), z.predvolby.value)
    }

    @Test
    fun selhaniCteniJeNenactenoANeShodiAplikaci() = testVm {
        val p = FakePredvolby(med)
        val z = PredvolbyJadro(FakeZdroj(FakeJadro(predvolby = p)), backgroundScope)
        assertTrue(z.predvolby.value.nacteno)
        p.chybaCteniAktivnich = true
        p.pridej("Čaj", Halere(8_000))
        assertFalse(z.predvolby.value.nacteno)
        assertTrue(z.predvolby.value.seznam.isEmpty())
    }

    @Test
    fun prodejPoZmenePredvolebVidiNovySeznam() = testVm {
        val p = FakePredvolby()
        val zdroj = FakeZdroj(FakeJadro(predvolby = p))
        val vm = prodejVm(zdroj)
        assertTrue(vm.uiState.value.predvolbyNactene)
        assertTrue(vm.uiState.value.predvolby.isEmpty())
        p.pridej("Perník", Halere(4_500))
        assertEquals(listOf("Perník"), vm.uiState.value.predvolby.map { it.nazev })
        p.archivuj(1)
        assertTrue(vm.uiState.value.predvolby.isEmpty())
    }

    @Test
    fun idPredvolbyDojdeAzDoProdeje() = testVm {
        val j = FakeJadro(predvolby = FakePredvolby(med))
        val zdroj = FakeZdroj(j)
        val vm = prodejVm(zdroj)
        vm.pridejPredvolbu(vm.uiState.value.predvolby.single())
        vm.potvrditHotove()
        assertEquals(listOf(PredvolbaId(1)), j.prodej.poslednePolozky.map { it.predvolba })
    }

    @Test
    fun volnaCastkaNemaIdPredvolby() = testVm {
        val j = FakeJadro()
        val zdroj = FakeZdroj(j)
        val vm = prodejVm(zdroj)
        vm.cislice('5')
        vm.potvrditHotove()
        assertEquals(listOf(null), j.prodej.poslednePolozky.map { it.predvolba })
    }

    @Test
    fun zmenenaCenaPredvolbyVKosikuNeslouciSeStarouCenou() = testVm {
        val p = FakePredvolby(med)
        val j = FakeJadro(predvolby = p)
        val zdroj = FakeZdroj(j)
        val vm = prodejVm(zdroj)
        vm.pridejPredvolbu(vm.uiState.value.predvolby.single())
        p.uprav(1, "Med", Halere(20_000))
        vm.pridejPredvolbu(vm.uiState.value.predvolby.single())
        vm.pridejPredvolbu(vm.uiState.value.predvolby.single())
        // stará cena zůstává na svém řádku, nová cena má vlastní řádek (shoda id, ceny i názvu se sloučí)
        val radky = vm.uiState.value.kosik.map { it.mnozstvi to it.cenaKs.hodnota }
        assertEquals(listOf(1 to 18_000L, 2 to 20_000L), radky)
        vm.potvrditHotove()
        assertEquals(listOf(18_000L, 20_000L), j.prodej.poslednePolozky.map { it.cenaJednotkova.hodnota })
    }

    @Test
    fun zmenenyNazevPredvolbyVKosikuNeslouciSeStarymNazvem() = testVm {
        val p = FakePredvolby(med)
        val zdroj = FakeZdroj(FakeJadro(predvolby = p))
        val vm = prodejVm(zdroj)
        vm.pridejPredvolbu(vm.uiState.value.predvolby.single())
        p.uprav(1, "Med lipový", Halere(18_000))
        vm.pridejPredvolbu(vm.uiState.value.predvolby.single())
        assertEquals(listOf("Med", "Med lipový"), vm.uiState.value.kosik.map { it.nazev })
    }
}
