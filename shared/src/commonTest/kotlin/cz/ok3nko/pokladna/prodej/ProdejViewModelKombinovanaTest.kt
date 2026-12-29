package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.PripominkaHotovosti
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.VlastnikVysledku
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.error_generic
import cz.ok3nko.pokladna.resources.error_storage_full
import cz.ok3nko.pokladna.resources.komb_lost_storage_full
import cz.ok3nko.pokladna.resources.komb_res_storage_full
import cz.ok3nko.pokladna.resources.qr_lost_decline_storage_full
import cz.ok3nko.pokladna.resources.qr_lost_storage_full
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Kombinovaná platba v Prodeji: karty, volba operace, vlastník výsledku, připomínka (docs/50 kap. 4, 5). */
class ProdejViewModelKombinovanaTest {
    private class Predvolby : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(emptyList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))
    private val rezervace = QrRezervace("2710000002", Halere(26_000), Halere(36_000), 1_800_000_000L)

    private class S(val vm: ProdejViewModel, val relace: ProdejRelace, val jadro: FakeJadro, val potvrzeni: List<Long>)

    private fun TestScope.sestav(j: FakeJadro = FakeJadro()): S {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(),
            object : NastaveniProdeje {},
            qrZapnuto = true,
            vychoziPopisZdroj = { "Zboží" },
        )
        val potvrzeni = mutableListOf<Long>()
        backgroundScope.launch { vm.otevreniPotvrzeni.collect { potvrzeni += it } }
        return S(vm, relace, j, potvrzeni)
    }

    /** Košík 360 Kč s otevřenou kombinovanou QR (100 Kč hotově). */
    private fun TestScope.sKombinaci(): S {
        val s = sestav()
        s.jadro.prodej.rezervuj = ProdejVysledek.Ok(rezervace)
        s.vm.pridejPredvolbu(med)
        s.vm.pridejPredvolbu(med)
        s.vm.qr(Halere(10_000))
        return s
    }

    private fun S.karta() = assertNotNull(vm.uiState.value.nedokoncenaQr)

    @Test
    fun kartaNeseRozpad() = testVm {
        val s = sKombinaci()
        assertEquals(RozpadKarty(Halere(26_000), Halere(10_000), Halere(36_000)), s.karta().rozpad)
    }

    @Test
    fun jenZrusitNechaKosikAPripomeneHotovost() = testVm {
        val s = sKombinaci()
        // při přechodu na QR obrazovku se rozložení nemění (karta by jen problikla)
        assertTrue(s.vm.uiState.value.ciselnikVidet && !s.vm.uiState.value.kartaQrVidet)
        // po návratu: QR z tohoto košíku ho zamyká, zakázaný číselník uvolní místo kartě s důvodem
        s.vm.priNavratuDoPopredi()
        assertTrue(!s.vm.uiState.value.ciselnikVidet && s.vm.uiState.value.kartaQrVidet)
        s.vm.zeptejSeNaZruseniQr(s.karta())
        s.vm.zrusQr()
        assertEquals(listOf("2710000002"), s.jadro.prodej.zrusena)
        assertTrue(s.jadro.prodej.zrusenaSHotovosti.isEmpty())
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
        assertEquals(
            PripominkaHotovosti(Halere(10_000), Halere(36_000)),
            s.vm.uiState.value.pripominkaHotovosti,
        )
        assertFalse(s.vm.uiState.value.ciselnikVidet)
        assertTrue(s.vm.uiState.value.lzeHotove)
        s.vm.zavriPripominku()
        assertNull(s.vm.uiState.value.pripominkaHotovosti)
        assertTrue(s.vm.uiState.value.ciselnikVidet && !s.vm.uiState.value.kartaQrVidet)
    }

    @Test
    fun prodejHotovostiZKartyVyprazdniKosikAOtevrePotvrzeni() = testVm {
        val s = sKombinaci()
        s.vm.zeptejSeNaZruseniQr(s.karta())
        s.vm.prodatZaHotove()
        assertEquals(listOf("2710000002"), s.jadro.prodej.zrusenaSHotovosti)
        assertTrue(s.jadro.prodej.zrusena.isEmpty())
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
        assertEquals(listOf(8L), s.potvrzeni)
    }

    @Test
    fun prodejHotovostiZQrObrazovkyVyprazdniKosikAProdejNenaviguje() = testVm {
        val s = sKombinaci()
        s.relace.zrusQrProdejHotove("2710000002", Halere(10_000), VlastnikVysledku.QR)
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
        assertTrue(s.potvrzeni.isEmpty())
    }

    @Test
    fun selhaniVlastnikaQrProdejNeukazeAniNeuvolni() = testVm {
        val s = sKombinaci()
        s.jadro.prodej.hotovostZaQr = ProdejVysledek.RezervaceNeplatna
        s.relace.zrusQrProdejHotove("2710000002", Halere(10_000), VlastnikVysledku.QR)
        assertNull(s.vm.uiState.value.chyba)
        assertEquals(StavProdeje.Volny, s.vm.uiState.value.stavProdeje)
        assertTrue(s.relace.stav.value is StavProdeje.Selhal)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
    }

    @Test
    fun selhaniVlastnikaProdejSeUkaze() = testVm {
        val s = sKombinaci()
        s.jadro.prodej.hotovostZaQr = ProdejVysledek.RestartRady
        s.vm.zeptejSeNaZruseniQr(s.karta())
        s.vm.prodatZaHotove()
        assertTrue(s.vm.uiState.value.stavProdeje is StavProdeje.Selhal)
        assertNotNull(s.vm.uiState.value.chyba)
    }

    @Test
    fun neznameCastkyNabidnouJenZruseni() = testVm {
        val j = FakeJadro()
        j.upozorneniFlow.value = listOf(UpozorneniPriOtevreni.NedokoncenaQr("2710000004", 1_700_000_000L, null, null))
        val s = sestav(j)
        val k = s.karta()
        assertNull(k.castHotove)
        s.vm.zeptejSeNaZruseniQr(k)
        s.vm.prodatZaHotove()
        assertTrue(j.prodej.zrusenaSHotovosti.isEmpty())
        s.vm.zrusQr()
        assertEquals(listOf("2710000004"), j.prodej.zrusena)
        assertNull(s.vm.uiState.value.pripominkaHotovosti)
    }

    /** Plné úložiště u karet QR: text vede ke stejné volbě na kartě a karta i košík zůstávají. */
    @Test
    fun plneUlozisteUKaretQrVedeKeStejneVolbe() = testVm {
        val plno = ProdejVysledek.Chyba("x", plneUloziste = true)
        val s = sKombinaci()
        s.jadro.prodej.hotovostZaQr = plno
        s.vm.zeptejSeNaZruseniQr(s.karta())
        assertFalse(s.vm.uiState.value.maKartuVysledku)
        s.vm.prodatZaHotove()
        assertEquals(Res.string.komb_res_storage_full, s.textSelhani())
        assertTrue(s.vm.uiState.value.maKartuVysledku) // horní část se ke kartě posune
        assertNotNull(s.vm.uiState.value.nedokoncenaQr)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)

        val j = FakeJadro()
        j.upozorneniFlow.value =
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu("2710000004", 1_700_000_000L, 15_000L, 25_000L))
        j.prodej.hotovostZaQr = plno
        j.prodej.zaevidujPropadlou = plno
        j.prodej.odmitniPropadlou = plno
        val p = sestav(j)
        val k = p.vm.uiState.value.propadleQr.single()
        p.vm.zeptejSeNaPropadlou(k)
        p.vm.zaevidujPropadlou()
        assertEquals(Res.string.qr_lost_storage_full, p.textSelhani())
        p.vm.zeptejSeNaNeprislou(k)
        p.vm.prodatPropadlouZaHotove()
        assertEquals(Res.string.komb_lost_storage_full, p.textSelhani())
        p.vm.zeptejSeNaNeprislou(k)
        p.vm.potvrdNeprislou()
        assertEquals(Res.string.qr_lost_decline_storage_full, textHlasky(assertNotNull(p.vm.uiState.value.qrHlaska)))
        assertEquals(k, p.vm.uiState.value.propadleQr.single())
        assertTrue(p.potvrzeni.isEmpty())
    }

    /** Prodej z košíku a ostatní chyby mají dál obecný text. */
    @Test
    fun textSelhaniOstatnich() {
        val plno = ChybaProdeje.PLNE_ULOZISTE
        assertEquals(Res.string.error_storage_full, textSelhani(TypOperace.PRODEJ_HOTOVE, plno, propadla = false))
        for (typ in listOf(TypOperace.QR_PRODEJ_HOTOVE, TypOperace.PROPADLA_ZAEVIDOVANA)) {
            assertEquals(Res.string.error_generic, textSelhani(typ, ChybaProdeje.CHYBA, propadla = true))
        }
    }

    private fun S.textSelhani() = vm.uiState.value.let {
        assertNotNull(it.chyba)
        textSelhani(it, assertIs<StavProdeje.Selhal>(it.stavProdeje))
    }

    @Test
    fun propadlaNeprislaProdatHotovostOdmitne() = testVm {
        val j = FakeJadro()
        j.upozorneniFlow.value =
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu("2710000004", 1_700_000_000L, 15_000L, 25_000L))
        val s = sestav(j)
        val k = s.vm.uiState.value.propadleQr.single()
        assertEquals(Halere(10_000), k.castHotove)
        s.vm.zeptejSeNaNeprislou(k)
        s.vm.prodatPropadlouZaHotove()
        assertEquals(listOf("2710000004"), j.prodej.odmitnutaSHotovosti)
        assertTrue(j.prodej.propadlaOdmitnuta.isEmpty())
        assertEquals(listOf(8L), s.potvrzeni)
    }
}
