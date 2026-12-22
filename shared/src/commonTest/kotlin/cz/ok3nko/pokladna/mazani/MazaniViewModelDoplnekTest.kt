@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.mazani

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.NavrhMazani
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani
import cz.ok3nko.pokladna.core.mazani.RocniMazani
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.export.BeziciExporty
import cz.ok3nko.pokladna.export.ChybaToku
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.OperaceExportuCore
import cz.ok3nko.pokladna.export.PripominkaExportuViewModel
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.TestoveUmisteni
import cz.ok3nko.pokladna.export.VysledekSouboru
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.MazaniCore
import cz.ok3nko.pokladna.jadro.MazaniPristup
import cz.ok3nko.pokladna.jadro.MazaniVypnute
import cz.ok3nko.pokladna.jadro.NavrhRoku
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.prehledMazani
import cz.ok3nko.pokladna.jadro.smazanyRok
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ROK = 2027
private const val ZNACKA = "mazani.maze"

/** Doplnění [MazaniViewModelTest]: souběh dvou obrazovek, výměna jádra, zánik obrazovky a volba exportu. */
class MazaniViewModelDoplnekTest {
    private class Prostredi {
        val j = FakeJadro()
        val soubory = FakeSouboryExportu()
        val zdroj = FakeZdroj(j)
        val bezici = BeziciExporty()
        val mazani = BeziciMazani()

        fun vm(handle: SavedStateHandle = SavedStateHandle()) = MazaniViewModel(
            rok = ROK,
            zdroj = zdroj,
            operace = OperaceExportuCore(zdroj, null, Dispatchers.Unconfined),
            soubory = soubory,
            aplikace = CoroutineScope(Dispatchers.Unconfined),
            handle = handle,
            bezici = bezici,
            beziciMazani = mazani,
            io = Dispatchers.Unconfined,
        )

        fun exporty(vararg exporty: ExportInfo) =
            roky(TestovaciTovarny.rokEvidence(rok = ROK, exporty = exporty.toList()))

        fun roky(vararg roky: RokEvidence) {
            j.export.rokyVysledek = ExportVysledek.Ok(roky.toList())
        }

        fun pocetSmaz() = j.mazani.volani.count { it.startsWith("smaz:") }
        fun zalozeno() = j.export.volani.count { it == "zalozRocni:$ROK" }
        fun zapsane() = j.export.volani.filter { it.startsWith("zapisRocni:") }
    }

    private fun prostredi(priprav: Prostredi.() -> Unit = {}) = Prostredi().apply {
        exporty(e(5, overeno = 1))
        priprav()
    }

    private fun e(id: Long, overeno: Long? = null, zastaraly: Boolean = false, vytvoreno: Long = 1_000 + id) =
        TestovaciTovarny.exportInfo(
            id = id,
            overeno = overeno,
            zastaraly = zastaraly,
            vytvoreno = vytvoreno,
            nazevSouboru = "export_$id.csv",
        )

    private fun MazaniViewModel.ulozAZkontroluj() {
        ulozKopii()
        tok.pokracuj()
        tok.launcherSpusten()
        tok.umisteniVybrano(TestoveUmisteni)
    }

    private fun MazaniViewModel.potvrdSmazani() {
        otevriDialog()
        opsat("$ROK")
        smazat()
    }

    private val MazaniViewModel.faze get() = uiState.value.faze
    private val MazaniViewModel.problem get() = uiState.value.problem

    // --- potvrzení ---

    @Test
    fun doCoreJdeOpsanyRokAZavrenyDialogHoZapomene() = testVm {
        val p = prostredi()
        val vm = p.vm()
        vm.ulozAZkontroluj()
        vm.otevriDialog()
        vm.opsat("$ROK")
        vm.zavriDialog()
        assertEquals("", vm.uiState.value.opsano)
        // bez dialogu se neopisuje ani nemaže
        vm.opsat("$ROK")
        assertEquals("", vm.uiState.value.opsano)
        vm.smazat()
        vm.otevriDialog()
        assertFalse(vm.uiState.value.rokOpsan)
        vm.smazat()
        assertEquals(0, p.pocetSmaz())
        vm.opsat("$ROK")
        vm.smazat()
        assertEquals(listOf("smaz:$ROK"), p.j.mazani.volani.filter { it.startsWith("smaz:") })
    }

