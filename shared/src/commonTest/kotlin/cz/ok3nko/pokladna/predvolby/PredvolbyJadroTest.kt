package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePredvolby
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PredvolbyJadroTest {
    private val med = PredvolbaRadek(1, "Med", Halere(18_000), true)

    @Test
    fun beziNeotevrenaEvidenceJeSeznamPrazdnyANenacteny() = testVm {
        val z = PredvolbyJadro(FakeZdroj(StavJadra.Neotevreno), backgroundScope)
        assertTrue(z.predvolby.value.isEmpty())
        assertFalse(z.nacteno.value)
    }

    @Test
    fun otevrenaEvidenceNactePredvolbyAPoZmeneSeznamObnovi() = testVm {
        val p = FakePredvolby(med)
        val z = PredvolbyJadro(FakeZdroj(FakeJadro(predvolby = p)), backgroundScope)
        assertTrue(z.nacteno.value)
        assertEquals(listOf("Med"), z.predvolby.value.map { it.nazev })
        p.pridej("Čaj", Halere(8_000))
        assertEquals(listOf("Med", "Čaj"), z.predvolby.value.map { it.nazev })
        p.archivuj(1)
        assertEquals(listOf("Čaj"), z.predvolby.value.map { it.nazev })
    }

    @Test
    fun prazdnyOtevrenySeznamJeNactenyAPrazdny() = testVm {
        val z = PredvolbyJadro(FakeZdroj(FakeJadro()), backgroundScope)
        assertTrue(z.nacteno.value)
        assertTrue(z.predvolby.value.isEmpty())
    }

    @Test
    fun prodejPoZmenePredvolebVidiNovySeznam() = testVm {
        val p = FakePredvolby()
        val zdroj = FakeZdroj(FakeJadro(predvolby = p))
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            PredvolbyJadro(zdroj, backgroundScope),
            object : NastaveniProdeje {
                override val vychoziPopis = "Zboží"
                override val pomuckaVraceni = false
            },
        )
        assertTrue(vm.uiState.value.predvolbyNactene)
        assertTrue(vm.uiState.value.predvolby.isEmpty())
        p.pridej("Perník", Halere(4_500))
        assertEquals(listOf("Perník"), vm.uiState.value.predvolby.map { it.nazev })
        p.archivuj(1)
        assertTrue(vm.uiState.value.predvolby.isEmpty())
    }
}
