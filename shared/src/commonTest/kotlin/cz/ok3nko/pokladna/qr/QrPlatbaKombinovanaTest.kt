package cz.ok3nko.pokladna.qr

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.HotovostZaQr
import cz.ok3nko.pokladna.jadro.PripominkaHotovosti
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.VlastnikVysledku
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.testQr
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.komb_paid_storage_full
import cz.ok3nko.pokladna.resources.komb_res_storage_full
import cz.ok3nko.pokladna.resources.qr_cancel_failed_storage_full
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** QR obrazovka u kombinované platby hotově + QR (docs/50 kap. 4.1, 4.2, 5). */
@OptIn(JenProTesty::class)
class QrPlatbaKombinovanaTest {
    private val rezervace = QrRezervace(CISLO, Halere(15_000), Halere(25_000), 1_800_000_000L)

    private class S(
        val vm: QrPlatbaViewModel,
        val relace: ProdejRelace,
        val jadro: FakeJadro,
        val udalosti: MutableList<UdalostQr>,
    )

    private fun TestScope.sestav(): S {
        val j = FakeJadro()
        j.prodej.rezervace = rezervace
        j.prodej.sestav = ProdejVysledek.Ok(testQr(kc = 150))
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = QrPlatbaViewModel(CISLO, zdroj, relace, SestaveniInfo(overeneProTest(true)))
        val udalosti = mutableListOf<UdalostQr>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        return S(vm, relace, j, udalosti)
    }

    private fun S.potvrdCasTelefonu() {
        vm.hodinySpravne()
        vm.zmenVstupCasu(assertNotNull(vm.uiState.value.cas.dialog).datum)
        vm.potvrdCas()
    }

    @Test
    fun castHotoveJeVidetJenUKombinace() = testVm {
        val s = sestav()
        assertEquals(Halere(10_000), s.vm.uiState.value.castHotove)
    }

    @Test
    fun zaplacenoEvidujeCelek() = testVm {
        val s = sestav()
        s.vm.potvrdZaplaceno()
        assertEquals(listOf(Triple(CISLO, Halere(25_000), Halere(10_000))), s.jadro.prodej.zaplacenoVolani)
    }