    @Test
    fun znovuOtevrenyDialogZacinaPrazdny() = testVm {
        val vm = prostredi().vm()
        vm.ulozAZkontroluj()
        vm.otevriDialog()
        vm.opsat("$ROK")
        vm.otevriDialog()
        assertEquals("", vm.uiState.value.opsano)
    }

    // --- jedno mazání na proces ---

    @Test
    fun registrPustiJenJednoMazaniRoku() {
        val r = BeziciMazani()
        val beh = assertNotNull(r.zaregistruj(ROK))
        assertNull(r.zaregistruj(ROK))
        assertNotNull(r.zaregistruj(ROK + 1))
        r.odeber(ROK) // ještě běží
        assertEquals(beh, r.najdi(ROK))
        beh.value = KonecMazani.Vysledek(MazaniVysledek.NavrhVyprsel)
        // skončené nepřevzaté mazání nebrání dalšímu
        val dalsi = assertNotNull(r.zaregistruj(ROK))
        assertNull(dalsi.value)
        dalsi.value = KonecMazani.Neovereny
        r.odeber(ROK)
        assertNull(r.najdi(ROK))
    }

    @Test
    fun dveObrazovkySNavrhemSmazouJednou() = testVm {
        val p = prostredi { j.mazani.brana = CompletableDeferred() }
        val prvni = p.vm()
        val druhy = p.vm()
        prvni.ulozAZkontroluj()
        druhy.ulozAZkontroluj()
        prvni.potvrdSmazani()
        druhy.potvrdSmazani()
        p.j.mazani.brana?.complete(Unit)
        assertEquals(1, p.pocetSmaz())
        assertIs<FazeMazani.Hotovo>(prvni.faze)
    }

    @Test
    fun kopieJenZeStavuKopie() = testVm {
        val p = prostredi {
            j.mazani.prehledy[ROK] =
                MazaniVysledek.Ok(prehledMazani(prekazky = setOf(PrekazkaMazani.CEKAJICI_TRZBY)))
        }
        val nelze = p.vm()
        nelze.ulozKopii()
        assertEquals(StavToku.Klid, nelze.tok.stav.value)
        p.j.mazani.prehledy.clear()
        val souhrn = p.vm()
        souhrn.ulozAZkontroluj()
        souhrn.ulozKopii()
        assertEquals(StavToku.Klid, souhrn.tok.stav.value)
        assertIs<FazeMazani.Souhrn>(souhrn.faze)
    }

    // --- zánik obrazovky a výměna jádra ---

    /** Obrazovka zanikla během mazání: doběhne v aplikačním scope a nová převezme výsledek, i už hotový. */
    @Test
    fun zanikObrazovkyMazaniNezrusi() = testVm {
        for (pripojitPredKoncem in listOf(true, false)) {
            val p = prostredi { j.mazani.brana = CompletableDeferred() }
            val prvni = p.vm()
            prvni.ulozAZkontroluj()
            prvni.potvrdSmazani()
            prvni.viewModelScope.cancel()
            val pred = if (pripojitPredKoncem) p.vm() else null
            p.j.mazani.brana?.complete(Unit)
            assertEquals(1, p.j.mazani.smazaneRoky.size)
            assertIs<FazeMazani.Hotovo>((pred ?: p.vm()).faze)
            assertEquals(1, p.pocetSmaz())
            assertNull(p.mazani.najdi(ROK))
        }
    }

