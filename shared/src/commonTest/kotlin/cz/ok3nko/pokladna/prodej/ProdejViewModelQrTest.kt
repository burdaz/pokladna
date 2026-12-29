package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.qrRezervace
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.error_paid_before_restart
import cz.ok3nko.pokladna.resources.qr_cancel_failed
import cz.ok3nko.pokladna.resources.qr_cancel_failed_storage_full
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** QR v Prodeji: tlačítko, hlášky, karty nedokončené a propadlé QR (docs/36 kap. 5). */
@OptIn(ExperimentalCoroutinesApi::class)
class ProdejViewModelQrTest {
    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    private class S(
        val vm: ProdejViewModel,
        val relace: ProdejRelace,
        val jadro: FakeJadro,
        val qr: MutableList<String>,
        val potvrzeni: MutableList<Long>,
    )

    private fun TestScope.sestav(j: FakeJadro = FakeJadro(), qrZapnuto: Boolean = true): S {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(med),
            object : NastaveniProdeje {},
            qrZapnuto = qrZapnuto,
            vychoziPopisZdroj = { "Zboží" }, // v aplikaci text z Compose resources
        )
        val qr = mutableListOf<String>()
        val potvrzeni = mutableListOf<Long>()
        backgroundScope.launch { vm.otevreniQr.collect { qr += it } }
        backgroundScope.launch { vm.otevreniPotvrzeni.collect { potvrzeni += it } }
        return S(vm, relace, j, qr, potvrzeni)
    }

    private fun ProdejViewModel.naplnKosik() {
        pridejPredvolbu(Predvolba(1, "Med", Halere(18_000)))
        pridejPredvolbu(Predvolba(1, "Med", Halere(18_000)))
    }

    @Test
    fun qrTlacitkoVProdukciNeniVubec() = testVm {
        val s = sestav(qrZapnuto = false)
        s.vm.naplnKosik()
        assertFalse(s.vm.uiState.value.qrZapnuto)
        assertFalse(s.vm.uiState.value.lzeQr)
        s.vm.qr()
        assertEquals(0, s.jadro.prodej.pocetRezervaci)
        assertTrue(s.qr.isEmpty())
    }

    @Test
    fun qrVPlaygroundovemBuilduJeDostupneAJenSNeprazdnymKosikem() = testVm {
        val s = sestav()
        assertTrue(s.vm.uiState.value.qrZapnuto)
        assertFalse(s.vm.uiState.value.lzeQr) // prázdný košík
        s.vm.naplnKosik()
        assertTrue(s.vm.uiState.value.lzeQr)
    }

    @Test
    fun qrCelaCastkaRezervaceOtevreQrObrazovkuAKosikZustava() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(1, s.jadro.prodej.pocetRezervaci)
        assertEquals(Halere(36_000), s.jadro.prodej.rezervujVolani.single().second)
        assertEquals(listOf("2710000002"), s.qr)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi) // košík zůstává do Zaplaceno
        assertNull(s.vm.uiState.value.qrHlaska)
    }

    @Test
    fun qrSHotovostniCastiRezervujeSHotovosti() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        assertTrue(s.vm.uiState.value.lzeCastHotove)
        s.vm.qr(Halere(10_000))
        assertEquals(Halere(36_000), s.jadro.prodej.rezervujVolani.single().second)
        assertEquals(listOf(Halere(10_000)), s.jadro.prodej.rezervujCastHotove)
        assertEquals(listOf("2710000002"), s.qr)
    }

    @Test
    fun qrSHotovostniCastiMimoRozsahNicNeudela() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr(Halere(36_000))
        s.vm.qr(Halere(-100))
        assertEquals(0, s.jadro.prodej.pocetRezervaci)
    }

    @Test
    fun limitQrSeOveriAzNaQrCasti() = testVm {
        val s = sestav()
        repeat(6) { s.vm.pridejPredvolbu(Predvolba(2, "Auto", Halere(200_000_000))) } // 12 000 000 Kč
        s.vm.qr()
        assertEquals(HlaskaQr.CastkaMimoRozsah, s.vm.uiState.value.qrHlaska)
        s.vm.zavriHlaskuQr()
        s.vm.qr(Halere(300_000_000))
        assertNull(s.vm.uiState.value.qrHlaska)
        assertEquals(1, s.jadro.prodej.pocetRezervaci)
    }

    @Test
    fun bezUctuTlacitkoUkazeHlaskuABezRezervace() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = UdajeProdejce("Jan", null, "Praha", null, null, null, null, null)
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.BezUctu, s.vm.uiState.value.qrHlaska)
        assertEquals(0, j.prodej.pocetRezervaci)
        assertTrue(s.qr.isEmpty())
        s.vm.zavriHlaskuQr()
        assertNull(s.vm.uiState.value.qrHlaska)
    }

    @Test
    fun bezProdejceTaktezHlaskaBezUctu() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = null
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.BezUctu, s.vm.uiState.value.qrHlaska)
    }

    @Test
    fun neplatnyUcetJeHlaska() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = UdajeProdejce("Jan", null, "Praha", null, null, null, "neco", null)
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.UcetNeplatny, s.vm.uiState.value.qrHlaska)
        assertEquals(0, j.prodej.pocetRezervaci)
    }

    @Test
    fun chybaCteniProdejceNeSpotrebujeCislo() = testVm {
        val j = FakeJadro()
        j.nastaveni.cteni = ProdejVysledek.Chyba("x")
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertIs<HlaskaQr.Chyba>(s.vm.uiState.value.qrHlaska)
        assertEquals(0, j.prodej.pocetRezervaci)
    }

    @Test
    fun sestaveniQrSelheZrusiRezervaciAUkazeHlasku() = testVm {
        val j = FakeJadro()
        j.prodej.sestav = ProdejVysledek.Ok(VysledekQrPlatby.Kodovani)
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.SestaveniSelhalo, s.vm.uiState.value.qrHlaska)
        assertEquals(listOf("2710000002"), j.prodej.zrusena)
        assertTrue(s.qr.isEmpty())
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
    }

    @Test
    fun rezervaceExistujeUkazeHlasku() = testVm {
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.RezervaceExistuje("2710000001")
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.RezervaceExistuje, s.vm.uiState.value.qrHlaska)
    }

    /** QR v PRODUKCI vypnuté (`core` vrátí `ProstrediNepovoleno` z `rezervujQr`): vlastní hláška, ne obecná chyba. */
    @Test
    fun qrVProdukciNedostupnaUkazeVlastniHlasku() = testVm {
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.ProstrediNepovoleno
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.NedostupnaVProdukci, s.vm.uiState.value.qrHlaska)
        assertTrue(s.qr.isEmpty())
    }

    @Test
    fun nejasnyRezervujQrSNalezenouRezervaciOtevreQrObrazovku() = testVm {
        // rezervace vznikla, QR se nezobrazilo: ověření přes otevrenaRezervace()
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.rezervaceVznikla = qrRezervace("2710000007", kc = 360) // shodná částka s košíkem
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(listOf("2710000007"), s.qr)
        assertEquals("2710000007", s.vm.uiState.value.rezervaceKosiku)
    }

    @Test
    fun nejasnyRezervujQrBezOvereniJeKartaOveritZnovu() = testVm {
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertTrue(s.vm.uiState.value.nejasny)
        assertFalse(s.vm.uiState.value.lzeQr)
        assertTrue(s.qr.isEmpty())
        // po obnovení čtení Ověřit znovu vrátí Prodej a karta nedokončené QR ukáže vzniklou rezervaci
        j.prodej.otevrenaVynucena = null
        j.prodej.rezervace = qrRezervace("2710000007")
        s.vm.overZnovu()
        assertFalse(s.vm.uiState.value.nejasny)
        assertEquals("2710000007", s.vm.uiState.value.nedokoncenaQr?.poradCis)
    }

    @Test
    fun kartaNedokoncenaQrZOtevreneRezervaceVTehozBehu() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        assertNull(s.vm.uiState.value.nedokoncenaQr)
        s.vm.qr()
        // rezervace z téhož běhu (bez upozornění NedokoncenaQr) → karta z otevrenaRezervace()
        val k = assertNotNull(s.vm.uiState.value.nedokoncenaQr)
        assertEquals("2710000002", k.poradCis)
        assertEquals(Halere(10_000), k.celkem)
        assertEquals(1_800_000_000L, k.pridelen)
        // dokud karta existuje, nový QR nelze
        assertFalse(s.vm.uiState.value.lzeQr)
    }

    @Test
    fun kartaNedokoncenaQrZUpozorneniMaCastkuNezjistenou() = testVm {
        val j = FakeJadro()
        j.upozorneniFlow.value = listOf(UpozorneniPriOtevreni.NedokoncenaQr("2710000004", 1_700_000_000L, null, null))
        val s = sestav(j)
        val k = assertNotNull(s.vm.uiState.value.nedokoncenaQr)
        assertEquals("2710000004", k.poradCis)
        assertNull(k.celkem)
        assertNull(k.castkaQr)
    }

    @Test
    fun dokoncitOtevreQrObrazovku() = testVm {
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace("2710000004")
        val s = sestav(j)
        assertEquals("2710000004", s.vm.uiState.value.nedokoncenaQr?.poradCis)
        s.vm.dokonciQr("2710000004")
        assertEquals(listOf("2710000004"), s.qr)
    }

    @Test
    fun zrusitNedokoncenouQrKosikZustavaAKartaMizi() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        val k = assertNotNull(s.vm.uiState.value.nedokoncenaQr)
        s.vm.zeptejSeNaZruseniQr(k)
        assertEquals(k, s.vm.uiState.value.dialogZrusitQr)
        assertEquals(0, s.jadro.prodej.zrusena.size)
        s.vm.zrusQr()
        assertEquals(listOf("2710000002"), s.jadro.prodej.zrusena)
        assertNull(s.vm.uiState.value.nedokoncenaQr)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
    }

    /** Neúspěšné zrušení z karty: rezervace zůstává a text to řekne (při plném úložišti i příčinu). */
    @Test
    fun neuspesneZruseniNedokonceneQrMaVlastniText() = testVm {
        val ocekavano = listOf(
            ProdejVysledek.Chyba("x", plneUloziste = true) to Res.string.qr_cancel_failed_storage_full,
            ProdejVysledek.Chyba("x") to Res.string.qr_cancel_failed,
            ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) to Res.string.qr_cancel_failed,
            ProdejVysledek.ZaplacenoPredRestartem to Res.string.error_paid_before_restart, // význam zůstává
        )
        for ((v, text) in ocekavano) {
            val j = FakeJadro()
            val s = sestav(j)
            s.vm.naplnKosik()
            s.vm.qr()
            j.prodej.zrus = v
            s.vm.zeptejSeNaZruseniQr(assertNotNull(s.vm.uiState.value.nedokoncenaQr))
            s.vm.zrusQr()
            assertEquals(text, textHlasky(assertNotNull(s.vm.uiState.value.qrHlaska)), "$v")
            assertNotNull(s.vm.uiState.value.nedokoncenaQr)
        }
    }

    @Test
    fun propadlaQrNejdrivVarovaniAPakZaevidovani() = testVm {
        val j = FakeJadro()
        j.upozorneniFlow.value =
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu("2710000004", 1_700_000_000L, 10_000L, 10_000L))
        val s = sestav(j)
        val k = s.vm.uiState.value.propadleQr.single()
        assertEquals(Halere(10_000), k.celkem)
        assertFalse(s.vm.uiState.value.lzeQr)
        s.vm.zeptejSeNaPropadlou(k)
        // varování se ukáže před zaevidováním: core se zatím nevolá
        assertEquals(k, s.vm.uiState.value.dialogPropadla)
        assertTrue(j.prodej.propadlaZaevidovana.isEmpty())
        s.vm.zaevidujPropadlou()
        assertEquals(listOf(Triple("2710000004", Halere(10_000), Halere(0))), j.prodej.propadlaZaevidovana)
        assertNull(s.vm.uiState.value.dialogPropadla)
        // tržba vznikla → Potvrzení se otevře z Prodeje
        assertEquals(listOf(6L), s.potvrzeni)
    }

    @Test
    fun propadlaQrZavreniVarovaniNicNezaeviduje() = testVm {
        val j = FakeJadro()
        val s = sestav(j)
        val k = PropadlaQrKarta("2710000004", 1_700_000_000L, Halere(10_000), Halere(10_000))
        s.vm.zeptejSeNaPropadlou(k)
        s.vm.zavriPropadlou()
        assertNull(s.vm.uiState.value.dialogPropadla)
        assertTrue(j.prodej.propadlaZaevidovana.isEmpty())
    }

    @Test
    fun propadlaQrNeprislaVolaOdmitni() = testVm {
        val j = FakeJadro()
        val s = sestav(j)
        val k = PropadlaQrKarta("2710000004", 1_700_000_000L, Halere(10_000), Halere(10_000))
        s.vm.zeptejSeNaNeprislou(k)
        s.vm.potvrdNeprislou()
        assertEquals(listOf("2710000004"), j.prodej.propadlaOdmitnuta)
        assertNull(s.vm.uiState.value.qrHlaska)
        assertTrue(s.potvrzeni.isEmpty())
    }

    @Test
    fun zaplacenoQrVyprazdniKosikJenKdyzRezervaceVznikLaZTohotoKosiku() = testVm {
        // rezervace z košíku → po Zaplaceno se košík vyprázdní
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.relace.zaplacenoQr("2710000002", Halere(36_000), Halere(0))
        assertEquals(TypOperace.QR_ZAPLACENO, (s.relace.stav.value as StavProdeje.Hotovo).typ)
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
        // Potvrzení po „Zaplaceno“ otevírá QR obrazovka, ne Prodej
        assertTrue(s.potvrzeni.isEmpty())
    }

    @Test
    fun zaplacenoQrDokoncenePresKartuNevyprazdniJinyKosik() = testVm {
        // po restartu nemusí košík s rezervací souviset
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace("2710000004")
        j.prodej.zaplaceno = ProdejVysledek.Ok(hotova(5, "2710000004"))
        val s = sestav(j)
        s.vm.naplnKosik() // nový košík nesouvisí s rezervací po restartu
        s.relace.zaplacenoQr("2710000004", Halere(10_000), Halere(0))
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
    }

    @Test
    fun selhalZaplacenoQrNeukazujeKartuChybyVProdeji() = testVm {
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace()
        j.prodej.zaplaceno = ProdejVysledek.RestartRady
        val s = sestav(j)
        s.relace.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
        assertIs<StavProdeje.Selhal>(s.relace.stav.value)
        assertNull(s.vm.uiState.value.chyba)
        assertIs<StavProdeje.Volny>(s.vm.uiState.value.stavProdeje)
    }

    @Test
    fun jedenMutexQrAHotoveSePrekryvajiJenSeFrontuje() = testVm {
        val j = FakeJadro()
        val s = sestav(j)
        s.vm.naplnKosik()
        j.prodej.branaQr = CompletableDeferred()
        s.vm.qr()
        // rezervace běží (drží Mutex): Hotově se nespustí a nic se neztratí
        assertTrue(s.vm.uiState.value.probiha)
        assertFalse(s.vm.uiState.value.lzePotvrditHotove)
        s.vm.potvrditHotove()
        assertEquals(0, j.prodej.pocetProdeju)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(listOf("2710000002"), s.qr)
        assertEquals(1, j.prodej.maxSoucasne)
    }

    @Test
    fun dohledanaRezervaceSJinouCastkouNeniVazanaNaKosikAUkazeHlasku() = testVm {
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.rezervaceVznikla = qrRezervace("2710000007", kc = 250)
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.RezervaceExistuje, s.vm.uiState.value.qrHlaska)
        assertTrue(s.qr.isEmpty())
        assertNull(s.vm.uiState.value.rezervaceKosiku)
        // karta Nedokončená QR ji nabízí; Hotově zůstává povolené (rezervace není z tohoto košíku)
        assertEquals("2710000007", s.vm.uiState.value.nedokoncenaQr?.poradCis)
        assertTrue(s.vm.uiState.value.lzeHotove)
    }

    @Test
    fun hotoveJeZakazanoDokudJeOtevrenaRezervaceZTohotoKosiku() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
        assertTrue(s.vm.uiState.value.kosikZamcen)
        assertFalse(s.vm.uiState.value.lzeHotove)
        s.vm.hotove()
        s.vm.potvrditHotove()
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        // po zrušení rezervace Hotově funguje
        s.vm.zeptejSeNaZruseniQr(assertNotNull(s.vm.uiState.value.nedokoncenaQr))
        s.vm.zrusQr()
        assertTrue(s.vm.uiState.value.lzeHotove)
    }

    /** Vyzkouší každou cestu, kterou jde košík změnit nebo zaplatit jinak než otevřenou QR. */
    private fun S.zkusZmenitAZaplatit() {
        vm.cislice('5')
        vm.dveNuly()
        vm.smazPosledni()
        vm.pridat()
        vm.pridejPredvolbu(med)
        vm.odeberJednotku(0)
        vm.hotove()
        vm.otevriHotove()
        vm.potvrditHotove()
        vm.qr()
        vm.qr(Halere(10_000))
    }

    private fun S.zrusNedokoncenou() {
        vm.zeptejSeNaZruseniQr(assertNotNull(vm.uiState.value.nedokoncenaQr))
        vm.zrusQr()
    }

    @Test
    fun otevrenaQrZKosikuZamkneKosikIVsechnyPlatby() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.cislice('5')
        val kosik = s.vm.uiState.value.kosik
        val rozepsana = s.vm.uiState.value.rozepsana
        s.vm.qr()
        s.zkusZmenitAZaplatit()
        val st = s.vm.uiState.value
        assertEquals(kosik, st.kosik)
        assertEquals(rozepsana, st.rozepsana)
        assertEquals("2710000002", st.rezervaceKosiku)
        assertFalse(st.lzeMenitKosik || st.lzeHotove || st.lzeQr || st.lzeCastHotove || st.sheetOtevren || st.lzePridat)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        assertEquals(1, s.jadro.prodej.pocetRezervaci)
        // Zaplaceno: jedna tržba, prázdný odemčený košík
        s.relace.zaplacenoQr("2710000002", Halere(36_500), Halere(0))
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
        s.relace.novy()
        assertTrue(s.vm.uiState.value.lzeMenitKosik)
        s.vm.cislice('7')
        assertEquals(Halere(700), s.vm.uiState.value.celkem)
    }

    @Test
    fun poZruseniQrJdeKosikZmenitIZaplatit() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.zrusNedokoncenou()
        assertTrue(s.vm.uiState.value.lzeMenitKosik && s.vm.uiState.value.lzeQr)
        s.vm.odeberJednotku(0)
        assertEquals(1, s.vm.uiState.value.kosik.single().mnozstvi)
        s.vm.hotove()
        assertEquals(1, s.jadro.prodej.pocetProdeju)
    }

    /** Zrušení na QR obrazovce Prodej pozná jen z nového čtení rezervace. */
    @Test
    fun zruseniMimoProdejKosikOdemkneAPonecha() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.relace.zrusQr("2710000002")
        val st = s.vm.uiState.value
        assertTrue(st.lzeMenitKosik && st.lzeHotove)
        assertEquals(2, st.kosik.single().mnozstvi)
    }

    @Test
    fun neuspesneZruseniKosikNeodemkne() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.jadro.prodej.zrus = ProdejVysledek.Chyba("x")
        s.zrusNedokoncenou()
        assertTrue(s.vm.uiState.value.kosikZamcen)
    }

    /** Jiný výchozí popis přejmenuje řádek volné částky; dřív se tím vazba na QR ztratila. */
    @Test
    fun zmenaVychozihoPopisuKosikNeodemkne() = testVm {
        val s = sestav()
        s.vm.cislice('5')
        s.vm.qr()
        s.jadro.nastaveni.udaje =
            UdajeProdejce("Jan", null, "Praha", null, null, "Med květový", "19-2000145399/0800", null)
        s.vm.priNavratuDoPopredi()
        assertEquals("Med květový", s.vm.uiState.value.rozepsana?.nazev)
        assertTrue(s.vm.uiState.value.kosikZamcen)
        s.relace.zaplacenoQr("2710000002", Halere(500), Halere(0))
        assertNull(s.vm.uiState.value.rozepsana)
    }

    @Test
    fun meziTuknutimNaQrARezervaciKosikNejdeZmenit() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.jadro.prodej.branaQr = CompletableDeferred()
        s.vm.qr()
        assertTrue(s.vm.uiState.value.qrSePripravuje)
        s.zkusZmenitAZaplatit()
        s.jadro.prodej.branaQr!!.complete(Unit)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
        assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        assertEquals(1, s.jadro.prodej.pocetRezervaci)
    }

    /** Před rezervací se teprve čte účet: relace je volná, takže Hotově i změnu košíku drží jen zámek z ťuknutí. */
    @Test
    fun cteniUctuPredRezervaciKosikDrzi() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        val brana = CompletableDeferred<Unit>()
        s.jadro.nastaveni.branaCteniProdejce = brana
        s.vm.qr()
        assertIs<StavProdeje.Volny>(s.relace.stav.value)
        assertTrue(s.vm.uiState.value.qrSePripravuje)
        s.zkusZmenitAZaplatit()
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        brana.complete(Unit)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        assertEquals(Halere(36_000), s.jadro.prodej.rezervujVolani.single().second)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
        assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
    }

    /** Hotově čeká na ověření času a obsluha mezitím ťukne na QR: platí první ťuknutí, rezervace nevznikne. */
    @Test
    fun hotovePlatiIKdyzObsluhaHnedTukneNaQr() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        val brana = CompletableDeferred<Unit>()
        backgroundScope.launch { s.relace.vykonej { brana.await() } } // jiné čtení drží Mutex
        val overeni = s.jadro.prodej.pocetOverCas
        s.vm.hotove()
        s.vm.qr()
        assertEquals(overeni, s.jadro.prodej.pocetOverCas, "Hotově čeká na ověření času")
        brana.complete(Unit)
        assertEquals(1, s.jadro.prodej.pocetProdeju)
        assertEquals(0, s.jadro.prodej.pocetRezervaci)
        assertNull(s.vm.uiState.value.rezervaceKosiku)
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
    }

    /** O nejasném zrušení rozhodne až ověření: otevřená QR košík drží dál, zrušená ho pustí. */
    @Test
    fun nejasneZruseniKosikPustiJenKdyzJeQrZrusena() = testVm {
        for (zrusena in listOf(false, true)) {
            val s = sestav()
            s.vm.naplnKosik()
            s.vm.qr()
            s.jadro.prodej.zrus = ProdejVysledek.Chyba("x")
            s.jadro.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
            s.zrusNedokoncenou()
            assertTrue(s.vm.uiState.value.nejasny)
            assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
            s.jadro.prodej.otevrenaVynucena = null
            if (zrusena) s.jadro.prodej.rezervace = null
            s.vm.overZnovu()
            assertFalse(s.vm.uiState.value.nejasny)
            assertEquals(!zrusena, s.vm.uiState.value.kosikZamcen, "zrušená: $zrusena")
            s.vm.hotove()
            assertEquals(if (zrusena) 1 else 0, s.jadro.prodej.pocetProdeju, "zrušená: $zrusena")
        }
    }

    @Test
    fun neuspesnaRezervaceKosikOdemkne() = testVm {
        val s = sestav()
        s.jadro.prodej.rezervuj = ProdejVysledek.ProstrediNepovoleno
        s.vm.naplnKosik()
        s.vm.qr()
        assertTrue(s.vm.uiState.value.lzeMenitKosik && s.vm.uiState.value.lzeHotove)
    }

    /** Nejde-li rezervaci přečíst, košík zůstává zamčený a karta, která ho uvolní, vidět. */
    @Test
    fun chybaCteniRezervaceKosikNeodemkneAKartaZustane() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.jadro.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        s.vm.priNavratuDoPopredi()
        s.zkusZmenitAZaplatit()
        assertEquals("2710000002", s.vm.uiState.value.nedokoncenaQr?.poradCis)
        assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
    }

    @Test
    fun rezervaceDohledanaAzOverenimZamkneKosik() = testVm {
        val s = sestav()
        s.jadro.prodej.rezervuj = ProdejVysledek.Chyba("x")
        s.jadro.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        s.vm.naplnKosik()
        s.vm.qr()
        assertTrue(s.vm.uiState.value.nejasny)
        s.jadro.prodej.otevrenaVynucena = null
        s.jadro.prodej.rezervace = qrRezervace("2710000007", kc = 360)
        s.vm.overZnovu()
        s.zkusZmenitAZaplatit()
        assertEquals("2710000007", s.vm.uiState.value.rezervaceKosiku)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.jadro.prodej.zaplaceno = ProdejVysledek.Ok(hotova(5, "2710000007"))
        s.relace.zaplacenoQr("2710000007", Halere(36_000), Halere(0))
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
    }

    @Test
    fun rezervaceNevzniklaOvereniKosikOdemkne() = testVm {
        val s = sestav()
        s.jadro.prodej.rezervuj = ProdejVysledek.Chyba("x")
        s.jadro.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        s.vm.naplnKosik()
        s.vm.qr()
        assertTrue(s.vm.uiState.value.kosikZamcen)
        s.jadro.prodej.otevrenaVynucena = null
        s.vm.overZnovu()
        assertTrue(s.vm.uiState.value.lzeMenitKosik && s.vm.uiState.value.lzeHotove)
    }

    /** Ověření projde, ale následné čtení rezervace selže: zamčený košík nesmí zůstat bez „Ověřit znovu“. */
    @Test
    fun chybaCteniPoOvereniNechaKartuOveritZnovu() = testVm {
        val s = sestav()
        s.jadro.prodej.rezervuj = ProdejVysledek.Chyba("x")
        s.jadro.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        s.vm.naplnKosik()
        s.vm.qr()
        s.jadro.prodej.otevrenaVynucena = null
        s.jadro.prodej.otevrenaPostupne += listOf(ProdejVysledek.Ok(null), ProdejVysledek.Chyba("cteni"))
        s.vm.overZnovu()
        assertIs<StavProdeje.Volny>(s.relace.stav.value)
        assertTrue(s.vm.uiState.value.nejasny && s.vm.uiState.value.kosikZamcen)
        // neúspěch jiné obrazovky (storno) zůstane v relaci: karta ani „Ověřit znovu“ se tím nesmí ztratit
        s.jadro.prodej.stornoVysledek = ProdejVysledek.RestartRady
        s.relace.storno(TrzbaId(1), Halere(100), ZpusobVraceni.HOTOVE)
        assertIs<StavProdeje.Selhal>(s.relace.stav.value)
        assertTrue(s.vm.uiState.value.nejasny)
        s.vm.overZnovu()
        assertFalse(s.vm.uiState.value.nejasny)
        assertTrue(s.vm.uiState.value.lzeMenitKosik && s.vm.uiState.value.lzeHotove)
    }

    /** Čtení po commitu vidí rezervaci zavřenou dřív, než „Ověřit znovu“ tržbu najde; košík se vyprázdnit musí. */
    @Test
    fun nejasneZaplacenoPoOvereniKosikVyprazdni() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.jadro.prodej.zaplaceno = ProdejVysledek.Chyba("x")
        s.jadro.prodej.posledni = ProdejVysledek.Ok(null)
        s.jadro.prodej.posledniPoZaplaceno = ProdejVysledek.Chyba("cteni")
        s.relace.zaplacenoQr("2710000002", Halere(36_000), Halere(0))
        assertTrue(s.vm.uiState.value.nejasny)
        s.jadro.prodej.rezervace = null
        s.vm.priNavratuDoPopredi()
        s.zkusZmenitAZaplatit()
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(5, "2710000002"))
        s.vm.overZnovu()
        assertIs<StavProdeje.Hotovo>(s.relace.stav.value)
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
        assertEquals(0, s.jadro.prodej.pocetProdeju)
    }

    @Test
    fun ciziQrProdejHotoveNeblokuje() = testVm {
        val s = sestav(FakeJadro().also { it.prodej.rezervace = qrRezervace("2710000004") })
        s.vm.naplnKosik()
        s.vm.cislice('5')
        assertTrue(s.vm.uiState.value.lzeMenitKosik && s.vm.uiState.value.lzeHotove)
        assertTrue(s.vm.uiState.value.ciselnikVidet)
        assertNull(s.vm.uiState.value.rezervaceKosiku)
        s.vm.hotove()
        assertEquals(1, s.jadro.prodej.pocetProdeju)
    }

    /** Ťuknutí hned po QR, dokud obrazovka ukazuje starý stav: košík i rezervace zůstanou z okamžiku ťuknutí. */
    @Test
    fun zamekQrPlatiISOpozdenymUiState() {
        val tuknuti: List<Pair<String, (ProdejViewModel) -> Unit>> = listOf(
            "⌫" to { it.smazPosledni() },
            "7" to { it.cislice('7') },
            "Přidat" to { it.pridat() },
            "předvolba" to { it.pridejPredvolbu(med) },
            "−" to { it.odeberJednotku(0) },
            "Hotově" to { it.hotove() },
            "okno Hotově" to { it.otevriHotove() },
            "druhé QR" to { it.qr() },
        )
        val d = StandardTestDispatcher()
        Dispatchers.setMain(d)
        try {
            runTest(d) {
                tuknuti.forEach { (popis, tukni) ->
                    val s = sestav()
                    runCurrent()
                    s.vm.naplnKosik()
                    s.vm.cislice('5')
                    runCurrent()
                    s.vm.qr()
                    val pred = s.vm.uiState.value
                    assertTrue(pred.lzeMenitKosik && pred.lzeHotove && pred.lzeQr, "$popis: uiState je zastaralý")
                    tukni(s.vm)
                    runCurrent()
                    assertEquals("5", s.vm.uiState.value.vstup, popis)
                    assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi, popis)
                    assertEquals(Halere(36_500), s.jadro.prodej.rezervujVolani.single().second, popis)
                    assertEquals(0, s.jadro.prodej.pocetProdeju, popis)
                    assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku, popis)
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    // --- řádek „Nevyřízená QR platba“ (`maCiziQr`) ---

    @Test
    fun ciziOtevrenaQrJeCiziAPoZruseniNe() = testVm {
        val s = sestav(FakeJadro().also { it.prodej.rezervace = qrRezervace("2710000004") })
        assertTrue(s.vm.uiState.value.maCiziQr, "i s prázdným košíkem")
        s.vm.naplnKosik()
        assertTrue(s.vm.uiState.value.maCiziQr)
        s.zrusNedokoncenou()
        assertFalse(s.vm.uiState.value.maCiziQr)
        assertFalse(sestav().vm.uiState.value.maCiziQr, "bez QR")
    }

    @Test
    fun ciziPropadlaQrJeCizi() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.propadni()
        assertNull(s.vm.uiState.value.nedokoncenaQr)
        assertTrue(s.vm.uiState.value.maCiziQr)
        s.jadro.upozorneniFlow.value = emptyList()
        assertFalse(s.vm.uiState.value.maCiziQr)
    }

    /** QR z košíku má místo číselníku vlastní kartu, řádek o cizí QR nepatří ani k propadlé. */
    @Test
    fun qrZKosikuNeniCizi() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.vm.prodejZobrazen()
        assertNotNull(s.vm.uiState.value.kartaNedokoncene)
        assertFalse(s.vm.uiState.value.maCiziQr)
        s.propadni()
        assertEquals(1, s.vm.uiState.value.propadleQr.size)
        assertFalse(s.vm.uiState.value.maCiziQr)
    }

    /** Od ťuknutí na QR do návratu z QR obrazovky je číselník vidět, řádek o cizí QR přitom nesmí probliknout. */
    @Test
    fun behemOtevreniQrNeniCizi() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        val stavy = mutableListOf<ProdejUiState>()
        backgroundScope.launch { s.vm.uiState.collect { stavy += it } }
        val brana = CompletableDeferred<Unit>()
        s.jadro.prodej.branaQr = brana
        s.vm.qr()
        assertTrue(s.vm.uiState.value.qrSeOtevira)
        brana.complete(Unit)
        val st = s.vm.uiState.value
        assertTrue(st.qrSeOtevira && st.ciselnikVidet && st.nedokoncenaQr != null)
        assertTrue(stavy.none { it.maCiziQr })
    }

    /** Po volbě nového čísla zařízení rezervace z košíku propadne; zákazník ji ale mohl zaplatit. */
    private fun S.propadni() {
        jadro.prodej.rezervace = null
        jadro.upozorneniFlow.value =
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu("2710000002", 1_800_000_000L, 36_000L, 36_000L))
        relace.oznamZmenuRezervace()
    }

    @Test
    fun propadlaQrZKosikuHoDrziAZaevidovaniVyprazdni() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.propadni()
        s.zkusZmenitAZaplatit()
        assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
        assertEquals(0, s.jadro.prodej.pocetProdeju)
        s.vm.zeptejSeNaPropadlou(s.vm.uiState.value.propadleQr.single())
        s.vm.zaevidujPropadlou()
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
    }

    /** Tržba za propadlou QR vyprázdní jen košík, ze kterého QR vznikla, a to i po nejasném výsledku. */
    @Test
    fun zaevidovanaPropadlaVyprazdniJenSvujKosik() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.propadni()
        s.jadro.prodej.zaevidujPropadlou = ProdejVysledek.Chyba("x")
        s.jadro.prodej.posledniPoPropadle = ProdejVysledek.Chyba("cteni")
        s.vm.zeptejSeNaPropadlou(s.vm.uiState.value.propadleQr.single())
        s.vm.zaevidujPropadlou()
        s.jadro.upozorneniFlow.value = emptyList() // commit proběhl, core kartu odebral
        assertTrue(s.vm.uiState.value.nejasny)
        s.zkusZmenitAZaplatit()
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(6, "2710000003", Halere(36_000)))
        s.vm.overZnovu()
        assertIs<StavProdeje.Hotovo>(s.relace.stav.value)
        assertTrue(s.vm.uiState.value.kosik.isEmpty())
        assertEquals(0, s.jadro.prodej.pocetProdeju)

        // po restartu aplikace: propadlá QR k novému košíku nepatří
        val cizi = sestav()
        cizi.propadni()
        cizi.vm.naplnKosik()
        cizi.vm.zeptejSeNaPropadlou(cizi.vm.uiState.value.propadleQr.single())
        cizi.vm.zaevidujPropadlou()
        assertIs<StavProdeje.Hotovo>(cizi.relace.stav.value)
        assertEquals(2, cizi.vm.uiState.value.kosik.single().mnozstvi)
    }

    @Test
    fun odmitnutaPropadlaQrKosikOdemkne() = testVm {
        val s = sestav()
        s.vm.naplnKosik()
        s.vm.qr()
        s.propadni()
        s.vm.zeptejSeNaNeprislou(s.vm.uiState.value.propadleQr.single())
        s.vm.potvrdNeprislou()
        s.jadro.upozorneniFlow.value = emptyList() // core kartu po odmítnutí odebere
        assertTrue(s.vm.uiState.value.lzeMenitKosik && s.vm.uiState.value.lzeHotove)
        assertEquals(2, s.vm.uiState.value.kosik.single().mnozstvi)
    }

    @Test
    fun sestaveniSelheAZrusSelheMaVlastniHlaskuAVazbu() = testVm {
        val j = FakeJadro()
        j.prodej.sestav = ProdejVysledek.Ok(VysledekQrPlatby.Kodovani)
        j.prodej.zrus = ProdejVysledek.Chyba("x")
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(HlaskaQr.SestaveniSelhaloOtevrena, s.vm.uiState.value.qrHlaska)
        assertEquals("2710000002", s.vm.uiState.value.rezervaceKosiku)
        assertTrue(s.vm.uiState.value.kosikZamcen)
        assertTrue(s.qr.isEmpty())
    }

    @Test
    fun neprislaVyzadujePotvrzeniANikdyNevolaOdmitniBezNej() = testVm {
        val j = FakeJadro()
        val s = sestav(j)
        val k = PropadlaQrKarta("2710000004", 1_700_000_000L, Halere(10_000), Halere(10_000))
        s.vm.zeptejSeNaNeprislou(k)
        assertEquals(k, s.vm.uiState.value.dialogNeprisla)
        assertTrue(j.prodej.propadlaOdmitnuta.isEmpty())
        s.vm.zavriNeprislou()
        assertTrue(j.prodej.propadlaOdmitnuta.isEmpty())
        s.vm.zeptejSeNaNeprislou(k)
        s.vm.potvrdNeprislou()
        assertEquals(listOf("2710000004"), j.prodej.propadlaOdmitnuta)
        assertNull(s.vm.uiState.value.dialogNeprisla)
    }

    @Test
    fun dvojiTuknutiNaQrRezervujeJednou() = testVm {
        val j = FakeJadro()
        val s = sestav(j)
        s.vm.naplnKosik()
        j.prodej.branaQr = CompletableDeferred()
        s.vm.qr()
        s.vm.qr()
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(1, j.prodej.pocetRezervaci)
        assertNull(s.vm.uiState.value.qrHlaska) // žádný zastaralý „Dokončete předchozí operaci“
        assertEquals(listOf("2710000002"), s.qr)
    }

    @Test
    fun neprevzatyHotovoZQrNezamrziProdej() = testVm {
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace()
        val s = sestav(j)
        s.relace.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
        val st = s.vm.uiState.value
        assertIs<StavProdeje.Hotovo>(st.stavProdeje)
        // Prodej ukáže kartu „Tržba uložena“ s odkazem na Potvrzení (hotovoId), nenaviguje sám
        assertEquals(5L, st.hotovoId?.hodnota)
        assertTrue(s.potvrzeni.isEmpty())
        assertFalse(st.prodejDostupny)
    }

    @Test
    fun vychoziPopisJeJenZProdejce() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = UdajeProdejce("Jan", null, "Praha", null, null, "Med květový", "19-2000145399/0800", null)
        val s = sestav(j)
        s.vm.cislice('5')
        s.vm.cislice('0')
        assertEquals("Med květový", s.vm.uiState.value.rozepsana?.nazev)
    }

    @Test
    fun bezVychozihoPopisuJeZbozi() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = UdajeProdejce("Jan", null, "Praha", null, null, null, null, null)
        val s = sestav(j)
        s.vm.cislice('5')
        assertEquals("Zboží", s.vm.uiState.value.rozepsana?.nazev)
    }
}
