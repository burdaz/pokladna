@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Opravy po review: varování o odložených DB bez roků, obnova roků po potvrzení sdílení, JEN_OVERENI. */
class ExportViewModelOpravyTest {
    private fun sestav(priprav: FakeJadro.() -> Unit = {}): Pair<ExportViewModel, FakeJadro> {
        val j = FakeJadro()
        j.priprav()
        val zdroj = FakeZdroj(j)
        val vm = ExportViewModel(
            rokVstup = null,
            zdroj = zdroj,
            operace = OperaceExportuCore(zdroj, generovani = Dispatchers.Unconfined),
            soubory = FakeSouboryExportu(),
            aplikace = CoroutineScope(Dispatchers.Unconfined),
            handle = SavedStateHandle(),
            sdilet = {},
            io = Dispatchers.Unconfined,
        )
        return vm to j
    }

    @Test
    fun zadnyRokAOdlozenaDbVarovaniZustane() = testVm {
        val (vm, _) = sestav {
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("a.db", "b.db")))
        }
        val st = vm.uiState.value
        assertTrue(st.karty.isEmpty())
        assertEquals(2, st.odlozeneDb)
    }

    @Test
    fun upozorneniAEvidenceRoku() = testVm {
        val (vm, _) = sestav {
            export.rokyVysledek = ExportVysledek.Ok(listOf(TestovaciTovarny.rokEvidence(rok = 2027, odlozeneDb = 1)))
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("a.db", "b.db", "c.db")))
        }
        assertEquals(3, vm.uiState.value.odlozeneDb)
    }

    @Test
    fun chybaNacteniRokuNesmaziVarovani() = testVm {
        val (vm, _) = sestav {
            export.rokyVysledek = ExportVysledek.Chyba("X")
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("a.db")))
        }
        assertEquals(1, vm.uiState.value.odlozeneDb)
        assertEquals(ChybaNacteniExportu.CHYBA, vm.uiState.value.chyba)
    }

    @Test
    fun jenOvereniZRokyUkazeHlasku() = testVm {
        val (vm, _) = sestav { export.rokyVysledek = ExportVysledek.JenOvereni }
        assertEquals(ChybaNacteniExportu.JEN_OVERENI, vm.uiState.value.chyba)
    }

    @Test
    fun poUspesnemPotvrzeniSdileniSeRokyNactouZnovu() = testVm {
        val (vm, j) = sestav {
            export.rokyVysledek = ExportVysledek.Ok(listOf(TestovaciTovarny.rokEvidence(rok = 2027)))
        }
        vm.uloz(2027, CilAkce.SDILET)
        vm.tok.pokracuj()
        assertIs<StavToku.Hotovo>(vm.tok.stav.value)
        val predPotvrzenim = j.export.volani.count { it == "roky" }

        vm.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, vm.tok.stav.value)
        assertTrue("potvrd:11" in j.export.volani)
        assertEquals(predPotvrzenim + 1, j.export.volani.count { it == "roky" })
    }
}