    /** Připojená obrazovka návrh nemá: po neúspěchu začíná kopií, s pravdivým důvodem. */
    @Test
    fun pripojenaObrazovkaPoNeuspechuZacinaKopii() = testVm {
        listOf(
            MazaniVysledek.MaloMista(1) to ProblemMazani.MaloMista(1),
            MazaniVysledek.Chyba("X") to ProblemMazani.Selhalo,
            MazaniVysledek.NavrhVyprsel to ProblemMazani.Vyprsel,
        ).forEach { (vysledek, problem) ->
            val p = prostredi {
                j.mazani.brana = CompletableDeferred()
                j.mazani.smazVysledek = vysledek
            }
            val prvni = p.vm()
            prvni.ulozAZkontroluj()
            prvni.potvrdSmazani()
            prvni.viewModelScope.cancel()
            val druhy = p.vm()
            assertEquals(FazeMazani.Maze, druhy.faze)
            p.j.mazani.brana?.complete(Unit)
            assertIs<FazeMazani.Kopie>(druhy.faze, "$vysledek")
            assertEquals(problem, druhy.problem)
            // výsledek je převzatý: další otevření ho neukáže znovu
            val treti = p.vm()
            assertIs<FazeMazani.Kopie>(treti.faze)
            assertNull(treti.problem)
        }
    }

    @Test
    fun vymenaJadraNavrhZahodiAleMazaniAniVysledekNe() = testVm {
        fun Prostredi.vymen(): FakeJadro {
            val nove = FakeJadro()
            nove.export.rokyVysledek = j.export.rokyVysledek
            zdroj.stavFlow.value = StavJadra.Otevira
            zdroj.stavFlow.value = StavJadra.Otevreno(nove)
            return nove
        }
        val souhrn = prostredi()
        val vm = souhrn.vm()
        vm.ulozAZkontroluj()
        vm.otevriDialog()
        souhrn.vymen()
        // návrh vydala stará instance `core`
        assertIs<FazeMazani.Kopie>(vm.faze)
        assertFalse(vm.uiState.value.dialog)

        val bezi = prostredi { j.mazani.brana = CompletableDeferred() }
        val maze = bezi.vm()
        maze.ulozAZkontroluj()
        maze.potvrdSmazani()
        bezi.vymen()
        assertEquals(FazeMazani.Maze, maze.faze)
        bezi.j.mazani.brana?.complete(Unit)
        assertIs<FazeMazani.Hotovo>(maze.faze)
        bezi.vymen()
        assertIs<FazeMazani.Hotovo>(maze.faze)
    }

    // --- zánik procesu a pravdivé hlášení ---

    @Test
    fun znackaMazaniJenPoDobuMazani() = testVm {
        for (vysledek in listOf(null, MazaniVysledek.MaloMista(1), MazaniVysledek.NavrhVyprsel)) {
            val handle = SavedStateHandle()
            val p = prostredi {
                j.mazani.brana = CompletableDeferred()
                j.mazani.smazVysledek = vysledek
            }
            val vm = p.vm(handle)
            vm.ulozAZkontroluj()
            assertNull(handle.get<String>(ZNACKA))
            vm.potvrdSmazani()
            assertEquals("1", handle.get<String>(ZNACKA))
            p.j.mazani.brana?.complete(Unit)
            assertNull(handle.get<String>(ZNACKA), "$vysledek")
        }
    }

    /** Selhání po zapsané transakci (i výjimka a zavřená DB): rozhoduje evidence smazaných roků. */
    @Test
    fun neuspechPoCommituUkazeHotovo() = testVm {
        fun poSmazani(priprav: Prostredi.() -> Unit): MazaniViewModel {
            val p = prostredi(priprav)
            val vm = p.vm()
            vm.ulozAZkontroluj()
            vm.potvrdSmazani()
            assertEquals(1, p.pocetSmaz())
            return vm
        }
        val nedostupna = MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        assertIs<FazeMazani.Hotovo>(
            poSmazani {
                j.mazani.smazVysledek = nedostupna
                j.mazani.smazProslo = true
            }.faze,
        )
        assertIs<FazeMazani.Hotovo>(
            poSmazani {
                j.mazani.smazProslo = true
                j.mazani.smazVyjimka = IllegalStateException("x")
            }.faze,
        )
        // smazaný jiný rok o tomto nic neříká
        val jiny = poSmazani {
            j.mazani.smazaneRoky += smazanyRok(ROK - 1)
            j.mazani.smazVyjimka = IllegalStateException("x")
        }
        assertIs<FazeMazani.Souhrn>(jiny.faze)
        assertEquals(ProblemMazani.Selhalo, jiny.problem)
    }

