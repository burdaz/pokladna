@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.restore_qr_err_save_storage_full
import cz.ok3nko.pokladna.resources.restore_qr_err_storage_full
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Karty QR plateb zaplacených před obnovou: obě akce jdou přes `ProdejRelace` (jeden `Mutex`, stav operace), takže je
 * zablokuje nejasný prodej hotově i jiná běžící operace, a seznam je trvalé upozornění `core`.
 */
class ZaplaceneQrViewModelTest {
    private class Prostredi(scope: TestScope, qr: List<ZaplacenaQr>) {
        val jadro = FakeJadro()
        val zdroj = FakeZdroj(jadro)
        val relace = ProdejRelace(zdroj, scope.backgroundScope)
        val vm: ZaplaceneQrViewModel

        init {
            jadro.upozorneniFlow.value = qr.map {
                UpozorneniPriOtevreni.ZaplacenaQrPoObnove(it.poradCis, it.castka, it.cas)
            }
            // `core` po vyřízení upozornění přepočítá: fake ho odebere stejně
            jadro.prodej.poVyrizeniPoObnove = { cislo ->
                jadro.upozorneniFlow.update { l ->
                    l.filterNot { it is UpozorneniPriOtevreni.ZaplacenaQrPoObnove && it.poradCis == cislo }
                }
            }
            vm = ZaplaceneQrViewModel(zdroj, relace)
        }
    }

    private fun qr(cislo: String = "2810000007") = ZaplacenaQr(cislo, 12_300, 1_800_000_000L)

    @Test
    fun seznamJeTrvaleUpozorneniCore() = testVm {
        val prazdny = Prostredi(this, emptyList())
        assertEquals(0, prazdny.vm.stav.value.polozky.size)
        val p = Prostredi(this, listOf(qr(), qr("2810000008")))
        assertEquals(2, p.vm.stav.value.polozky.size)
    }

