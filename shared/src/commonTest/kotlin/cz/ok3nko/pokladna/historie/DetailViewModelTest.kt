package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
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
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DetailViewModelTest {
    private val odmitnuta = StavEetTrzby.Odmitnuta(7, null, Lhuta.OK)

    private fun jadroSOdmitnutou(): FakeJadro {
        val j = FakeJadro()
        val r = radek(5, stav = StavEet.ODMITNUTA)
        j.historie.detaily[5] = detail(r, odmitnuta)
        j.fronta.trzba(5).value = odmitnuta
        return j
    }

    private fun vm(j: FakeJadro) = DetailViewModel(5, FakeZdroj(j), SestaveniInfo(overeneProTest(true)))

    @Test
    fun nactePoDetailAEetZiva() = testVm {
        val v = vm(jadroSOdmitnutou())
        val st = v.uiState.value
        assertFalse(st.nacitani)
        assertNotNull(st.detail)
        assertEquals(odmitnuta, st.eet)
        assertTrue(st.odmitnuta)
    }

    @Test
    fun transactionIdSeCteZOdmitnuteTrzby() = testVm {
        val j = jadroSOdmitnutou()
        val stav = StavEetTrzby.Odmitnuta(7, null, Lhuta.OK, transactionId = "tx-2")
        j.historie.detaily[5] = detail(radek(5, stav = StavEet.ODMITNUTA), stav)
        j.fronta.trzba(5).value = stav
        assertEquals("tx-2", vm(j).uiState.value.transactionId)
    }

    @Test
    fun transactionIdMimoOdmitnutouTrzbuNeni() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5), StavEetTrzby.Potvrzena("POK", 1, emptyList()))
        j.fronta.trzba(5).value = StavEetTrzby.Potvrzena("POK", 1, emptyList())
        assertNull(vm(j).uiState.value.transactionId)
    }

    @Test
    fun zmenyPoZavreniDbSeVmPrihlasiKNoveInstanciJadra() = testVm {
        val stare = jadroSOdmitnutou()
        val zdroj = FakeZdroj(stare)
        val v = DetailViewModel(5, zdroj, SestaveniInfo(overeneProTest(true)))
        assertNotNull(v.uiState.value.detail)
        stare.historie.zavriZmeny()
        val novy = FakeJadro()
        novy.historie.detaily[5] = detail(radek(5, celkem = 7_000), StavEetTrzby.Potvrzena("P", 1, emptyList()))
        zdroj.stavFlow.value = StavJadra.Otevira
        zdroj.stavFlow.value = StavJadra.Otevreno(novy)
        assertEquals(7_000L, v.uiState.value.detail?.radek?.celkem?.hodnota)
        // změna v nové instanci se načte
        novy.historie.detaily[5] = detail(radek(5, celkem = 9_000), StavEetTrzby.Potvrzena("P", 1, emptyList()))
        novy.historie.zmenyFlow.tryEmit(Unit)
        assertEquals(9_000L, v.uiState.value.detail?.radek?.celkem?.hodnota)
    }

    @Test
    fun smazanaTrzbaPriTicheObnoveZmizi() = testVm {
        val j = jadroSOdmitnutou()
        val v = vm(j)
        assertNotNull(v.uiState.value.detail)
        // roční mazání: tržba v evidenci není, snímek nesmí zůstat na obrazovce
        j.historie.detaily.remove(5)
        j.historie.zmenyFlow.tryEmit(Unit)
        assertNull(v.uiState.value.detail)
        assertEquals(ChybaHistorie.NENALEZENO, v.uiState.value.chyba)
    }

    @Test
    fun odmitnutaBezKoduZustaneNull() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5, stav = StavEet.ODMITNUTA), StavEetTrzby.Odmitnuta(null, null, Lhuta.OK))
        j.fronta.trzba(5).value = StavEetTrzby.Odmitnuta(null, null, Lhuta.VAROVANI_24H)
        val e = vm(j).uiState.value.eet
        assertTrue(e is StavEetTrzby.Odmitnuta && e.kod == null && e.lhuta == Lhuta.VAROVANI_24H)
    }

    @Test
    fun zivyStavSePrepise() = testVm {
        val j = jadroSOdmitnutou()
        val v = vm(j)
        j.fronta.trzba(5).value = StavEetTrzby.Ceka(0, null, null, null, false, null, Lhuta.OK, false)
        assertFalse(v.uiState.value.odmitnuta)
        j.fronta.trzba(5).value = StavEetTrzby.Potvrzena("pok-1", 1_800_000_100L, emptyList())
        assertTrue(v.uiState.value.eet is StavEetTrzby.Potvrzena)
    }

    @Test
    fun znovuZaraditVetve() = testVm {
        val j = jadroSOdmitnutou()
        val v = vm(j)
        v.otevriZnovu()
        assertTrue(v.uiState.value.dialogZnovu)
        v.zavriZnovu()
        assertFalse(v.uiState.value.dialogZnovu)
        assertTrue(j.fronta.znovuZarazene.isEmpty())

        val vetve = mapOf(
            ZasahVysledek.Ok to ZpravaDetailu.ZARAZENO,
            ZasahVysledek.NeniCo to ZpravaDetailu.NENI_ODMITNUTA,
            ZasahVysledek.Zavreno to ZpravaDetailu.ZAVRENO,
            ZasahVysledek.Chyba("X") to ZpravaDetailu.SELHALO,
            ZasahVysledek.NelzeUvolnit to ZpravaDetailu.SELHALO,
        )
        for ((vysledek, zprava) in vetve) {
            j.fronta.vysledekZnovu = vysledek
            v.otevriZnovu()
            v.potvrditZnovu()
            assertEquals(zprava, v.uiState.value.zprava)
            assertFalse(v.uiState.value.dialogZnovu)
            assertFalse(v.uiState.value.bezi)
            v.zavriZpravu()
            assertNull(v.uiState.value.zprava)
        }
        assertEquals(vetve.size, j.fronta.znovuZarazene.size)
        assertTrue(j.fronta.znovuZarazene.all { it == TrzbaId(5) })
    }

    @Test
    fun znovuNejdeUNeodmitnute() = testVm {
        val j = jadroSOdmitnutou()
        j.fronta.trzba(5).value = StavEetTrzby.Potvrzena("pok", 1L, emptyList())
        val v = vm(j)
        v.otevriZnovu()
        assertFalse(v.uiState.value.dialogZnovu)
    }

    @Test
    fun dvojiTukJeJednoVolani() = testVm {
        val j = jadroSOdmitnutou()
        j.fronta.vysledekZnovu = ZasahVysledek.Ok
        val brana = CompletableDeferred<Unit>()
        j.fronta.branaZnovu = brana
        val v = vm(j)
        v.otevriZnovu()
        v.potvrditZnovu()
        assertTrue(v.uiState.value.bezi)
        v.otevriZnovu() // za běhu se dialog znovu neotevře
        assertFalse(v.uiState.value.dialogZnovu)
        v.potvrditZnovu()
        assertEquals(1, j.fronta.znovuZarazene.size)
        brana.complete(Unit)
        assertFalse(v.uiState.value.bezi)
        assertEquals(1, j.fronta.znovuZarazene.size)
    }

    @Test
    fun chybyDetailu() = testVm {
        val j = jadroSOdmitnutou()
        j.historie.vynucenyDetail = HistorieVysledek.NeniTrzba
        val v = vm(j)
        assertEquals(ChybaHistorie.NENALEZENO, v.uiState.value.chyba)
        j.historie.vynucenyDetail = HistorieVysledek.Chyba("X")
        v.zkusitZnovu()
        assertEquals(ChybaHistorie.CHYBA, v.uiState.value.chyba)
        j.historie.vynucenyDetail = HistorieVysledek.Zavreno
        v.zkusitZnovu()
        assertEquals(ChybaHistorie.CEKA_NA_DB, v.uiState.value.chyba)
        j.historie.vynucenyDetail = null
        v.zkusitZnovu()
        assertNull(v.uiState.value.chyba)
        assertNotNull(v.uiState.value.detail)
    }

    @Test
    fun tichaObnovaPoChyceNezahodiDetail() = testVm {
        val j = jadroSOdmitnutou()
        val v = vm(j)
        j.historie.vynucenyDetail = HistorieVysledek.Chyba("X")
        j.historie.zmenyFlow.tryEmit(Unit)
        assertNotNull(v.uiState.value.detail)
    }

    private fun TestScope.udalosti(v: DetailViewModel): MutableList<UdalostDetailu> {
        val u = mutableListOf<UdalostDetailu>()
        backgroundScope.launch { v.udalosti.collect { u += it } }
        return u
    }

    @Test
    fun stornoOdmitnuteNejdriVarovaniAPrestoVedeNaStorno() = testVm {
        val v = vm(jadroSOdmitnutou())
        val u = udalosti(v)
        v.otevriStorno()
        assertTrue(v.uiState.value.dialogStorno)
        assertTrue(u.isEmpty())
        v.zavriStorno()
        assertFalse(v.uiState.value.dialogStorno)
        assertTrue(u.isEmpty())
        v.otevriStorno()
        v.pokracovatStorno()
        assertFalse(v.uiState.value.dialogStorno)
        assertEquals(listOf<UdalostDetailu>(UdalostDetailu.Storno), u)
    }

    @Test
    fun varovaniOdmitnuteVedePrimarneKZarazeniZnovu() = testVm {
        val j = jadroSOdmitnutou()
        val v = vm(j)
        val u = udalosti(v)
        v.otevriStorno()
        v.zaraditMisto()
        assertFalse(v.uiState.value.dialogStorno)
        assertTrue(v.uiState.value.dialogZnovu)
        assertTrue(u.isEmpty())
        v.potvrditZnovu()
        assertEquals(listOf(TrzbaId(5)), j.fronta.znovuZarazene)
    }

    @Test
    fun stornoPrijateTrzbyJdeRovnoNaStorno() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5), StavEetTrzby.Potvrzena("POK", 1, emptyList()))
        val v = vm(j)
        val u = udalosti(v)
        v.otevriStorno()
        assertFalse(v.uiState.value.dialogStorno)
        assertEquals(listOf<UdalostDetailu>(UdalostDetailu.Storno), u)
    }

    @Test
    fun plneVraceneAStornoNemajiStorno() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5), StavEetTrzby.Potvrzena("POK", 1, emptyList()), zbytek = Halere(0))
        val v = vm(j)
        val u = udalosti(v)
        v.otevriStorno()
        assertTrue(u.isEmpty())
        assertFalse(v.uiState.value.detail!!.lzeStornovat)
        j.historie.detaily[5] = detail(radek(5, typ = TypTrzby.STORNO), StavEetTrzby.Potvrzena("POK", 1, emptyList()))
        v.zkusitZnovu()
        v.otevriStorno()
        assertTrue(u.isEmpty())
        assertFalse(v.uiState.value.detail!!.lzeStornovat)
    }

    @Test
    fun jadroNebezi() = testVm {
        val v = DetailViewModel(5, FakeZdroj(), SestaveniInfo(overeneProTest(true)))
        assertEquals(ChybaHistorie.CEKA_NA_DB, v.uiState.value.chyba)
    }
}
