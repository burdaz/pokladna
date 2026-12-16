package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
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
import kotlinx.coroutines.CompletableDeferred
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

/** QR v Prodeji: tlačítko, hlášky, karty nedokončené a propadlé QR (docs/36 kap. 5). */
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
        val vm = ProdejViewModel(zdroj, relace, Predvolby(med), object : NastaveniProdeje {}, qrZapnuto = qrZapnuto)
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

    @Test
    fun nejasnyRezervujQrSNalezenouRezervaciOtevreQrObrazovku() = testVm {
        // rezervace vznikla, QR se nezobrazilo: ověření přes otevrenaRezervace()
        val j = FakeJadro()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.rezervaceVznikla = qrRezervace("2710000007")
        val s = sestav(j)
        s.vm.naplnKosik()
        s.vm.qr()
        assertEquals(listOf("2710000007"), s.qr)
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
        s.vm.odmitniPropadlou(k)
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
    fun vychoziPopisJeJenZProdejce() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = UdajeProdejce("Jan", null, "Praha", null, null, "Med květový", "19-2000145399/0800", null)
        val s = sestav(j)
        s.vm.cislice('5')
        s.vm.cislice('0')
        assertEquals("Med květový", s.vm.uiState.value.kosik.single().nazev)
    }

    @Test
    fun bezVychozihoPopisuJeZbozi() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = UdajeProdejce("Jan", null, "Praha", null, null, null, null, null)
        val s = sestav(j)
        s.vm.cislice('5')
        assertEquals("Zboží", s.vm.uiState.value.kosik.single().nazev)
    }
}
