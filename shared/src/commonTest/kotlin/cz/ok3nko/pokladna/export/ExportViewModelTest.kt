@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.prehledMazani
import cz.ok3nko.pokladna.jadro.smazanyRok
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExportViewModelTest {
    private class S(val vm: ExportViewModel, val j: FakeJadro, val soubory: FakeSouboryExportu)

    private fun sestav(
        rok: Int? = null,
        zdroj: FakeZdroj? = null,
        log: MutableList<String>? = null,
        priprav: FakeJadro.() -> Unit = {},
    ): S {
        val j = FakeJadro()
        j.priprav()
        val soubory = FakeSouboryExportu()
        val z = zdroj ?: FakeZdroj(j)
        val logger = log?.let { Logger(StaticConfig(logWriterList = listOf(ZachytLogu(it))), "Test") }
        val vm = ExportViewModel(
            rokVstup = rok,
            zdroj = z,
            operace = OperaceExportuCore(z, logger, Dispatchers.Unconfined),
            soubory = soubory,
            aplikace = CoroutineScope(Dispatchers.Unconfined),
            handle = SavedStateHandle(),
            logger = logger,
            sdilet = {},
            io = Dispatchers.Unconfined,
        )
        return S(vm, j, soubory)
    }

    private fun roky(vararg r: RokEvidence) = ExportVysledek.Ok(r.toList())

    private fun e(id: Long, overeno: Long? = null, potvrzeno: Long? = null, zastaraly: Boolean = false): ExportInfo =
        TestovaciTovarny.exportInfo(id = id, overeno = overeno, potvrzeno = potvrzeno, zastaraly = zastaraly)

    @Test
    fun kartySeRadiSestupneAMajiStavy() = testVm {
        val s = sestav {
            export.rokyVysledek = roky(
                TestovaciTovarny.rokEvidence(rok = 2027, exporty = listOf(e(1, overeno = 5))),
                TestovaciTovarny.rokEvidence(rok = 2028, prekazkyUplnosti = setOf(PrekazkaUplnosti.ROK_NEUKONCEN)),
            )
        }
        val st = s.vm.uiState.value
        assertFalse(st.nacita)
        assertEquals(listOf(2028, 2027), st.karty.map { it.rok })
        assertEquals(StavRoku.Probiha, st.karty[0].stav)
        assertIs<StavRoku.Overeno>(st.karty[1].stav)
        assertTrue(st.playground)
        // při otevření obrazovky se jednou uklidí staré kopie
        assertEquals(1, s.soubory.pocetUklid)
    }

    @Test
    fun smazaneRokyAObnovaPoSmazani() = testVm {
        val s = sestav { export.rokyVysledek = roky(TestovaciTovarny.rokEvidence(rok = 2027)) }
        assertTrue(s.vm.uiState.value.smazane.isEmpty())
        s.j.export.rokyVysledek = roky()
        s.j.mazani.smazaneRoky += smazanyRok(2027)
        // návrat z obrazovky mazání (ON_RESUME) volá `obnov`
        s.vm.obnov()
        assertTrue(s.vm.uiState.value.karty.isEmpty())
        assertEquals(listOf(2027), s.vm.uiState.value.smazane.map { it.rok })
    }

    @Test
    fun uvaznutiNejstarsihoRokuProMladsiKarty() = testVm {
        val dva = arrayOf(TestovaciTovarny.rokEvidence(rok = 2027), TestovaciTovarny.rokEvidence(rok = 2028))
        val s = sestav {
            export.rokyVysledek = roky(*dva)
            mazani.prehledy[2027] =
                MazaniVysledek.Ok(prehledMazani(prekazky = setOf(PrekazkaMazani.ODMITNUTE_TRZBY)))
        }
        assertEquals(UvaznutiRoku.ODMITNUTE_TRZBY, s.vm.uiState.value.uvaznuti)
        // jediný rok se na překážky neptá
        val jeden = sestav { export.rokyVysledek = roky(dva[0]) }
        assertTrue(jeden.j.mazani.volani.none { it.startsWith("prehled") })
    }

    @Test
    fun produkceNemaPruhPlaygroundu() = testVm {
        val s = sestav { prostredi = EetEnvironment.PRODUKCE }
        assertFalse(s.vm.uiState.value.playground)
    }

    @Test
    fun odlozeneDatabaze() = testVm {
        val a = sestav { export.rokyVysledek = roky(TestovaciTovarny.rokEvidence(rok = 2027, odlozeneDb = 2)) }
        assertEquals(2, a.vm.uiState.value.odlozeneDb)
        val b = sestav {
            export.rokyVysledek = roky(
                TestovaciTovarny.rokEvidence(rok = 2027, odlozeneDb = 2),
                TestovaciTovarny.rokEvidence(rok = 2028, odlozeneDb = -1),
            )
        }
        assertEquals(-1, b.vm.uiState.value.odlozeneDb)
        // hodnota se předá do dialogu
        b.vm.ulozNeuplny(2028)
        assertEquals(-1, assertIs<StavToku.PotvrditUdaje>(b.vm.tok.stav.value).odlozeneDb)
    }

    @Test
    fun nacteniSelhaniJenOvereniACekaniNaDb() = testVm {
        val a = sestav { export.rokyVysledek = ExportVysledek.JenOvereni }
        assertEquals(ChybaNacteniExportu.JEN_OVERENI, a.vm.uiState.value.chyba)
        val b = sestav { export.rokyVysledek = ExportVysledek.Chyba("X") }
        assertEquals(ChybaNacteniExportu.CHYBA, b.vm.uiState.value.chyba)
        b.j.export.rokyVysledek = roky()
        b.vm.zkusitZnovu()
        assertEquals(null, b.vm.uiState.value.chyba)
        val c = sestav(zdroj = FakeZdroj())
        assertEquals(ChybaNacteniExportu.CEKA_NA_DB, c.vm.uiState.value.chyba)
    }

    @Test
    fun vyjimkaZCoreNeshodiViewModel() = testVm {
        val s = sestav { export.vyjimka = IllegalStateException("tajne") }
        assertEquals(ChybaNacteniExportu.CHYBA, s.vm.uiState.value.chyba)
    }

    @Test
    fun ulozeniPodleStavuKarty() = testVm {
        val s = sestav {
            export.rokyVysledek = roky(
                TestovaciTovarny.rokEvidence(rok = 2026),
                TestovaciTovarny.rokEvidence(rok = 2027, exporty = listOf(e(7, potvrzeno = 3))),
                TestovaciTovarny.rokEvidence(rok = 2028, exporty = listOf(e(8, zastaraly = true))),
            )
        }
        // bez relevantního exportu: bude `zalozRocni` (id null)
        s.vm.uloz(2026, CilAkce.ULOZIT)
        assertEquals(PrikazExportu.Rocni(2026, null), assertIs<StavToku.PotvrditUdaje>(s.vm.tok.stav.value).prikaz)
        s.vm.tok.zrusit()
        // s relevantním: stejné id, žádné nové zalozRocni
        s.vm.uloz(2027, CilAkce.SDILET)
        val p = assertIs<StavToku.PotvrditUdaje>(s.vm.tok.stav.value)
        assertEquals(PrikazExportu.Rocni(2027, 7), p.prikaz)
        assertEquals(CilAkce.SDILET, p.cil)
        s.vm.tok.zrusit()
        // zastaralý nepočítá; vynucený nový ignoruje i relevantní
        s.vm.uloz(2028, CilAkce.ULOZIT)
        assertEquals(PrikazExportu.Rocni(2028, null), assertIs<StavToku.PotvrditUdaje>(s.vm.tok.stav.value).prikaz)
        s.vm.tok.zrusit()
        s.vm.vytvorNovy(2027)
        assertEquals(PrikazExportu.Rocni(2027, null), assertIs<StavToku.PotvrditUdaje>(s.vm.tok.stav.value).prikaz)
        assertTrue(s.j.export.volani.none { it.startsWith("zalozRocni") || it.startsWith("zapisRocni") })
    }

    @Test
    fun nekonzistentniExportMuzeVytvoritNovyPresZalozRocni() = testVm {
        val s = sestav {
            export.rokyVysledek = roky(TestovaciTovarny.rokEvidence(rok = 2027, exporty = listOf(e(7))))
            export.zapisVysledek = ExportVysledek.NekonzistentniExport
        }
        s.vm.uloz(2027, CilAkce.ULOZIT)
        s.vm.tok.pokracuj()
        assertEquals(ChybaToku.ObsahSeZmenil, assertIs<StavToku.Chyba>(s.vm.tok.stav.value).chyba)
        assertEquals(listOf("roky", "zapisRocni:7", "roky"), s.j.export.volani)
        s.j.export.zapisVysledek = null
        s.vm.vytvorNovy(2027)
        s.vm.tok.pokracuj()
        assertTrue("zalozRocni:2027" in s.j.export.volani)
        assertIs<StavToku.VybratUmisteni>(s.vm.tok.stav.value)
    }

    @Test
    fun poOvereniSeKartyNactouZnovu() = testVm {
        val s = sestav { export.rokyVysledek = roky(TestovaciTovarny.rokEvidence(rok = 2027)) }
        s.vm.uloz(2027, CilAkce.ULOZIT)
        s.vm.tok.pokracuj()
        s.vm.tok.launcherSpusten()
        s.vm.tok.umisteniVybrano(TestoveUmisteni)
        assertIs<StavToku.Hotovo>(s.vm.tok.stav.value)
        // roky: první načtení + po dokončení toku
        assertEquals(2, s.j.export.volani.count { it == "roky" })
    }

    @Test
    fun zkusitZnovuPoChybeOtevreDialogProStejnyPrikaz() = testVm {
        val s = sestav()
        s.soubory.zapisVysledek = VysledekSouboru.Chyba("IOException")
        s.vm.ulozNeuplny(2027)
        s.vm.tok.pokracuj()
        s.vm.tok.launcherSpusten()
        s.vm.tok.umisteniVybrano(TestoveUmisteni)
        assertIs<StavToku.Chyba>(s.vm.tok.stav.value)
        s.vm.zkusitZnovuTok()
        assertEquals(PrikazExportu.RocniNeuplny(2027), assertIs<StavToku.PotvrditUdaje>(s.vm.tok.stav.value).prikaz)
    }

    /** Probíhající rok jde jen neúplně, ale i ten musí jít poslat (e-mail); nic se nepotvrzuje ani nezakládá. */
    @Test
    fun neuplnyExportJdePoslatBezPotvrzovani() = testVm {
        val s = sestav()
        s.vm.ulozNeuplny(2027, CilAkce.SDILET)
        assertEquals(CilAkce.SDILET, assertIs<StavToku.PotvrditUdaje>(s.vm.tok.stav.value).cil)
        s.vm.tok.pokracuj()
        val hotovo = assertIs<StavToku.Hotovo>(s.vm.tok.stav.value)
        assertEquals(VysledekToku.Sdileno(ptatSe = false), hotovo.vysledek)
        assertEquals(0, s.soubory.pocetZapisu)
        assertEquals(listOf("zapisRocniNeuplny:2027"), s.j.export.volani.filter { "roky" !in it })
        s.vm.tok.potvrdSdileni(ano = false)
        assertEquals(StavToku.Klid, s.vm.tok.stav.value)
    }

    @Test
    fun jenOvereniLauncherSeNespusti() = testVm {
        val s = sestav { export.rokyVysledek = ExportVysledek.JenOvereni }
        s.j.export.zalozVysledek = ExportVysledek.JenOvereni
        s.vm.uloz(2027, CilAkce.ULOZIT)
        s.vm.tok.pokracuj()
        assertEquals(ChybaToku.JenOvereni, assertIs<StavToku.Chyba>(s.vm.tok.stav.value).chyba)
        assertEquals(0, s.soubory.pocetZapisu)
    }

    @Test
    fun logNeobsahujeCastkyAniCesty() = testVm {
        val log = mutableListOf<String>()
        val s = sestav(log = log) { export.vyjimka = IllegalStateException("content://secret/acc@gmail.com 12345") }
        s.vm.obnov()
        val vsechno = log.joinToString("\n")
        assertTrue(vsechno.contains("IllegalStateException"), vsechno)
        assertFalse(vsechno.contains("secret"), vsechno)
        assertFalse(vsechno.contains("gmail"), vsechno)
        assertFalse(vsechno.contains("12345"), vsechno)
    }
}