    @Test
    fun jinySmazanyRokNeniTento() = testVm {
        val p = prostredi { j.mazani.smazaneRoky += smazanyRok(ROK - 1) }
        assertIs<FazeMazani.Kopie>(p.vm().faze)
    }

    // --- obnovení ostatních obrazovek ---

    @Test
    fun poSmazaniSePripominkaNacteZnovu() = testVm {
        val p = prostredi {
            j.export.pripominkyVysledek = ExportVysledek.Ok(listOf(TestovaciTovarny.rocniExport(ROK + 1)))
        }
        val pruh = PripominkaExportuViewModel(p.zdroj, p.bezici)
        val vm = p.vm()
        vm.ulozAZkontroluj()
        assertEquals(ROK + 1, pruh.pripominka.value?.rok)
        p.j.mazani.po = {
            p.j.export.pripominkyVysledek = ExportVysledek.Ok(listOf(TestovaciTovarny.rocniExport(ROK - 1)))
        }
        vm.potvrdSmazani()
        assertEquals(ROK - 1, pruh.pripominka.value?.rok)
    }

    /** „Exporty dalších let vytvořte znovu“ jen pro ukončený rok s exportem; smazáno v lednu 2028. */
    @Test
    fun exportyZnovuJenProUkonceneRokySExportem() = testVm {
        fun znovu(vararg po: RokEvidence): Boolean {
            val p = prostredi()
            val vm = p.vm()
            vm.ulozAZkontroluj()
            p.j.mazani.po = { p.roky(*po) }
            vm.potvrdSmazani()
            return assertIs<FazeMazani.Hotovo>(vm.faze).exportyZnovu
        }
        fun rok(r: Int, vararg exporty: ExportInfo) = TestovaciTovarny.rokEvidence(rok = r, exporty = exporty.toList())
        assertTrue(znovu(rok(ROK - 1, e(1))))
        assertFalse(znovu(rok(ROK - 1)))
        assertFalse(znovu(rok(ROK + 1, e(1))))
        assertFalse(znovu(rok(ROK, e(1))))
    }

    // --- který export se uloží ---

    @Test
    fun kopieZNejnovejsihoOverenehoPodleId() = testVm {
        val p = prostredi {
            exporty(
                e(6, overeno = 1, vytvoreno = 9_000),
                e(8, overeno = 1, vytvoreno = 100),
                e(9, overeno = 1, zastaraly = true),
                e(10),
            )
        }
        p.vm().ulozAZkontroluj()
        assertEquals(listOf("zapisRocni:8"), p.zapsane())
        assertEquals("navrh:8", p.j.mazani.volani.last { it.startsWith("navrh") })
    }

