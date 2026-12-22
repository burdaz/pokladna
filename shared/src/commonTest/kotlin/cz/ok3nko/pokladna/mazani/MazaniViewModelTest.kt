@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.mazani

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.export.BeziciExporty
import cz.ok3nko.pokladna.export.ChybaToku
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.OperaceExportuCore
import cz.ok3nko.pokladna.export.PrikazExportu
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.TestoveUmisteni
import cz.ok3nko.pokladna.export.VysledekSouboru
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.MazaniPristup
import cz.ok3nko.pokladna.jadro.MazaniVypnute
import cz.ok3nko.pokladna.jadro.prehledMazani
import cz.ok3nko.pokladna.jadro.smazanyRok
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ROK = 2027

class MazaniViewModelTest {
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

        fun roky(vararg exporty: ExportInfo, dalsiRok: Boolean = false) {
            val roky = mutableListOf(TestovaciTovarny.rokEvidence(rok = ROK, exporty = exporty.toList()))
            if (dalsiRok) roky += TestovaciTovarny.rokEvidence(rok = ROK + 1)
            j.export.rokyVysledek = ExportVysledek.Ok(roky)
        }
    }

    private fun prostredi(priprav: Prostredi.() -> Unit = {}) = Prostredi().apply {
        roky(e(5, overeno = 1))
        priprav()
    }

    private fun e(id: Long, overeno: Long? = null, zastaraly: Boolean = false) = TestovaciTovarny.exportInfo(
        id = id,
        overeno = overeno,
        zastaraly = zastaraly,
        nazevSouboru = "export_$id.csv",
    )

    /** Kopie: tlačítko → dialog upozornění → výběr umístění → zápis a zpětné čtení. */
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

    @Test
    fun uspesnyTokAzKeSmazani() = testVm {
        val p = prostredi {
            roky(e(5, overeno = 1), dalsiRok = false)
        }
        val vm = p.vm()
        assertIs<FazeMazani.Kopie>(vm.faze)
        vm.ulozAZkontroluj()
        val souhrn = assertIs<FazeMazani.Souhrn>(vm.faze)
        assertEquals(Halere(250_000), souhrn.navrh.prehled.castka)
        // nejnovější ověřený export se uloží znovu, nezakládá se
        assertEquals(listOf("zapisRocni:5"), p.j.export.volani.filter { it.startsWith("zapis") })
        assertTrue(p.j.export.volani.none { it.startsWith("zalozRocni") })
        vm.potvrdSmazani()
        val hotovo = assertIs<FazeMazani.Hotovo>(vm.faze)
        assertEquals(ROK, hotovo.smazany.rok)
        assertFalse(hotovo.exportyZnovu)
        assertEquals(1, p.bezici.zmeny.value - 1)
        assertNull(vm.problem)
    }

    /** `navrh` dostane bajty přečtené zpět z cíle, ne ty, které se generovaly do paměti. */
    @Test
    fun navrhDostaneBajtyZCile() = testVm {
        val zCile = "z cile".encodeToByteArray()
        val p = prostredi { soubory.cteni = { CteniSouboru.Ok(zCile) } }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        assertContentEquals(zCile, p.j.mazani.kopie.single())
        assertEquals(1, p.soubory.pocetPrecti)
    }

    /** Dokud obsluha nepotvrdí dialog a nevybere umístění, nic se nečte ani neověřuje. */
    @Test
    fun bezUlozeniNeniNavrh() = testVm {
        val p = prostredi()
        val vm = p.vm()
        vm.ulozKopii()
        assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value)
        vm.tok.zrusit()
        vm.ulozKopii()
        vm.tok.pokracuj()
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(null)
        assertEquals(ProblemMazani.Neulozeno, vm.problem)
        assertIs<FazeMazani.Kopie>(vm.faze)
        assertTrue(p.j.mazani.kopie.isEmpty())
        vm.otevriDialog()
        assertFalse(vm.uiState.value.dialog)
    }

    @Test
    fun poskozenyASpatnySouborAChybaCteni() = testVm {
        val p = prostredi { j.mazani.navrhVysledek = MazaniVysledek.SouborNesouhlasi }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.Nesouhlasi, vm.problem)
        assertIs<FazeMazani.Kopie>(vm.faze)

        p.soubory.cteni = { CteniSouboru.Chyba("IOException") }
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.Ulozeni(ChybaToku.Cteni), vm.problem)

        p.soubory.cteni = { CteniSouboru.PrilisVelky }
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.Ulozeni(ChybaToku.PrilisVelkyPriOvereni), vm.problem)

        p.soubory.cteni = null
        p.soubory.zapisVysledek = VysledekSouboru.Chyba("IOException")
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.Ulozeni(ChybaToku.Zapis), vm.problem)
    }

    @Test
    fun kazdyNeuspechNavrhuMaVlastniProblem() = testVm {
        val pripady = listOf(
            MazaniVysledek.NavrhVyprsel to ProblemMazani.Vyprsel,
            MazaniVysledek.RokNeopsan to ProblemMazani.RokNeopsan,
            MazaniVysledek.SouborNesouhlasi to ProblemMazani.Nesouhlasi,
            MazaniVysledek.JinaVerzeFormatu to ProblemMazani.NovyExport,
            MazaniVysledek.NeverohodnyCas to ProblemMazani.Cas,
            MazaniVysledek.MaloMista(1) to ProblemMazani.MaloMista(1),
            MazaniVysledek.JenOvereni to ProblemMazani.JenOvereni,
            MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA) to ProblemMazani.Db,
            MazaniVysledek.Chyba("X") to ProblemMazani.Selhalo,
        )
        pripady.forEach { (vysledek, problem) ->
            val p = prostredi { j.mazani.navrhVysledek = vysledek }
            val vm = p.vm()
            vm.ulozAZkontroluj()
            assertEquals(problem, vm.problem, "$vysledek")
            assertIs<FazeMazani.Kopie>(vm.faze)
        }
    }

    @Test
    fun chybyExportuPredKopii() = testVm {
        val pripady = listOf(
            ExportVysledek.Zastaraly to ProblemMazani.NovyExport,
            ExportVysledek.NekonzistentniExport to ProblemMazani.NovyExport,
            ExportVysledek.JinaVerzeFormatu to ProblemMazani.NovyExport,
            ExportVysledek.Neexistuje to ProblemMazani.NovyExport,
            ExportVysledek.NeverohodnyCas to ProblemMazani.Cas,
            ExportVysledek.ChybaZapisu to ProblemMazani.Ulozeni(ChybaToku.Priprava),
        )
        pripady.forEach { (vysledek, problem) ->
            val p = prostredi { j.export.zapisVysledek = vysledek }
            val vm = p.vm()
            vm.ulozKopii()
            vm.tok.pokracuj()
            assertEquals(problem, vm.problem, "$vysledek")
        }
    }

    /** Po „jiné verzi“ se nabídne nový export a mazání pokračuje s ním. */
    @Test
    fun jinaVerzeNovyExportProjde() = testVm {
        val p = prostredi { j.mazani.navrhVysledek = MazaniVysledek.JinaVerzeFormatu }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        p.j.mazani.navrhVysledek = null
        vm.ulozKopii()
        vm.tok.pokracuj()
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(TestoveUmisteni)
        assertTrue("zalozRocni:$ROK" in p.j.export.volani)
        assertEquals("navrh:11", p.j.mazani.volani.last { it.startsWith("navrh") })
        assertIs<FazeMazani.Souhrn>(vm.faze)
    }

    @Test
    fun novejsiOverenyExportSePojmenuje() = testVm {
        val p = prostredi()
        val vm = p.vm()
        // mezitím vznikl novější ověřený export
        p.roky(e(5, overeno = 1), e(9, overeno = 2))
        p.j.mazani.navrhVysledek = MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU))
        vm.ulozAZkontroluj()
        assertEquals(ProblemMazani.StarsiExport("export_9.csv"), vm.problem)
        p.j.mazani.navrhVysledek = null
        vm.ulozAZkontroluj()
        assertEquals("navrh:9", p.j.mazani.volani.last { it.startsWith("navrh") })
    }

    @Test
    fun bezOverenehoExportuZalozNovy() = testVm {
        val p = prostredi {
            roky(e(3, zastaraly = true, overeno = 1))
            j.mazani.prehledy[ROK] =
                MazaniVysledek.Ok(prehledMazani(prekazky = setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU)))
        }
        val vm = p.vm()
        assertIs<FazeMazani.Kopie>(vm.faze)
        vm.ulozAZkontroluj()
        assertTrue("zalozRocni:$ROK" in p.j.export.volani)
    }

    @Test
    fun kazdaPrekazkaMaDuvod() = testVm {
        val ocekavane = mapOf(
            PrekazkaMazani.ROK_NEUKONCEN to DuvodNelze.Neukonceny,
            PrekazkaMazani.CEKA_NA_DALSI_PRODEJ to DuvodNelze.DalsiProdej,
            PrekazkaMazani.CEKAJICI_TRZBY to DuvodNelze.CekajiciTrzby,
            PrekazkaMazani.ODMITNUTE_TRZBY to DuvodNelze.OdmitnuteTrzby(3),
            PrekazkaMazani.OTEVRENA_REZERVACE to DuvodNelze.OtevrenaQr,
            PrekazkaMazani.NEVYRIZENA_QR to DuvodNelze.NevyrizenaQr,
            PrekazkaMazani.TRZBA_V_BEZICIM_ROCE to DuvodNelze.QrVNovemRoce,
            PrekazkaMazani.STORNO_K_POZDEJSIMU_PRODEJI to DuvodNelze.StornoPozdejsiho,
        )
        ocekavane.forEach { (prekazka, duvod) ->
            val p = prostredi {
                j.mazani.prehledy[ROK] =
                    MazaniVysledek.Ok(prehledMazani(prekazky = setOf(prekazka), odmitnute = 3))
            }
            assertEquals(listOf(duvod), assertIs<FazeMazani.Nelze>(p.vm().faze).duvody, "$prekazka")
        }
    }

    @Test
    fun starsiRok() = testVm {
        fun duvod(prekazka: PrekazkaMazani, starsiPrekazky: Set<PrekazkaMazani>): DuvodNelze {
            val p = prostredi {
                j.export.rokyVysledek = ExportVysledek.Ok(
                    listOf(TestovaciTovarny.rokEvidence(rok = ROK - 1), TestovaciTovarny.rokEvidence(rok = ROK)),
                )
                j.mazani.prehledy[ROK] = MazaniVysledek.Ok(prehledMazani(prekazky = setOf(prekazka)))
                j.mazani.prehledy[ROK - 1] =
                    MazaniVysledek.Ok(prehledMazani(rok = ROK - 1, prekazky = starsiPrekazky))
            }
            return assertIs<FazeMazani.Nelze>(p.vm().faze).duvody.single()
        }
        assertEquals(DuvodNelze.NejdrivStarsi(ROK - 1), duvod(PrekazkaMazani.NENI_NEJSTARSI, emptySet()))
        assertEquals(
            DuvodNelze.StarsiUvizl(ROK - 1, odmitnute = true),
            duvod(PrekazkaMazani.STARSI_ROK_NEJDE, setOf(PrekazkaMazani.ODMITNUTE_TRZBY)),
        )
        assertEquals(
            DuvodNelze.StarsiUvizl(ROK - 1, odmitnute = false),
            duvod(PrekazkaMazani.STARSI_ROK_NEJDE, setOf(PrekazkaMazani.STORNO_K_POZDEJSIMU_PRODEJI)),
        )
    }

    @Test
    fun rokKteryVPokladneNeni() = testVm {
        val p = prostredi { j.export.rokyVysledek = ExportVysledek.Ok(emptyList()) }
        assertEquals(listOf(DuvodNelze.NeniVEvidenci), assertIs<FazeMazani.Nelze>(p.vm().faze).duvody)
    }

    @Test
    fun neuspechPrehleduNeniSlepaUlicka() = testVm {
        val p = prostredi { j.mazani.prehledy[ROK] = MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA) }
        val vm = p.vm()
        assertEquals(FazeMazani.Nenacteno, vm.faze)
        assertEquals(ProblemMazani.Db, vm.problem)
        p.j.mazani.prehledy.clear()
        vm.nactiZnovu()
        assertIs<FazeMazani.Kopie>(vm.faze)
        assertNull(vm.problem)
    }

    @Test
    fun spatneOpsanyRok() = testVm {
        val p = prostredi()
        val vm = p.vm()
        vm.ulozAZkontroluj()
        vm.otevriDialog()
        vm.opsat("2026")
        assertFalse(vm.uiState.value.rokOpsan)
        vm.smazat()
        vm.opsat("20 27x9")
        assertEquals("2027", vm.uiState.value.opsano)
        vm.zavriDialog()
        vm.smazat()
        assertTrue(p.j.mazani.volani.none { it.startsWith("smaz:") })
    }

    @Test
    fun dvojiStiskSmazeJednou() = testVm {
        val p = prostredi { j.mazani.brana = CompletableDeferred() }
        val vm = p.vm()
        vm.ulozKopii()
        vm.ulozKopii()
        vm.tok.pokracuj()
        vm.tok.pokracuj()
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(TestoveUmisteni)
        vm.tok.umisteniVybrano(TestoveUmisteni)
        vm.potvrdSmazani()
        vm.smazat()
        vm.potvrdSmazani()
        assertEquals(FazeMazani.Maze, vm.faze)
        vm.nactiZnovu()
        assertEquals(FazeMazani.Maze, vm.faze)
        p.j.mazani.brana?.complete(Unit)
        assertEquals(1, p.soubory.pocetZapisu)
        assertEquals(1, p.j.mazani.volani.count { it.startsWith("smaz:") })
        assertIs<FazeMazani.Hotovo>(vm.faze)
    }

    /** Návrat Zpět a nové otevření: návrh se zahodil, začíná se kopií. */
    @Test
    fun navratAZnovuotevreniZahodiNavrh() = testVm {
        val p = prostredi()
        val prvni = p.vm()
        prvni.ulozAZkontroluj()
        assertIs<FazeMazani.Souhrn>(prvni.faze)
        val druhy = p.vm()
        assertIs<FazeMazani.Kopie>(druhy.faze)
        druhy.otevriDialog()
        assertFalse(druhy.uiState.value.dialog)
    }

    @Test
    fun novaObrazovkaSePripojiKBeziciemuMazani() = testVm {
        val p = prostredi { j.mazani.brana = CompletableDeferred() }
        val prvni = p.vm()
        prvni.ulozAZkontroluj()
        prvni.potvrdSmazani()
        val druhy = p.vm()
        assertEquals(FazeMazani.Maze, druhy.faze)
        p.j.mazani.brana?.complete(Unit)
        assertIs<FazeMazani.Hotovo>(druhy.faze)
        assertEquals(1, p.j.mazani.volani.count { it.startsWith("smaz:") })
    }

    @Test
    fun zanikProcesuBehemMazaniNicNeopakuje() = testVm {
        val handle = SavedStateHandle(mapOf("mazani.maze" to "1"))
        val p = prostredi()
        val vm = p.vm(handle)
        assertEquals(ProblemMazani.Prerusene, vm.problem)
        assertIs<FazeMazani.Kopie>(vm.faze)
        assertTrue(p.j.mazani.volani.none { it.startsWith("smaz:") || it.startsWith("navrh") })
        assertNull(handle.get<String>("mazani.maze"))
    }

    @Test
    fun zanikProcesuPoDokoncenemMazaniUkazeVysledek() = testVm {
        val p = prostredi { j.mazani.smazaneRoky += smazanyRok() }
        val vm = p.vm(SavedStateHandle(mapOf("mazani.maze" to "1")))
        assertIs<FazeMazani.Hotovo>(vm.faze)
    }

    @Test
    fun zanikProcesuBehemZapisuKopie() = testVm {
        val handle = SavedStateHandle(
            mapOf("export.prikaz" to PrikazExportu.KopiePredMazanim(ROK, 5).zakoduj(), "export.faze" to "ZAPISUJE"),
        )
        val p = prostredi()
        val vm = p.vm(handle)
        assertEquals(ProblemMazani.Ulozeni(ChybaToku.Preruseno), vm.problem)
        assertTrue(p.j.mazani.volani.none { it.startsWith("navrh") })
    }

    @Test
    fun chybaKopieSePrehledemNeprepise() = testVm {
        val handle = SavedStateHandle(
            mapOf("export.prikaz" to PrikazExportu.KopiePredMazanim(ROK, 5).zakoduj(), "export.faze" to "ZAPISUJE"),
        )
        val p = prostredi { j.mazani.branaPrehled = CompletableDeferred() }
        val vm = p.vm(handle)
        assertEquals(FazeMazani.Nacita, vm.faze)
        p.j.mazani.branaPrehled?.complete(Unit)
        assertIs<FazeMazani.Kopie>(vm.faze)
        assertEquals(ProblemMazani.Ulozeni(ChybaToku.Preruseno), vm.problem)
    }

    @Test
    fun prosylNavrhVratiKeKopii() = testVm {
        val p = prostredi { j.mazani.smazVysledek = MazaniVysledek.NavrhVyprsel }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        vm.potvrdSmazani()
        assertEquals(ProblemMazani.Vyprsel, vm.problem)
        assertIs<FazeMazani.Kopie>(vm.faze)
    }

    @Test
    fun kazdyNeuspechSmazani() = testVm {
        fun smazani(v: MazaniVysledek<Nothing>): MazaniViewModel {
            val p = prostredi { j.mazani.smazVysledek = v }
            val vm = p.vm()
            vm.ulozAZkontroluj()
            vm.potvrdSmazani()
            return vm
        }
        // návrh dál platí: zůstává souhrn
        listOf(
            MazaniVysledek.MaloMista(3L * 1024 * 1024 + 1) to ProblemMazani.MaloMista(4),
            MazaniVysledek.RokNeopsan to ProblemMazani.RokNeopsan,
            MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA) to ProblemMazani.Db,
            MazaniVysledek.Chyba("X") to ProblemMazani.Selhalo,
        ).forEach { (v, problem) ->
            val vm = smazani(v)
            assertIs<FazeMazani.Souhrn>(vm.faze, "$v")
            assertEquals(problem, vm.problem, "$v")
        }
        // nová kopie
        listOf(
            MazaniVysledek.SouborNesouhlasi to ProblemMazani.Nesouhlasi,
            MazaniVysledek.JinaVerzeFormatu to ProblemMazani.NovyExport,
            MazaniVysledek.NeverohodnyCas to ProblemMazani.Cas,
            MazaniVysledek.JenOvereni to ProblemMazani.JenOvereni,
            MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU)) to ProblemMazani.NovyExport,
        ).forEach { (v, problem) ->
            val vm = smazani(v)
            assertIs<FazeMazani.Kopie>(vm.faze, "$v")
            assertEquals(problem, vm.problem, "$v")
        }
        val odmitnuto = smazani(MazaniVysledek.Odmitnuto(setOf(PrekazkaMazani.CEKA_NA_DALSI_PRODEJ)))
        assertEquals(listOf(DuvodNelze.DalsiProdej), assertIs<FazeMazani.Nelze>(odmitnuto.faze).duvody)
    }

    /** Chyba až po zapsané transakci: rozhoduje evidence, netvrdí se „nic se nesmazalo“. */
    @Test
    fun neznamyVysledekNetvrdiZeSeNicNesmazalo() = testVm {
        listOf(MazaniVysledek.Chyba("X"), MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA)).forEach { v ->
            val handle = SavedStateHandle()
            val p = prostredi { j.mazani.smazVysledek = v }
            val vm = p.vm(handle)
            vm.ulozAZkontroluj()
            p.j.mazani.smazaneVysledek = MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
            vm.potvrdSmazani()
            assertEquals(FazeMazani.Nenacteno, vm.faze, "$v")
            assertEquals(ProblemMazani.Neovereno, vm.problem, "$v")
            assertEquals("1", handle.get<String>("mazani.maze"))
            // evidence jde přečíst a rok v ní je nesmazaný: teprve teď „nic se nesmazalo“
            p.j.mazani.smazaneVysledek = null
            vm.nactiZnovu()
            assertEquals(ProblemMazani.Prerusene, vm.problem)
            assertNull(handle.get<String>("mazani.maze"))
        }
    }

    @Test
    fun zanikProcesuSNecitelnouEvidenci() = testVm {
        val handle = SavedStateHandle(mapOf("mazani.maze" to "1"))
        val p = prostredi { j.mazani.smazaneVysledek = MazaniVysledek.Chyba("X") }
        val vm = p.vm(handle)
        assertEquals(ProblemMazani.Neovereno, vm.problem)
        assertEquals("1", handle.get<String>("mazani.maze"))
        p.j.mazani.smazaneVysledek = null
        p.j.mazani.smazaneRoky += smazanyRok()
        vm.nactiZnovu()
        assertIs<FazeMazani.Hotovo>(vm.faze)
    }

    @Test
    fun pripojenaObrazovkaBezPriznakuNetvrdiZeSeNicNesmazalo() = testVm {
        val p = prostredi {
            j.mazani.brana = CompletableDeferred()
            j.mazani.smazVysledek = MazaniVysledek.Chyba("X")
        }
        val prvni = p.vm()
        prvni.ulozAZkontroluj()
        prvni.potvrdSmazani()
        // nová obrazovka bez obnoveného stavu se jen připojí k běhu
        val druhy = p.vm()
        assertEquals(FazeMazani.Maze, druhy.faze)
        p.j.mazani.smazaneVysledek = MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        p.j.mazani.prehledy[ROK] = MazaniVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        p.j.mazani.brana?.complete(Unit)
        assertEquals(FazeMazani.Nenacteno, druhy.faze)
        assertEquals(ProblemMazani.Neovereno, druhy.problem)
    }

    @Test
    fun zruseneMazaniNeuvizne() = testVm {
        val p = prostredi { j.mazani.smazVyjimka = CancellationException("zrušeno") }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        vm.potvrdSmazani()
        assertIs<FazeMazani.Kopie>(vm.faze)
        assertEquals(ProblemMazani.Prerusene, vm.problem)
    }

    /** Zrušený výběr umístění po „novém exportu“ nezaloží při dalším pokusu další. */
    @Test
    fun zrusenyVyberNezakladaDalsiExport() = testVm {
        val p = prostredi { j.mazani.navrhVysledek = MazaniVysledek.JinaVerzeFormatu }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        repeat(2) {
            vm.ulozKopii()
            vm.tok.pokracuj()
            vm.tok.launcherSpusten()
            vm.tok.umisteniVybrano(null)
            assertEquals(ProblemMazani.Neulozeno, vm.problem)
        }
        assertEquals(1, p.j.export.volani.count { it.startsWith("zalozRocni") })
    }

    /** Důvod staršího roku nejde přečíst: neutrální věta, odmítnutí FS se netvrdí. */
    @Test
    fun starsiRokBezPrehledu() = testVm {
        val p = prostredi {
            j.export.rokyVysledek = ExportVysledek.Ok(
                listOf(TestovaciTovarny.rokEvidence(rok = ROK - 1), TestovaciTovarny.rokEvidence(rok = ROK)),
            )
            j.mazani.prehledy[ROK] =
                MazaniVysledek.Ok(prehledMazani(prekazky = setOf(PrekazkaMazani.STARSI_ROK_NEJDE)))
            j.mazani.prehledy[ROK - 1] = MazaniVysledek.Chyba("X")
        }
        assertEquals(listOf(DuvodNelze.NejdrivStarsi(ROK - 1)), assertIs<FazeMazani.Nelze>(p.vm().faze).duvody)
    }

    @Test
    fun chybaPoProslemMazaniUkazeHotovo() = testVm {
        val p = prostredi {
            j.mazani.smazVysledek = MazaniVysledek.Chyba("X")
            j.mazani.smazProslo = true
        }
        val vm = p.vm()
        vm.ulozAZkontroluj()
        vm.potvrdSmazani()
        assertIs<FazeMazani.Hotovo>(vm.faze)
    }

    @Test
    fun dalsiRokSExportemSeMusiVytvoritZnovu() = testVm {
        val p = prostredi()
        val vm = p.vm()
        vm.ulozAZkontroluj()
        p.j.mazani.po = {
            p.j.export.rokyVysledek = ExportVysledek.Ok(
                listOf(TestovaciTovarny.rokEvidence(rok = ROK - 1, exporty = listOf(e(1)))),
            )
        }
        vm.potvrdSmazani()
        assertTrue(assertIs<FazeMazani.Hotovo>(vm.faze).exportyZnovu)
    }

    @Test
    fun zkusebniRezimNicNemaze() = testVm {
        val p = prostredi()
        val vypnute: MazaniPristup = MazaniVypnute
        assertEquals(MazaniVysledek.JenOvereni, vypnute.prehled(ROK))
        assertEquals(MazaniVysledek.JenOvereni, vypnute.navrh(1, ByteArray(0)))
        p.j.mazani.prehledy[ROK] = MazaniVysledek.JenOvereni
        val vm = p.vm()
        assertEquals(FazeMazani.Nenacteno, vm.faze)
        assertEquals(ProblemMazani.JenOvereni, vm.problem)
    }
}