    @Test
    fun prodejHotovostiOtevrePotvrzeniPraveJednou() = testVm {
        val s = sestav()
        s.vm.prodatZaHotove()
        assertEquals(listOf(CISLO), s.jadro.prodej.zrusenaSHotovosti)
        assertTrue(s.jadro.prodej.zaplacenoVolani.isEmpty())
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(8)), s.udalosti)
        val h = assertIs<StavProdeje.Hotovo>(s.relace.stav.value)
        assertEquals(HotovostZaQr(CISLO, VlastnikVysledku.QR), h.hotovost)
    }

    /** Povinný test docs/50 kap. 6: po potvrzení času se zopakuje prodej hotovosti, ne „Zaplaceno“. */
    @Test
    fun poPotvrzeniCasuSeZopakujeProdejHotovostiNeZaplaceno() = testVm {
        val s = sestav()
        s.jadro.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.vm.prodatZaHotove()
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, s.vm.uiState.value.hlaska)
        assertTrue(s.vm.uiState.value.hlaskaHotovosti)

        s.potvrdCasTelefonu()
        assertEquals(listOf(CISLO, CISLO), s.jadro.prodej.zrusenaSHotovosti)
        assertEquals(0, s.jadro.prodej.pocetZaplaceno)
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(8)), s.udalosti)
    }

    @Test
    fun poPotvrzeniCasuSeUKombinaceZopakujeZaplaceno() = testVm {
        val s = sestav()
        s.jadro.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.vm.potvrdZaplaceno()
        s.potvrdCasTelefonu()
        assertEquals(2, s.jadro.prodej.pocetZaplaceno)
        assertTrue(s.jadro.prodej.zrusenaSHotovosti.isEmpty())
    }

    @Test
    fun jinaVolbaZapamatovanouOperaciZahodi() = testVm {
        val s = sestav()
        s.jadro.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.vm.prodatZaHotove()
        s.vm.zaplaceno()
        s.vm.zavriDialog()
        s.potvrdCasTelefonu()
        assertEquals(1, s.jadro.prodej.zrusenaSHotovosti.size)
        assertEquals(0, s.jadro.prodej.pocetZaplaceno)
    }

    @Test
    fun restartRadyUProdejeHotovostiNeskryjeZrusit() = testVm {
        val s = sestav()
        s.jadro.prodej.hotovostZaQr = ProdejVysledek.RestartRady
        s.vm.prodatZaHotove()
        val st = s.vm.uiState.value
        assertEquals(HlaskaZaplaceno.RESTART_RADY, st.hlaska)
        assertTrue(st.hlaskaHotovosti)
        assertFalse(st.zrusitSkryto)
        s.vm.zavriHlasku()
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertNull(s.vm.uiState.value.hlaska)
    }

    @Test
    fun selhaniSProdejnimVlastnikemQrObrazovkaIgnoruje() = testVm {
        val s = sestav()
        s.jadro.prodej.hotovostZaQr = ProdejVysledek.RezervaceNeplatna
        s.relace.zrusQrProdejHotove(CISLO, Halere(10_000), VlastnikVysledku.PRODEJ)
        assertNull(s.vm.uiState.value.hlaska)
        s.vm.zavriHlasku()
        assertIs<StavProdeje.Selhal>(s.relace.stav.value)
    }

    @Test
    fun nejasnyProdejHotovostiJdeOveritNaQrObrazovce() = testVm {
        val s = sestav()
        s.jadro.prodej.hotovostZaQr = ProdejVysledek.Chyba("x")
        s.jadro.prodej.posledniPoHotovostiZaQr = ProdejVysledek.Chyba("cteni")
        s.vm.prodatZaHotove()
        assertTrue(s.vm.uiState.value.nejasnaHotovost)
        val n = assertIs<StavProdeje.Nejasny>(s.relace.stav.value)
        assertEquals(TypOperace.QR_PRODEJ_HOTOVE, n.typ)

        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(8, "2710000008", Halere(10_000)))
        s.vm.overZnovu()
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(8)), s.udalosti)
    }

    private fun S.text() = vm.uiState.value.let {
        textVysledku(assertNotNull(it.hlaska), it.hlaskaHotovosti, it.castHotove != null, zkusebni = false)
    }

    /** Plné úložiště: každá volba má svůj pravdivý text, rezervace i hotová část zůstávají, opakuje se totéž. */
    @Test
    fun plneUlozisteMaVlastniTextProZaplacenoProdejHotovostiIZruseni() = testVm {
        val s = sestav()
        val plno = ProdejVysledek.Chyba("x", plneUloziste = true)
        s.jadro.prodej.zaplaceno = plno
        s.jadro.prodej.hotovostZaQr = plno
        s.jadro.prodej.zrus = plno

        s.vm.potvrdZaplaceno()
        assertEquals(Res.string.komb_paid_storage_full, s.text())

        s.vm.prodatZaHotove()
        assertTrue(s.vm.uiState.value.hlaskaHotovosti)
        assertEquals(Res.string.komb_res_storage_full, s.text())
        assertFalse(s.vm.uiState.value.zrusitSkryto)

        s.vm.zrus()
        assertTrue(s.vm.uiState.value.hlaskaZruseni && !s.vm.uiState.value.hlaskaHotovosti)
        assertEquals(Res.string.qr_cancel_failed_storage_full, s.text())
        assertNull(s.relace.pripominkaHotovosti.value)
        assertEquals(Halere(10_000), s.vm.uiState.value.castHotove)
        assertTrue(s.udalosti.isEmpty())

        // po uvolnění místa projde tatáž volba
        s.jadro.prodej.hotovostZaQr = ProdejVysledek.Ok(hotova(8, "2710000008", Halere(10_000)))
        s.vm.prodatZaHotove()
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(8)), s.udalosti)
    }

    @Test
    fun jenZrusitQrPripomeneHotovost() = testVm {
        val s = sestav()
        s.vm.zeptejSeNaZruseni()
        s.vm.zrus()
        assertEquals(
            PripominkaHotovosti(Halere(10_000), Halere(25_000)),
            s.relace.pripominkaHotovosti.value,
        )
        assertEquals(listOf<UdalostQr>(UdalostQr.ZpetDoProdeje), s.udalosti)
    }

    private companion object {
        const val CISLO = "2710000002"
    }
}
