package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.FiltrHistorie
import cz.ok3nko.pokladna.core.historie.FiltrStavu
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistorieViewModelTest {
    private fun vm(j: FakeJadro, chip: ChipHistorie = ChipHistorie.VSE) =
        HistorieViewModel(FakeZdroj(j), chip, SestaveniInfo(overeneProTest(true)))

    private fun fronta(odmitnute: Int = 0, blokace: Set<Blokace> = emptySet()) =
        StavFronty.POCATECNI.copy(prepocteno = true, odmitnute = odmitnute, blokace = blokace)

    @Test
    fun seznamOdNejnovejsi() = testVm {
        val j = FakeJadro()
        j.historie.radky += listOf(radek(1, cas = 100), radek(3, cas = 300), radek(2, cas = 200))
        val st = vm(j).uiState.value
        assertEquals(listOf(3L, 2L, 1L), st.radky.map { it.id.hodnota })
        assertFalse(st.nacitani)
        assertNull(st.chyba)
        assertFalse(st.maDalsi)
    }

    @Test
    fun prazdnyStav() = testVm {
        val st = vm(FakeJadro()).uiState.value
        assertTrue(st.radky.isEmpty())
        assertFalse(st.nacitani)
        assertNull(st.chyba)
    }

    @Test
    fun filtryPosilajiSpravnyFiltr() = testVm {
        val j = FakeJadro()
        j.historie.radky += listOf(
            radek(1, stav = StavEet.CEKA),
            radek(2, stav = StavEet.ODMITNUTA),
            radek(3, stav = StavEet.POTVRZENA),
            radek(4, typ = TypTrzby.STORNO, stav = StavEet.CEKA),
        )
        val v = vm(j)
        v.zmenChip(ChipHistorie.CEKA)
        assertEquals(FiltrHistorie(stav = FiltrStavu.CEKA), j.historie.seznamVolani.last().first)
        assertEquals(setOf(1L, 4L), v.uiState.value.radky.map { it.id.hodnota }.toSet())
        v.zmenChip(ChipHistorie.ODMITNUTO)
        assertEquals(listOf(2L), v.uiState.value.radky.map { it.id.hodnota })
        v.zmenChip(ChipHistorie.PRIJATO)
        assertEquals(listOf(3L), v.uiState.value.radky.map { it.id.hodnota })
        v.zmenChip(ChipHistorie.STORNA)
        assertEquals(FiltrHistorie(typ = TypTrzby.STORNO), j.historie.seznamVolani.last().first)
        assertEquals(listOf(4L), v.uiState.value.radky.map { it.id.hodnota })
        assertEquals(ChipHistorie.STORNA, v.uiState.value.chip)
        v.zmenChip(ChipHistorie.VSE)
        assertEquals(4, v.uiState.value.radky.size)
    }

    @Test
    fun pocatecniChipSeUplatniHned() = testVm {
        val j = FakeJadro()
        j.historie.radky += listOf(radek(1, stav = StavEet.CEKA), radek(2, stav = StavEet.ODMITNUTA))
        val st = vm(j, ChipHistorie.ODMITNUTO).uiState.value
        assertEquals(ChipHistorie.ODMITNUTO, st.chip)
        assertEquals(listOf(2L), st.radky.map { it.id.hodnota })
    }

    // Stránkování kurzorem se tu netestuje: `KurzorHistorie` má v `core` interní konstruktor a `TestovaciTovarny`
    // pro něj nemá továrnu (požadavek na core); stránkování pokrývá `HistorieTest` v `core`.

    @Test
    fun zmenyPoZavreniDbSeVmPrihlasiKNoveInstanciJadra() = testVm {
        val stare = FakeJadro()
        stare.historie.radky += radek(1)
        val zdroj = FakeZdroj(stare)
        val v = HistorieViewModel(zdroj, ChipHistorie.VSE, SestaveniInfo(overeneProTest(true)))
        assertEquals(1, v.uiState.value.radky.size)
        // DB se zavřela: tok `zmeny` skončí, nic se nenačítá, VM zůstává u posledních dat
        stare.historie.zavriZmeny()
        val novy = FakeJadro()
        novy.historie.radky += listOf(radek(1), radek(2))
        zdroj.stavFlow.value = StavJadra.Otevira
        zdroj.stavFlow.value = StavJadra.Otevreno(novy)
        assertEquals(2, v.uiState.value.radky.size)
        // změna v nové instanci se zase načte; ve staré už ne
        novy.historie.radky += radek(3)
        novy.historie.zmenyFlow.tryEmit(Unit)
        assertEquals(3, v.uiState.value.radky.size)
        stare.historie.radky += radek(9)
        stare.historie.zmenyFlow.tryEmit(Unit)
        assertEquals(3, v.uiState.value.radky.size)
    }

    @Test
    fun chipRadkuOdpovidaLhuteAFutureMaVlastniDruh() {
        assertEquals(DruhChipu.CEKA, druhChipu(StavEet.CEKA, Lhuta.OK, false))
        assertEquals(DruhChipu.CEKA_24H, druhChipu(StavEet.CEKA, Lhuta.VAROVANI_24H, false))
        assertEquals(DruhChipu.CEKA_48H, druhChipu(StavEet.CEKA, Lhuta.KRITICKE_48H, false))
        // čas v budoucnosti (core: lhuta VAROVANI_24H) není „přes 24 h“
        assertEquals(DruhChipu.CEKA_BUDOUCNOST, druhChipu(StavEet.CEKA, Lhuta.VAROVANI_24H, true))
        assertEquals(DruhChipu.POTVRZENO, druhChipu(StavEet.POTVRZENA, null, false))
        assertEquals(DruhChipu.ODMITNUTO, druhChipu(StavEet.ODMITNUTA, Lhuta.KRITICKE_48H, false))
    }

    @Test
    fun hromadneChybaPoCommituUkazeSkutecnyPocet() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 3)
        j.historie.vseVysledek = HromadnyZasah(2, ZasahVysledek.Chyba("X"))
        val v = vm(j)
        v.potvrditVse()
        assertEquals(ZpravaHistorie.ZarazeniCastecne(2), v.uiState.value.zprava)
    }

    @Test
    fun chybyCteni() = testVm {
        val j = FakeJadro()
        j.historie.vynucenySeznam = HistorieVysledek.Chyba("X")
        val v = vm(j)
        assertEquals(ChybaHistorie.CHYBA, v.uiState.value.chyba)
        j.historie.vynucenySeznam = HistorieVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        v.zkusitZnovu()
        assertEquals(ChybaHistorie.CHYBA, v.uiState.value.chyba)
        j.historie.vynucenySeznam = HistorieVysledek.Zavreno
        v.zkusitZnovu()
        assertEquals(ChybaHistorie.CEKA_NA_DB, v.uiState.value.chyba)
        j.historie.vynucenySeznam = HistorieVysledek.NeniTrzba
        v.zkusitZnovu()
        assertEquals(ChybaHistorie.NENALEZENO, v.uiState.value.chyba)
        // po opravě „Zkusit znovu“ ukáže data
        j.historie.vynucenySeznam = null
        j.historie.radky += radek(1)
        v.zkusitZnovu()
        assertNull(v.uiState.value.chyba)
        assertEquals(1, v.uiState.value.radky.size)
    }

    @Test
    fun jadroNebezi() = testVm {
        val v = HistorieViewModel(FakeZdroj(), ChipHistorie.VSE, SestaveniInfo(overeneProTest(true)))
        assertEquals(ChybaHistorie.CEKA_NA_DB, v.uiState.value.chyba)
    }

    @Test
    fun signalZmenyObnoviSeznam() = testVm {
        val j = FakeJadro()
        j.historie.radky += radek(1)
        val v = vm(j)
        assertEquals(1, v.uiState.value.radky.size)
        j.historie.radky += radek(2)
        j.historie.zmenyFlow.tryEmit(Unit)
        assertEquals(2, v.uiState.value.radky.size)
    }

    @Test
    fun hromadneDialogJenKdyzJsouOdmitnute() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        v.otevriDialogVse()
        assertFalse(v.uiState.value.dialogVse)
        j.fronta.stavFlow.value = fronta(odmitnute = 3)
        assertEquals(3, v.uiState.value.odmitnute)
        v.otevriDialogVse()
        assertTrue(v.uiState.value.dialogVse)
        v.zavriDialogVse()
        assertFalse(v.uiState.value.dialogVse)
        assertEquals(0, j.historie.pocetVse)
    }

    @Test
    fun hromadneZaraditAOpakovaneOdmitnutiVedeKBlokaciSystemova() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 2)
        j.historie.vseVysledek = HromadnyZasah(2, ZasahVysledek.Ok)
        // FS opakovaně odmítne (kód 2, 3, 7): fronta ohlásí blokaci SYSTEMOVA
        j.historie.poVse = { j.fronta.stavFlow.value = fronta(odmitnute = 0, blokace = setOf(Blokace.SYSTEMOVA)) }
        val v = vm(j)
        v.otevriDialogVse()
        v.potvrditVse()
        val st = v.uiState.value
        assertFalse(st.dialogVse)
        assertEquals(ZpravaHistorie.VseZarazeno(2), st.zprava)
        assertTrue(st.blokaceSystemova)
        assertFalse(st.bezi)
        // uvolnění blokace
        v.uvolnitBlokaci(Blokace.SYSTEMOVA)
        assertEquals(listOf(Blokace.SYSTEMOVA), j.fronta.uvolnene)
        assertEquals(ZpravaHistorie.BlokaceUvolnena, v.uiState.value.zprava)
        j.fronta.stavFlow.value = fronta()
        assertFalse(v.uiState.value.blokaceSystemova)
    }

    @Test
    fun uvolneniSelhalo() = testVm {
        val j = FakeJadro()
        j.fronta.vysledekZasahu = ZasahVysledek.NelzeUvolnit
        val v = vm(j)
        v.uvolnitBlokaci(Blokace.SYSTEMOVA)
        assertEquals(ZpravaHistorie.UvolneniSelhalo, v.uiState.value.zprava)
    }

    @Test
    fun hromadneVysledky() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 1)
        val v = vm(j)
        j.historie.vseVysledek = HromadnyZasah(0, ZasahVysledek.NeniCo)
        v.potvrditVse()
        assertEquals(ZpravaHistorie.NicKZarazeni, v.uiState.value.zprava)
        j.historie.vseVysledek = HromadnyZasah(0, ZasahVysledek.Zavreno)
        v.potvrditVse()
        assertEquals(ZpravaHistorie.ZarazeniSelhalo, v.uiState.value.zprava)
        j.historie.vseVysledek = HromadnyZasah(0, ZasahVysledek.Chyba("X"))
        v.potvrditVse()
        assertEquals(ZpravaHistorie.ZarazeniSelhalo, v.uiState.value.zprava)
        v.zavriZpravu()
        assertNull(v.uiState.value.zprava)
    }

    @Test
    fun dvojiTukHromadneJeJednoVolani() = testVm {
        val j = FakeJadro()
        j.fronta.stavFlow.value = fronta(odmitnute = 2)
        j.historie.vseVysledek = HromadnyZasah(2, ZasahVysledek.Ok)
        val brana = CompletableDeferred<Unit>()
        j.historie.branaVse = brana
        val v = vm(j)
        v.potvrditVse()
        assertTrue(v.uiState.value.bezi)
        v.otevriDialogVse() // za běhu se dialog neotevře
        assertFalse(v.uiState.value.dialogVse)
        v.potvrditVse()
        assertEquals(1, j.historie.pocetVse)
        brana.complete(Unit)
        assertFalse(v.uiState.value.bezi)
        assertEquals(1, j.historie.pocetVse)
    }

    @Test
    fun odmitnuteSeBereZFronty() = testVm {
        val j = FakeJadro()
        val v = vm(j)
        assertEquals(0, v.uiState.value.odmitnute)
        j.fronta.stavFlow.value = fronta(odmitnute = 5)
        assertEquals(5, v.uiState.value.odmitnute)
    }
}