    @Test
    fun zaevidovatJdePresRelaciOdebereKartuAProdejNavazeNaPotvrzeni() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(0, p.vm.stav.value.polozky.size)
        assertNull(p.vm.stav.value.hlaska)
        assertNull(p.vm.stav.value.prace)
        // `ProdejViewModel` podle typu otevře Potvrzení a po jeho zavření přečte „Poslední tržbu“
        val s = assertIs<StavProdeje.Hotovo>(p.relace.stav.value)
        assertEquals(TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA, s.typ)
    }

    @Test
    fun nejasnyProdejHotoveZablokujeZaevidovaniAHotovostSeNeztrati() = testVm {
        val p = Prostredi(this, listOf(qr()))
        // prodej hotově skončil výjimkou po přečtení základu: stav `Nejasny`
        p.jadro.prodej.vyjimkaPriProdeji = IllegalStateException("x")
        p.relace.prodejHotove(listOf(polozka()), Halere(12_300))
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.PRODEJ_HOTOVE), p.relace.stav.value)

        p.vm.zaevidovat(qr())
        runCurrent()
        // jádro se nezavolalo, karta zůstala a obsluha dostala „dokončete předchozí operaci“
        assertEquals(emptyList(), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(HlaskaQrPoObnove.OBSAZENO, p.vm.stav.value.hlaska)
        assertEquals(1, p.vm.stav.value.polozky.size)
        assertNull(p.vm.stav.value.prace)

        // „Ověřit znovu“ pak nemůže prohlásit QR tržbu za ten hotovostní prodej: nic nevzniklo
        p.relace.overZnovu()
        runCurrent()
        assertEquals(emptyList(), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(1, p.vm.stav.value.polozky.size)
    }

    /** `ProdejViewModel` nad toutéž relací: `NeverohodnyCas` převezme do karty času a stav hned uvolní (`novy`). */
    private fun TestScope.prodejNadRelaci(p: Prostredi) = ProdejViewModel(
        p.zdroj,
        p.relace,
        object : PredvolbyZdroj {
            override val predvolby: StateFlow<NactenePredvolby> =
                MutableStateFlow(NactenePredvolby(emptyList(), true))
        },
        object : NastaveniProdeje {},
        qrZapnuto = true,
        vychoziPopisZdroj = { "Zboží" },
        hodiny = { 1_800_000_000L },
    )

    @Test
    fun neverohodnyCasKartaSeOdblokujePoPotvrzeniCasuAZaevidovaniProjde() = testVm {
        val p = Prostredi(this, listOf(qr()))
        val prodej = prodejNadRelaci(p)
        p.jadro.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas()
        p.vm.zaevidovat(qr())
        runCurrent()
        // výsledek přišel odpovědí, i když ho Prodej hned uvolnil: karta ukáže „potvrďte čas“ a není zablokovaná
        assertEquals(HlaskaQrPoObnove.CAS, p.vm.stav.value.hlaska)
        assertNull(p.vm.stav.value.prace)
        assertEquals(StavProdeje.Volny, p.relace.stav.value)
        assertNotNull(prodej.uiState.value.cas.karta)
        assertEquals(emptyList(), p.jadro.prodej.poObnoveZaevidovana)

        // po potvrzení času (hodiny „opravené“) Zaevidovat projde
        p.jadro.prodej.blokaceCasu = null
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveZaevidovana)
        assertNull(p.vm.stav.value.hlaska)
        assertEquals(0, p.vm.stav.value.polozky.size)
    }

    @Test
    fun neevidovatPoNeverohodnemCaseJeNezavisleOdKarteCasu() = testVm {
        val p = Prostredi(this, listOf(qr()))
        prodejNadRelaci(p)
        p.jadro.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas()
        // „Neevidovat“ čas nekontroluje (nevytváří tržbu): projde i s nevěrohodnými hodinami
        p.vm.odmitnout("2810000007")
        runCurrent()
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveOdmitnuta)
        assertEquals(0, p.vm.stav.value.polozky.size)
        assertNull(p.vm.stav.value.prace)
    }

    @Test
    fun jinaBeziciOperaceZablokujeObeAkce() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.brana = CompletableDeferred()
        p.relace.prodejHotove(listOf(polozka()), Halere(12_300))
        runCurrent()
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.OBSAZENO, p.vm.stav.value.hlaska)
        p.vm.odmitnout("2810000007")
        runCurrent()
        assertEquals(HlaskaQrPoObnove.OBSAZENO, p.vm.stav.value.hlaska)
        assertEquals(emptyList(), p.jadro.prodej.poObnoveOdmitnuta)
        assertEquals(1, p.vm.stav.value.polozky.size)
        p.jadro.prodej.brana!!.complete(Unit)
        runCurrent()
    }

    @Test
    fun neevidovatOdebereKartuBezTrzby() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.vm.odmitnout("2810000007")
        runCurrent()
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveOdmitnuta)
        assertEquals(emptyList(), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(0, p.vm.stav.value.polozky.size)
        assertNull(p.vm.stav.value.hlaska)
    }

    @Test
    fun selhaniOdmitnutiJeHlaskaZeZmenuNeslozeno() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.odmitniPoObnove = ProdejVysledek.Chyba("x")
        p.vm.odmitnout("2810000007")
        runCurrent()
        assertEquals(HlaskaQrPoObnove.CHYBA_ULOZENI, p.vm.stav.value.hlaska)
        assertEquals(1, p.vm.stav.value.polozky.size)
    }

    @Test
    fun plneUlozistePriOdmitnutiMaVlastniTextAPlatbaZustava() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.odmitniPoObnove = ProdejVysledek.Chyba("x", plneUloziste = true)
        p.vm.odmitnout("2810000007")
        runCurrent()
        val hlaska = assertNotNull(p.vm.stav.value.hlaska)
        assertEquals(HlaskaQrPoObnove.CHYBA_ULOZENI_PLNE_ULOZISTE, hlaska)
        assertEquals(Res.string.restore_qr_err_save_storage_full, textHlasky(hlaska))
        assertEquals(1, p.vm.stav.value.polozky.size)
    }

    @Test
    fun plneUlozistePriZaevidovaniMaVlastniTextAPlatbaZustava() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.Chyba("x", plneUloziste = true)
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.PLNE_ULOZISTE, p.vm.stav.value.hlaska)
        assertEquals(Res.string.restore_qr_err_storage_full, textHlasky(HlaskaQrPoObnove.PLNE_ULOZISTE))
        assertEquals(1, p.vm.stav.value.polozky.size)
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.Chyba("x")
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.CHYBA, p.vm.stav.value.hlaska)
    }

    @Test
    fun prodejPoObnoveJeZastavenDoVolbyCislaZarizeni() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI)
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.ZASTAVEN, p.vm.stav.value.hlaska)
        assertEquals(1, p.vm.stav.value.polozky.size)
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.RestartRady
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.ZASTAVEN, p.vm.stav.value.hlaska)
    }

    @Test
    fun uzVyrizenaPlatbaARozpracovanaQrMajiVlastniHlasky() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.RezervaceNeplatna
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.VYRIZENO, p.vm.stav.value.hlaska)
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.RezervaceExistuje("2810000099")
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.OTEVRENA_QR, p.vm.stav.value.hlaska)
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.JenOvereni
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.CHYBA, p.vm.stav.value.hlaska)
        assertEquals(1, p.vm.stav.value.polozky.size)
    }

    @Test
    fun vyjimkaPoZaevidovaniKdyzPolozkaZmizelaJeNeovereno() = testVm {
        val p = Prostredi(this, listOf(qr()))
        // transakce proběhla (položka z upozornění zmizela), výsledek se ztratil
        p.jadro.prodej.vyjimkaPriZaevidovaniPoObnove = IllegalStateException("x")
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.NEOVERENO, p.vm.stav.value.hlaska)
        assertEquals(0, p.vm.stav.value.polozky.size)
        assertEquals(StavProdeje.Nejasny(TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA), p.relace.stav.value)
    }

    @Test
    fun hlaskaNeoverenoZmiziKdyzSeTrzbaDohleda() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.vyjimkaPriZaevidovaniPoObnove = IllegalStateException("x")
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.NEOVERENO, p.vm.stav.value.hlaska)
        p.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(7, "2810000007", Halere(12_300)))
        p.relace.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Hotovo>(p.relace.stav.value)
        assertNull(p.vm.stav.value.hlaska)
    }

    @Test
    fun hlaskaOCasuZmiziSPotvrzenimCasu() = testVm {
        val p = Prostredi(this, listOf(qr()))
        val verdikt = TestovaciTovarny.neverohodnyCas()
        p.jadro.prodej.blokaceCasu = verdikt
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals(HlaskaQrPoObnove.CAS, p.vm.stav.value.hlaska)
        p.relace.potvrdCas(assertNotNull(verdikt.potvrzeni))
        runCurrent()
        assertNull(p.vm.stav.value.hlaska)
    }

    @Test
    fun druheTukniZaBehuAkceNicNespusti() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.branaQr = CompletableDeferred()
        p.vm.zaevidovat(qr())
        runCurrent()
        assertEquals("2810000007", p.vm.stav.value.prace)
        p.vm.zaevidovat(qr())
        p.vm.odmitnout("2810000007")
        runCurrent()
        p.jadro.prodej.branaQr!!.complete(Unit)
        runCurrent()
        // jediná akce doběhla; druhé ťuknutí i „Neevidovat“ za běhu nic nespustily
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(emptyList(), p.jadro.prodej.poObnoveOdmitnuta)
        assertNull(p.vm.stav.value.prace)
    }

    @Test
    fun seznamSeNacteZNoveOtevrenehoJadraPoObnove() = testVm {
        val p = Prostredi(this, emptyList())
        val nove = FakeJadro()
        nove.upozorneniFlow.value = listOf(UpozorneniPriOtevreni.ZaplacenaQrPoObnove("2810000007", 12_300, 1L))
        p.zdroj.stavFlow.value = StavJadra.Otevira
        assertEquals(0, p.vm.stav.value.polozky.size)
        p.zdroj.stavFlow.value = StavJadra.Otevreno(nove)
        runCurrent()
        assertEquals(1, p.vm.stav.value.polozky.size)
    }
}
