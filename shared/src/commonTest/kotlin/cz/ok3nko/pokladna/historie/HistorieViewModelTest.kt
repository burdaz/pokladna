package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.historie.FiltrHistorie
import cz.ok3nko.pokladna.jadro.historie.FiltrStavu
import cz.ok3nko.pokladna.jadro.historie.HistorieVysledek
import cz.ok3nko.pokladna.jadro.historie.HromadnyZasah
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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

    @Test
    fun strankovaniKurzorem() = testVm {
        val j = FakeJadro()
        for (i in 1L..70L) j.historie.radky += radek(i, cas = i)
        val v = vm(j)
        assertEquals(30, v.uiState.value.radky.size)
        assertTrue(v.uiState.value.maDalsi)
        assertEquals(70L, v.uiState.value.radky.first().id.hodnota)
        v.dalsiStranka()
        assertEquals(60, v.uiState.value.radky.size)
        v.dalsiStranka()
        val ids = v.uiState.value.radky.map { it.id.hodnota }
        assertEquals(70, ids.size)
        assertEquals(70, ids.toSet().size)
        assertEquals((70L downTo 1L).toList(), ids)
        assertFalse(v.uiState.value.maDalsi)
        val volani = j.historie.seznamVolani.size
        v.dalsiStranka() // konec: nic se nenačítá
        assertEquals(volani, j.historie.seznamVolani.size)
        assertNotNull(j.historie.seznamVolani[1].second)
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
        j.historie.vynucenySeznam = HistorieVysledek.Nenapojeno
        v.zkusitZnovu()
        assertEquals(ChybaHistorie.NENAPOJENO, v.uiState.value.chyba)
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
