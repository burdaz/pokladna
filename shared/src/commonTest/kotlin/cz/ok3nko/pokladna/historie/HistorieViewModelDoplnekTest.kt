package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.FiltrHistorie
import cz.ok3nko.pokladna.core.historie.FiltrStavu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Historie a Detail – doplněk k [HistorieViewModelTest] a [DetailViewModelTest] (docs/36 kap. 2.3, 4.3, 7 U3): filtry
 * všech čipů, obnova po `zmeny`, zavření DB a nová instance, hromadné zařazení, blokace `SYSTEMOVA`, chip R7.
 */
class HistorieViewModelDoplnekTest {
    private val sestaveni = SestaveniInfo(overeneProTest(true))

    private fun vm(j: FakeJadro, chip: ChipHistorie = ChipHistorie.VSE) =
        HistorieViewModel(FakeZdroj(j), chip, sestaveni)

    private fun fronta(odmitnute: Int = 0, blokace: Set<Blokace> = emptySet()) =
        StavFronty.POCATECNI.copy(prepocteno = true, odmitnute = odmitnute, blokace = blokace)

    // --- filtry ---

    @Test
    fun chipyMapujiNaFiltrCore() {
        assertEquals(FiltrHistorie(stav = FiltrStavu.VSE, typ = null), ChipHistorie.VSE.filtr())
        assertEquals(FiltrHistorie(stav = FiltrStavu.CEKA), ChipHistorie.CEKA.filtr())
        assertEquals(FiltrHistorie(stav = FiltrStavu.ODMITNUTO), ChipHistorie.ODMITNUTO.filtr())
        assertEquals(FiltrHistorie(stav = FiltrStavu.PRIJATO), ChipHistorie.PRIJATO.filtr())
        // Storna = typ, stav libovolný (i čekající nebo odmítnuté storno)
        assertEquals(FiltrHistorie(stav = FiltrStavu.VSE, typ = TypTrzby.STORNO), ChipHistorie.STORNA.filtr())
        // bez časového omezení (historie celá)
        assertTrue(ChipHistorie.entries.all { it.filtr().od == null && it.filtr().doExkl == null })
    }