    /** Odmítnutý nejnovější export: nenabízí se tentýž jako „novější“, založí se nový. */
    @Test
    fun odmitnutyNejnovejsiExportVedeNaNovy() = testVm {
        val p = prostredi {
            j.mazani.navrhVysledek = MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU))
        }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.NovyExport, vm.problem)
        p.j.mazani.navrhVysledek = null
        vm.ulozAZkontroluj()
        assertEquals(1, p.zalozeno())
        assertIs<FazeMazani.Souhrn>(vm.faze)
    }

    @Test
    fun opakovaniPoChybeZapisuNezaloziDalsiExport() = testVm {
        val p = prostredi {
            exporty()
            soubory.zapisVysledek = VysledekSouboru.Chyba("IOException")
        }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.Ulozeni(ChybaToku.Zapis), vm.problem)
        p.soubory.zapisVysledek = VysledekSouboru.Ok()
        vm.ulozAZkontroluj()
        assertEquals(1, p.zalozeno())
        assertEquals(listOf("zapisRocni:11", "zapisRocni:11"), p.zapsane())
        assertIs<FazeMazani.Souhrn>(vm.faze)
    }

    /** Po „vytvořte nový export“ se nesmí znovu použít ten odmítnutý, ať ho odmítl export, kopie, nebo smazání. */
    @Test
    fun nepouzitelnyExportSeNepouzijeZnovu() = testVm {
        fun over(popis: String, selzi: (Prostredi, MazaniViewModel) -> Unit) {
            val p = prostredi()
            val vm = p.vm()
            selzi(p, vm)
            assertEquals(ProblemMazani.NovyExport, vm.problem, popis)
            assertEquals(0, p.zalozeno(), popis)
            p.j.export.zapisVysledek = null
            p.j.mazani.navrhVysledek = null
            vm.ulozAZkontroluj()
            assertEquals(1, p.zalozeno(), popis)
            assertEquals("navrh:11", p.j.mazani.volani.last { it.startsWith("navrh") }, popis)
        }
        for (v in listOf(ExportVysledek.Zastaraly, ExportVysledek.JinaVerzeFormatu, ExportVysledek.Neexistuje)) {
            over("export $v") { p, vm ->
                p.j.export.zapisVysledek = v
                vm.ulozKopii()
                vm.tok.pokracuj()
            }
        }
        over("kopie") { p, vm ->
            p.j.mazani.navrhVysledek = MazaniVysledek.JinaVerzeFormatu
            vm.ulozAZkontroluj()
        }
        val bezExportu = MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU))
        for (v in listOf(MazaniVysledek.JinaVerzeFormatu, bezExportu)) {
            over("smazání $v") { p, vm ->
                p.j.mazani.smazVysledek = v
                vm.ulozAZkontroluj()
                vm.potvrdSmazani()
            }
        }
    }

    /** Překážka vzniklá během ukládání kopie (čekající tržba) se ukáže jako důvod, ne jako chyba souboru. */
    @Test
    fun prekazkaZjistenaPriKopii() = testVm {
        val p = prostredi {
            j.mazani.navrhVysledek = MazaniVysledek.Odmitnuto(
                setOf(PrekazkaMazani.OTEVRENA_REZERVACE, PrekazkaMazani.BEZ_OVERENEHO_EXPORTU),
            )
        }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        assertEquals(listOf(DuvodNelze.OtevrenaQr), assertIs<FazeMazani.Nelze>(vm.faze).duvody)
        assertNull(vm.problem)
    }

    @Test
    fun neuplnyRokNacteAktualniPrekazky() = testVm {
        val p = prostredi {
            exporty()
            j.export.zalozVysledek = ExportVysledek.NeniUplny(setOf(PrekazkaUplnosti.NEPOTVRZENE_TRZBY))
        }
        val vm = p.vm()
        p.j.mazani.prehledy[ROK] =
            MazaniVysledek.Ok(prehledMazani(prekazky = setOf(PrekazkaMazani.CEKAJICI_TRZBY)))
        vm.ulozKopii()
        vm.tok.pokracuj()
        assertEquals(listOf(DuvodNelze.CekajiciTrzby), assertIs<FazeMazani.Nelze>(vm.faze).duvody)
    }

    @Test
    fun upozorneniPredKopiiNesePocetOdlozenychDb() = testVm {
        for (n in listOf(2, -1)) {
            val p = prostredi { j.mazani.prehledy[ROK] = MazaniVysledek.Ok(prehledMazani(odlozeneDb = n)) }
            val vm = p.vm()
            vm.ulozKopii()
            assertEquals(n, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).odlozeneDb)
        }
    }

    // --- zkušební režim ---

    @Test
    fun vypnuteMazaniNicNesmazeAniSNavrhem() = testVm {
        val vypnute: MazaniPristup = MazaniVypnute
        val navrh = NavrhRoku(prehledMazani(), 1, "x.csv")
        assertEquals(MazaniVysledek.JenOvereni, vypnute.smaz(navrh, "$ROK"))
        assertEquals(MazaniVysledek.Ok(emptyList()), vypnute.smazane())
    }

    /** Návrh, který nevydalo `core`, se k mazání nedostane. */
    @Test
    fun navrhBezPuvoduZCoreNeprojde() = testVm {
        val core = object : RocniMazani {
            override suspend fun prehled(rok: Int) = error("prehled")
            override suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray) = error("navrh")
            override suspend fun smaz(navrh: NavrhMazani, opsanyRok: String) = error("smaz")
            override suspend fun smazane() = error("smazane")
        }
        assertEquals(MazaniVysledek.NavrhVyprsel, MazaniCore(core).smaz(NavrhRoku(prehledMazani(), 1, "x"), "$ROK"))
    }
}
