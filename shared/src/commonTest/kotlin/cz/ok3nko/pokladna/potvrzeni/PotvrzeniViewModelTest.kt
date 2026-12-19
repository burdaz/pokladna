package cz.ok3nko.pokladna.potvrzeni

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PotvrzeniViewModelTest {
    private fun ceka(
        pokusu: Int = 1,
        lhuta: Lhuta = Lhuta.OK,
        odesilaSe: Boolean = false,
        opakovana8: Boolean = false,
        dalsi: Long? = 1_800_000_100,
    ) = StavEetTrzby.Ceka(pokusu, null, null, null, odesilaSe, dalsi, lhuta, opakovana8)

    private val fronta0 = StavFronty.POCATECNI

    // --- priorita řádků ---

    @Test
    fun prioritaRadku() {
        val blok = fronta0.copy(blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT, Blokace.PODPIS))
        val r1 = radekEet(ceka(lhuta = Lhuta.KRITICKE_48H, odesilaSe = true), blok, true)
        assertEquals(Blokace.PODPIS, assertIs<RadekEet.ZablokovanoFrontou>(r1).blokace)
        assertEquals(
            RadekEet.Neodeslano48h,
            radekEet(ceka(lhuta = Lhuta.KRITICKE_48H, odesilaSe = true), fronta0, true),
        )
        // vypnutá fronta bez blokace: text nesmí tvrdit „odesílá se dál“
        assertEquals(
            RadekEet.Neodeslano48hStoji,
            radekEet(
                ceka(lhuta = Lhuta.KRITICKE_48H),
                fronta0.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.CHYBA)),
                true,
            ),
        )
        assertEquals(
            RadekEet.Neodeslano24h,
            radekEet(ceka(lhuta = Lhuta.VAROVANI_24H, odesilaSe = true), fronta0, true),
        )
        assertEquals(RadekEet.OdesilaSe, radekEet(ceka(odesilaSe = true, pokusu = 0), fronta0, true))
        assertEquals(RadekEet.CekaBezPokusu, radekEet(ceka(pokusu = 0), fronta0, true))
        assertIs<RadekEet.Ceka>(radekEet(ceka(), fronta0, true))
        assertEquals(UrovenRadku.CERVENA, r1.uroven)
    }

    @Test
    fun blokacePrebijiJenCekajiciTrzbu() {
        val blok = fronta0.copy(blokace = setOf(Blokace.PODPIS))
        assertIs<RadekEet.Potvrzena>(radekEet(StavEetTrzby.Potvrzena("ab12ff", 1, emptyList()), blok, true))
        assertIs<RadekEet.Odmitnuta>(radekEet(StavEetTrzby.Odmitnuta(6, null, Lhuta.OK), blok, true))
    }

    @Test
    fun odmitnutaKodNullAZnovuNeprojde() {
        val bezKodu = radekEet(StavEetTrzby.Odmitnuta(null, null, Lhuta.VAROVANI_24H), fronta0, false)
        assertEquals(null, assertIs<RadekEet.Odmitnuta>(bezKodu).kod)
        assertFalse(bezKodu.znovuNeprojde)
        listOf(2, 3, 6, 7).forEach {
            val r = assertIs<RadekEet.Odmitnuta>(radekEet(StavEetTrzby.Odmitnuta(it, null, Lhuta.OK), fronta0, false))
            assertTrue(r.znovuNeprojde, "kód $it")
        }
        assertFalse(
            assertIs<RadekEet.Odmitnuta>(
                radekEet(StavEetTrzby.Odmitnuta(4, null, Lhuta.OK), fronta0, false),
            ).znovuNeprojde,
        )
    }

    @Test
    fun playgroundJePrijatoTestAProdukceMaPok() {
        assertTrue(
            assertIs<RadekEet.Potvrzena>(radekEet(StavEetTrzby.Potvrzena("p", 1, emptyList()), fronta0, true)).test,
        )
        assertFalse(
            assertIs<RadekEet.Potvrzena>(radekEet(StavEetTrzby.Potvrzena("p", 1, emptyList()), fronta0, false)).test,
        )
    }

    // --- ViewModel ---

    private class S(val vm: PotvrzeniViewModel, val relace: ProdejRelace, val jadro: FakeJadro)

    private fun TestScope.sestav(
        id: Long = 1,
        jadro: FakeJadro = FakeJadro(),
        prodat: Boolean = true,
        ladici: Boolean = true,
    ): S {
        val zdroj = FakeZdroj(jadro)
        val relace = ProdejRelace(zdroj, backgroundScope)
        if (prodat) {
            jadro.prodej.prodej = ProdejVysledek.Ok(hotova(id))
            relace.prodejHotove(listOf(polozka(450)), Halere(45_000))
            runCurrent()
        }
        val vm =
            PotvrzeniViewModel(
                id,
                zdroj,
                relace,
                SestaveniInfo(overeneProTest(ladici)),
                RucniOdeslani(zdroj, backgroundScope),
            )
        return S(vm, relace, jadro)
    }

    @Test
    fun detailZProdejeAPlaygroundPrijato() = testVm {
        val s = sestav()
        s.jadro.fronta.trzba(1).value = StavEetTrzby.Potvrzena("ab12ff", 1, emptyList())
        val st = s.vm.uiState.value
        assertEquals("2710000001", st.trzba?.poradCis)
        assertEquals(Halere(45_000), st.celkem)
        assertEquals(RadekEet.Potvrzena("ab12ff", true), st.eet)
    }

    @Test
    fun dohledanaTrzbaBezVarovani() = testVm {
        val j = FakeJadro()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(5).copy(varovani = listOf(VarovaniProdeje.PredMinimalnimDatem)))
        val s = sestav(id = 5, jadro = j, prodat = false)
        runCurrent()
        val st = s.vm.uiState.value
        assertTrue(st.dohledana)
        assertTrue(st.trzba?.varovani.orEmpty().isEmpty())
        assertNull(st.celkem)
    }

    @Test
    fun autoZavreniPo10sKdyzJeVsePrijato() = testVm {
        val s = sestav()
        s.jadro.fronta.trzba(1).value = StavEetTrzby.Potvrzena("ab12ff", 1, emptyList())
        assertEquals(10, s.vm.uiState.value.zbyvaS)
        testScheduler.advanceTimeBy(5_100)
        assertEquals(5, s.vm.uiState.value.zbyvaS)
        assertFalse(s.vm.uiState.value.zavrit)
        testScheduler.advanceTimeBy(5_500)
        assertTrue(s.vm.uiState.value.zavrit)
    }

    @Test
    fun otevreniUctenkyZastaviOdpocetATrzbaSeNeztrati() = testVm {
        val s = sestav()
        s.jadro.fronta.trzba(1).value = StavEetTrzby.Potvrzena("ab12ff", 1, emptyList())
        testScheduler.advanceTimeBy(3_100)
        assertEquals(7, s.vm.uiState.value.zbyvaS)
        s.vm.zastavOdpocet()
        assertNull(s.vm.uiState.value.zbyvaS)
        testScheduler.advanceTimeBy(30_000)
        assertNull(s.vm.uiState.value.zbyvaS)
        assertFalse(s.vm.uiState.value.zavrit)
        // tržba i stav prodeje zůstávají (nový prodej se nespustil, nic nevzniklo podruhé)
        assertIs<StavProdeje.Hotovo>(s.relace.stav.value)
        assertEquals(1, s.jadro.prodej.pocetProdeju)
        assertEquals("2710000001", s.vm.uiState.value.trzba?.poradCis)
    }

    @Test
    fun odpocetSeUzNespustiKdyzSeUctenkaOtevreDrivNezJeTrzbaZpusobila() = testVm {
        val s = sestav()
        s.vm.zastavOdpocet()
        s.jadro.fronta.trzba(1).value = StavEetTrzby.Potvrzena("ab12ff", 1, emptyList())
        assertNull(s.vm.uiState.value.zbyvaS)
        testScheduler.advanceTimeBy(15_000)
        assertFalse(s.vm.uiState.value.zavrit)
    }

    @Test
    fun autoZavreniNeniPriOdmitnutiCervenemVarovaniNeboDohledane() = testVm {
        val a = sestav(1)
        a.jadro.fronta.trzba(1).value = StavEetTrzby.Odmitnuta(6, null, Lhuta.OK)
        assertNull(a.vm.uiState.value.zbyvaS)

        val b = sestav(2)
        b.jadro.fronta.trzba(2).value = ceka(lhuta = Lhuta.KRITICKE_48H)
        assertNull(b.vm.uiState.value.zbyvaS)

        val c = sestav(3)
        c.jadro.fronta.trzba(3).value = StavEetTrzby.Potvrzena("p", 1, listOf(VarovaniFs(5, "datum")))
        assertNull(c.vm.uiState.value.zbyvaS)
        assertEquals(5, c.vm.uiState.value.varovaniFs.single().kod)

        val j = FakeJadro()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4))
        val d = sestav(4, j, prodat = false)
        d.jadro.fronta.trzba(4).value = StavEetTrzby.Potvrzena("p", 1, emptyList())
        assertNull(d.vm.uiState.value.zbyvaS)
    }

    @Test
    fun odpocetSeRestartujePriZmeneZpusobilosti() = testVm {
        val s = sestav()
        s.jadro.fronta.trzba(1).value = ceka()
        testScheduler.advanceTimeBy(4_000)
        s.jadro.fronta.trzba(1).value = ceka(lhuta = Lhuta.VAROVANI_24H)
        assertNull(s.vm.uiState.value.zbyvaS)
        s.jadro.fronta.trzba(1).value = ceka()
        assertEquals(10, s.vm.uiState.value.zbyvaS)
    }

    @Test
    fun odeslatNyniNedostupneBezPokusuAPriBezi() = testVm {
        val s = sestav()
        s.jadro.fronta.trzba(1).value = ceka(pokusu = 0)
        assertFalse(s.vm.uiState.value.odeslatNyniDostupne)
        s.jadro.fronta.trzba(1).value = ceka(pokusu = 2)
        assertTrue(s.vm.uiState.value.odeslatNyniDostupne)
        s.jadro.fronta.stavFlow.value = fronta0.copy(opakovana8 = 1)
        assertFalse(s.vm.uiState.value.odeslatNyniDostupne)
    }

    @Test
    fun odeslatNyniMaCooldown30s() = testVm {
        val s = sestav()
        s.jadro.fronta.trzba(1).value = ceka(pokusu = 2)
        s.vm.odeslatNyni()
        s.vm.odeslatNyni()
        assertEquals(1, s.jadro.fronta.zpracuj.size)
        assertFalse(s.vm.uiState.value.odeslatNyniDostupne)
        testScheduler.advanceTimeBy(30_500)
        assertTrue(s.vm.uiState.value.odeslatNyniDostupne)
    }

    @Test
    fun flowSkoncilNeniNeexistuje() = testVm {
        val j = FakeJadro()
        j.fronta.vlastni[1] = flow { emit(ceka()) }
        val s = sestav(jadro = j)
        assertEquals(RadekEet.Nacitam, s.vm.uiState.value.eet)
    }

    @Test
    fun odchodZPotvrzeniVratiProdejDoVolneho() = testVm {
        val s = sestav()
        assertIs<StavProdeje.Hotovo>(s.relace.stav.value)
        s.vm.novyProdej()
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
    }
}

/** Testy mimo zkoušku: `radekEet` nemá výchozí hodnotu `zkusebni`, tady je vždy `false`. */
private fun radekEet(s: StavEetTrzby, fronta: StavFronty, test: Boolean): RadekEet =
    radekEet(s, fronta, test, zkusebni = false)