    @Test
    fun vmPosilaFiltrKazdehoChipuOdZacatku() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        assertEquals(FiltrHistorie(), j.historie.seznamVolani.single().first)
        val ocekavano = mapOf(
            ChipHistorie.CEKA to FiltrHistorie(stav = FiltrStavu.CEKA),
            ChipHistorie.ODMITNUTO to FiltrHistorie(stav = FiltrStavu.ODMITNUTO),
            ChipHistorie.PRIJATO to FiltrHistorie(stav = FiltrStavu.PRIJATO),
            ChipHistorie.STORNA to FiltrHistorie(typ = TypTrzby.STORNO),
            ChipHistorie.VSE to FiltrHistorie(),
        )
        for ((chip, filtr) in ocekavano) {
            v.zmenChip(chip)
            val (f, kurzor, limit) = j.historie.seznamVolani.last()
            assertEquals(filtr, f, chip.name)
            // změna filtru začíná od první stránky
            assertNull(kurzor, chip.name)
            assertTrue(limit > 0, chip.name)
            assertEquals(chip, v.uiState.value.chip)
        }
        assertEquals(1 + ocekavano.size, j.historie.seznamVolani.size)
    }

    @Test
    fun stejnyChipNenacitaZnovu() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        v.zmenChip(ChipHistorie.VSE)
        assertEquals(1, j.historie.seznamVolani.size)
    }

    @Test
    fun zmenyObnoviSeznamSAktualnimFiltrem() = testVm {
        val j = FakeJadro()
        j.historie.radky += radek(1, typ = TypTrzby.STORNO)
        val v = vm(j)
        v.zmenChip(ChipHistorie.STORNA)
        assertEquals(1, v.uiState.value.radky.size)
        j.historie.radky += listOf(radek(2, typ = TypTrzby.STORNO), radek(3))
        j.historie.zmenyFlow.tryEmit(Unit)
        assertEquals(FiltrHistorie(typ = TypTrzby.STORNO), j.historie.seznamVolani.last().first)
        assertEquals(listOf(2L, 1L), v.uiState.value.radky.map { it.id.hodnota })
        assertEquals(ChipHistorie.STORNA, v.uiState.value.chip)
    }

    @Test
    fun vysledekStarehoChipuSeZahodi() = testVm {
        val j = FakeJadro()
        j.historie.radky += listOf(radek(1), radek(2, typ = TypTrzby.STORNO))
        val v = vm(j)
        assertEquals(2, v.uiState.value.radky.size)
        val staraBrana = CompletableDeferred<Unit>()
        val novaBrana = CompletableDeferred<Unit>()
        j.historie.branySeznamu[FiltrHistorie()] = staraBrana
        j.historie.branySeznamu[FiltrHistorie(typ = TypTrzby.STORNO)] = novaBrana
        // obnova po změně (čip VSE) se zdrží, mezitím obsluha přepne na Storna
        j.historie.zmenyFlow.tryEmit(Unit)
        v.zmenChip(ChipHistorie.STORNA)
        // obě čtení visí: staré (VSE) a nové (Storna)
        assertEquals(
            listOf(FiltrHistorie(), FiltrHistorie(), FiltrHistorie(typ = TypTrzby.STORNO)),
            j.historie.seznamVolani.map { it.first },
        )
        assertTrue(v.uiState.value.nacitani)
        // nové doběhne první, staré až po něm: jeho výsledek nesmí přepsat čip ani řádky
        novaBrana.complete(Unit)
        assertEquals(listOf(2L), v.uiState.value.radky.map { it.id.hodnota })
        staraBrana.complete(Unit)
        val st = v.uiState.value
        assertEquals(ChipHistorie.STORNA, st.chip)
        assertEquals(listOf(2L), st.radky.map { it.id.hodnota })
        assertFalse(st.nacitani)
    }

    @Test
    fun dalsiStrankaBezKurzoruNicNenacita() = testVm {
        val j = FakeJadro()
        j.historie.radky += radek(1)
        val v = vm(j)
        assertFalse(v.uiState.value.maDalsi)
        v.dalsiStranka()
        assertEquals(1, j.historie.seznamVolani.size)
        assertFalse(v.uiState.value.nacitaniDalsi)
    }

    // --- zavření DB a nová instance ---

    @Test
    fun zmenaChipuPriZavreneDbCekaAPoOtevreniNactePodleNoveho() = testVm {
        val stare = FakeJadro()
        stare.historie.radky += radek(1)
        val zdroj = FakeZdroj(stare)
        val v = HistorieViewModel(zdroj, ChipHistorie.VSE, sestaveni)
        stare.historie.zavriZmeny()
        zdroj.stavFlow.value = StavJadra.Otevira
        assertEquals(ChybaHistorie.CEKA_NA_DB, v.uiState.value.chyba)
        assertTrue(v.uiState.value.radky.isEmpty())
        v.zmenChip(ChipHistorie.ODMITNUTO)
        assertEquals(ChipHistorie.ODMITNUTO, v.uiState.value.chip)
        assertEquals(ChybaHistorie.CEKA_NA_DB, v.uiState.value.chyba)
        // Zkusit znovu bez jádra nic nedělá
        v.zkusitZnovu()
        assertEquals(1, stare.historie.seznamVolani.size)
        val novy = FakeJadro()
        novy.historie.radky += listOf(radek(2, stav = StavEet.ODMITNUTA), radek(3))
        zdroj.stavFlow.value = StavJadra.Otevreno(novy)
        assertEquals(FiltrHistorie(stav = FiltrStavu.ODMITNUTO), novy.historie.seznamVolani.single().first)
        assertNull(v.uiState.value.chyba)
        assertEquals(listOf(2L), v.uiState.value.radky.map { it.id.hodnota })
    }

    @Test
    fun frontaSePoZnovuotevreniCteZNoveInstance() = testVm {
        val stare = FakeJadro()
        stare.fronta.stavFlow.value = fronta(odmitnute = 3, blokace = setOf(Blokace.SYSTEMOVA))
        val zdroj = FakeZdroj(stare)
        val v = HistorieViewModel(zdroj, ChipHistorie.VSE, sestaveni)
        assertEquals(3, v.uiState.value.odmitnute)
        assertTrue(v.uiState.value.blokaceSystemova)
        zdroj.stavFlow.value = StavJadra.Otevira
        assertEquals(0, v.uiState.value.odmitnute)
        assertFalse(v.uiState.value.blokaceSystemova)
        val novy = FakeJadro()
        novy.fronta.stavFlow.value = fronta(odmitnute = 1)
        zdroj.stavFlow.value = StavJadra.Otevreno(novy)
        assertEquals(1, v.uiState.value.odmitnute)
        // stará instance už nic nemění
        stare.fronta.stavFlow.value = fronta(odmitnute = 9, blokace = setOf(Blokace.SYSTEMOVA))
        assertEquals(1, v.uiState.value.odmitnute)
        assertFalse(v.uiState.value.blokaceSystemova)
    }

    // --- hromadné zařazení ---

    @Test
    fun hromadneVysledkySPoctem() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 4)
        val v = vm(j)
        val ocekavano = listOf(
            HromadnyZasah(4, ZasahVysledek.Ok) to ZpravaHistorie.VseZarazeno(4),
            HromadnyZasah(0, ZasahVysledek.NeniCo) to ZpravaHistorie.NicKZarazeni,
            HromadnyZasah(3, ZasahVysledek.Chyba("X")) to ZpravaHistorie.ZarazeniCastecne(3),
            HromadnyZasah(1, ZasahVysledek.Zavreno) to ZpravaHistorie.ZarazeniCastecne(1),
            HromadnyZasah(0, ZasahVysledek.Zavreno) to ZpravaHistorie.ZarazeniSelhalo,
            HromadnyZasah(0, ZasahVysledek.NelzeUvolnit) to ZpravaHistorie.ZarazeniSelhalo,
        )
        for ((zasah, zprava) in ocekavano) {
            j.historie.vseVysledek = zasah
            v.otevriDialogVse()
            assertTrue(v.uiState.value.dialogVse)
            v.potvrditVse()
            assertEquals(zprava, v.uiState.value.zprava, zasah.toString())
            assertFalse(v.uiState.value.dialogVse)
            assertFalse(v.uiState.value.bezi)
            v.zavriZpravu()
        }
        assertEquals(ocekavano.size, j.historie.pocetVse)
    }

    @Test
    fun hromadnePriZavreneDbNicNevola() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 2)
        val zdroj = FakeZdroj(j)
        val v = HistorieViewModel(zdroj, ChipHistorie.VSE, sestaveni)
        v.otevriDialogVse()
        zdroj.stavFlow.value = StavJadra.Otevira
        v.potvrditVse()
        assertFalse(v.uiState.value.dialogVse)
        assertEquals(0, j.historie.pocetVse)
        v.uvolnitBlokaci(Blokace.SYSTEMOVA)
        assertTrue(j.fronta.uvolnene.isEmpty())
    }

    // --- blokace SYSTEMOVA po opakovaném kódu ---

    @Test
    fun opakovanyKodBlokaceSystemovaViditelnaAUvolnitelnaIPoOdmitnutiZnovu() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 2)
        j.historie.vseVysledek = HromadnyZasah(2, ZasahVysledek.Ok)
        // FS obě znovu odmítne stejným kódem: odmítnuté se vrátí a fronta zablokuje SYSTEMOVA
        j.historie.poVse = { j.fronta.stavFlow.value = fronta(odmitnute = 2, blokace = setOf(Blokace.SYSTEMOVA)) }
        val v = vm(j)
        assertFalse(v.uiState.value.blokaceSystemova)
        v.otevriDialogVse()
        v.potvrditVse()
        var st = v.uiState.value
        assertTrue(st.blokaceSystemova)
        assertEquals(2, st.odmitnute)
        assertEquals(ZpravaHistorie.VseZarazeno(2), st.zprava)
        // uvolnění jde jen na SYSTEMOVA, které obrazovka předá core
        j.fronta.vysledekZasahu = ZasahVysledek.Ok
        v.uvolnitBlokaci(Blokace.SYSTEMOVA)
        assertEquals(listOf(Blokace.SYSTEMOVA), j.fronta.uvolnene)
        assertEquals(ZpravaHistorie.BlokaceUvolnena, v.uiState.value.zprava)
        j.fronta.stavFlow.value = fronta(odmitnute = 2)
        st = v.uiState.value
        assertFalse(st.blokaceSystemova)
        assertEquals(2, st.odmitnute)
    }

    @Test
    fun jinaBlokaceNeniSystemova() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(blokace = Blokace.entries.toSet() - Blokace.SYSTEMOVA)
        assertFalse(vm(j).uiState.value.blokaceSystemova)
        j.fronta.stavFlow.value = fronta(blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT, Blokace.SYSTEMOVA))
        assertTrue(vm(j).uiState.value.blokaceSystemova)
    }

    @Test
    fun uvolneniVsechVysledku() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        val ocekavano = listOf(
            ZasahVysledek.Ok to ZpravaHistorie.BlokaceUvolnena,
            // nic k uvolnění (mezitím uvolněno jinde) = cíl splněn
            ZasahVysledek.NeniCo to ZpravaHistorie.BlokaceUvolnena,
            ZasahVysledek.Zavreno to ZpravaHistorie.UvolneniSelhalo,
            ZasahVysledek.Chyba("X") to ZpravaHistorie.UvolneniSelhalo,
            ZasahVysledek.NelzeUvolnit to ZpravaHistorie.UvolneniSelhalo,
        )
        for ((vysledek, zprava) in ocekavano) {
            j.fronta.vysledekZasahu = vysledek
            v.uvolnitBlokaci(Blokace.SYSTEMOVA)
            assertEquals(zprava, v.uiState.value.zprava, vysledek.toString())
            assertFalse(v.uiState.value.bezi)
        }
        assertEquals(ocekavano.size, j.fronta.uvolnene.size)
    }

    // --- chip řádku (R7 lhůty, F5 čas v budoucnosti) ---

    @Test
    fun chipRadkuPriorityStavuPredLhutouABudoucnosti() {
        // potvrzená a odmítnutá mají vlastní chip bez ohledu na lhůtu a čas v budoucnosti
        for (lhuta in listOf(null, Lhuta.OK, Lhuta.VAROVANI_24H, Lhuta.KRITICKE_48H)) {
            for (budoucnost in listOf(false, true)) {
                assertEquals(DruhChipu.POTVRZENO, druhChipu(StavEet.POTVRZENA, lhuta, budoucnost))
                assertEquals(DruhChipu.ODMITNUTO, druhChipu(StavEet.ODMITNUTA, lhuta, budoucnost))
                // čekající v budoucnosti má přednost i před kritickou lhůtou
                if (budoucnost) assertEquals(DruhChipu.CEKA_BUDOUCNOST, druhChipu(StavEet.CEKA, lhuta, true))
            }
        }
        assertEquals(DruhChipu.CEKA, druhChipu(StavEet.CEKA, null, false))
        assertEquals(DruhChipu.CEKA, druhChipu(StavEet.CEKA, Lhuta.OK, false))
    }

    // --- Detail: zavření DB, blokace, storno ---

    @Test
    fun detailPriZavreniDbPonechaSnimekACekaNaDb() = testVm {
        val j = FakeJadro()
        val potvrzena = StavEetTrzby.Potvrzena("POK", 1, emptyList())
        j.historie.detaily[5] = detail(radek(5), potvrzena)
        j.fronta.trzba(5).value = StavEetTrzby.Ceka(0, null, null, null, false, null, Lhuta.OK, false)
        val zdroj = FakeZdroj(j)
        val v = DetailViewModel(5, zdroj, sestaveni)
        assertTrue(v.uiState.value.eet is StavEetTrzby.Ceka)
        zdroj.stavFlow.value = StavJadra.Otevira
        val st = v.uiState.value
        assertEquals(ChybaHistorie.CEKA_NA_DB, st.chyba)
        assertNotNull(st.detail)
        // živý stav není k dispozici: ukáže se snímek z detailu, ne „Neexistuje“
        assertEquals(potvrzena, st.eet)
        assertNull(st.blokace)
        // bez jádra „Zařadit znovu“ ani Zkusit znovu nic nevolá
        v.potvrditZnovu()
        v.zkusitZnovu()
        assertTrue(j.fronta.znovuZarazene.isEmpty())
        assertEquals(1, j.historie.pocetDetailu)
    }

    @Test
    fun detailUkazeHlavniBlokaciFronty() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5, stav = StavEet.CEKA))
        val v = DetailViewModel(5, FakeZdroj(j), sestaveni)
        assertNull(v.uiState.value.blokace)
        j.fronta.stavFlow.value = fronta(blokace = setOf(Blokace.SYSTEMOVA, Blokace.CERTIFIKAT_ODMITNUT))
        assertEquals(Blokace.CERTIFIKAT_ODMITNUT, v.uiState.value.blokace)
    }

    @Test
    fun odmitnutaPlneVracenaNenabidneStornoAniVarovani() = testVm {
        val j = FakeJadro()
        val odm = StavEetTrzby.Odmitnuta(7, null, Lhuta.OK)
        j.historie.detaily[5] = detail(radek(5, stav = StavEet.ODMITNUTA), odm, zbytek = Halere(0))
        j.fronta.trzba(5).value = odm
        val v = DetailViewModel(5, FakeZdroj(j), sestaveni)
        val u = mutableListOf<UdalostDetailu>()
        backgroundScope.launch { v.udalosti.collect { u += it } }
        v.otevriStorno()
        assertFalse(v.uiState.value.dialogStorno)
        assertTrue(u.isEmpty())
        // Zařadit znovu u odmítnuté zůstává
        v.otevriZnovu()
        assertTrue(v.uiState.value.dialogZnovu)
    }
}
