package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ParametryQr
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.VlastnikVysledku
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.testQr
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.qr.HlaskaZaplaceno
import cz.ok3nko.pokladna.qr.QrPlatbaViewModel
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Kombinovaná platba: karta času, připomínka, ověření nejasného prodeje, dvojí ťuk a čas přidělení. */
@OptIn(JenProTesty::class)
class KombinovanaPlatbaStavyTest {
    private val cislo = "2710000002"

    private class Qr(val vm: QrPlatbaViewModel, val j: FakeJadro)

    private class Predvolby : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(emptyList(), true))
    }

    private fun jadro(castkaQr: Long = 15_000) = FakeJadro().also {
        it.prodej.rezervace = QrRezervace(cislo, Halere(castkaQr), Halere(25_000), 1_800_000_000L)
        it.prodej.sestav = ProdejVysledek.Ok(testQr(kc = castkaQr / 100))
    }

    private fun TestScope.qr(j: FakeJadro = jadro()): Qr {
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        return Qr(QrPlatbaViewModel(cislo, zdroj, relace, SestaveniInfo(overeneProTest(true))), j)
    }

    private fun Qr.zrusitZpetAPotvrditCas() {
        vm.zeptejSeNaZruseni()
        vm.zavriDialog()
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, vm.uiState.value.hlaska)
        vm.hodinySpravne()
        vm.zmenVstupCasu(assertNotNull(vm.uiState.value.cas.dialog).datum)
        vm.potvrdCas()
    }

    @Test
    fun otevreneAZavreneZruseniNezahodiOpakovaniProdejeHotovosti() = testVm {
        val s = qr()
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.vm.prodatZaHotove()
        s.zrusitZpetAPotvrditCas()
        assertEquals(2, s.j.prodej.zrusenaSHotovosti.size)
        assertEquals(0, s.j.prodej.pocetZaplaceno)
    }

    @Test
    fun otevreneAZavreneZruseniNezahodiOpakovaniZaplacenoUCisteQr() = testVm {
        opakujeZaplaceno(qr(jadro(castkaQr = 25_000)))
    }

    @Test
    fun otevreneAZavreneZruseniNezahodiOpakovaniZaplacenoUKombinace() = testVm { opakujeZaplaceno(qr()) }

    private fun opakujeZaplaceno(s: Qr) {
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.vm.potvrdZaplaceno()
        s.zrusitZpetAPotvrditCas()
        assertEquals(2, s.j.prodej.pocetZaplaceno)
    }

    @Test
    fun potvrzeneZruseniOperaciKZopakovaniZahodi() = testVm {
        val s = qr()
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.vm.prodatZaHotove()
        s.j.prodej.zrus = ProdejVysledek.Chyba("x")
        s.vm.zrus()
        assertNull(s.vm.uiState.value.hlaska.takeIf { it == HlaskaZaplaceno.NEVEROHODNY_CAS })
        s.vm.hodinySpravne()
        val dialog = assertNotNull(s.vm.uiState.value.cas.dialog)
        s.vm.zmenVstupCasu(dialog.datum)
        s.vm.potvrdCas()
        assertEquals(1, s.j.prodej.zrusenaSHotovosti.size)
    }

    @Test
    fun dvojiTukNaProdejHotovostiNeskryjeDuvodSelhani() = testVm {
        val s = qr()
        s.j.prodej.hotovostZaQr = ProdejVysledek.RestartRady
        s.j.prodej.branaQr = CompletableDeferred()
        s.vm.prodatZaHotove()
        s.vm.prodatZaHotove()
        assertNotNull(s.j.prodej.branaQr).complete(Unit)
        assertEquals(HlaskaZaplaceno.RESTART_RADY, s.vm.uiState.value.hlaska)
    }

    @Test
    fun dvojiTukNaZaplacenoNeskryjeDuvodSelhani() = testVm {
        val s = qr()
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.j.prodej.branaQr = CompletableDeferred()
        s.vm.potvrdZaplaceno()
        s.vm.potvrdZaplaceno()
        assertNotNull(s.j.prodej.branaQr).complete(Unit)
        assertEquals(HlaskaZaplaceno.RESTART_RADY, s.vm.uiState.value.hlaska)
    }

    @Test
    fun pripominkaZustavaPoNeuspesneRezervaci() = testVm {
        val j = FakeJadro()
        val r = ProdejRelace(FakeZdroj(j), backgroundScope)
        r.pripomenHotovost(Halere(10_000), Halere(25_000))
        j.prodej.rezervuj = ProdejVysledek.Nenakonfigurovano
        r.rezervujQr(listOf(polozka(250)), Halere(25_000), ParametryQr("19-2000145399/0800", null, true))
        assertNotNull(r.pripominkaHotovosti.value)
    }

    @Test
    fun pripominkaZustavaPoStornuAVratce() = testVm {
        val j = FakeJadro()
        val r = ProdejRelace(FakeZdroj(j), backgroundScope)
        r.pripomenHotovost(Halere(10_000), Halere(25_000))
        r.storno(TrzbaId(1), Halere(5_000), ZpusobVraceni.entries.first())
        r.novy()
        assertNotNull(r.pripominkaHotovosti.value)
    }

    @Test
    fun pripominkaZmiziPoProdejiHotove() = testVm {
        val j = FakeJadro()
        val r = ProdejRelace(FakeZdroj(j), backgroundScope)
        r.pripomenHotovost(Halere(10_000), Halere(25_000))
        j.prodej.prodej = ProdejVysledek.Ok(hotova(8, "2710000008", Halere(25_000)))
        r.prodejHotove(listOf(polozka(250)), Halere(25_000))
        assertNull(r.pripominkaHotovosti.value)
    }

    @Test
    fun poOvereniNeulozenehoProdejeHotovostiSeVratiKartaNedokoncene() = testVm {
        overKartu { r -> r.zrusQrProdejHotove(cislo, Halere(10_000), VlastnikVysledku.QR) }
    }

    @Test
    fun poOvereniNeulozenehoZaplacenoSeVratiKartaNedokoncene() = testVm {
        overKartu { r -> r.zaplacenoQr(cislo, Halere(25_000), Halere(10_000)) }
    }

    /** Čtení DB dočasně selhalo, prodej nevznikl: po „Ověřit znovu“ je otevřená rezervace zase vidět. */
    private fun TestScope.overKartu(operace: (ProdejRelace) -> Unit) {
        val j = jadro()
        val zdroj = FakeZdroj(j)
        val r = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(zdroj, r, Predvolby(), object : NastaveniProdeje {}, qrZapnuto = true)
        j.prodej.rezervuj = ProdejVysledek.Ok(assertNotNull(j.prodej.rezervace))
        j.prodej.rezervace = null
        r.oznamZmenuRezervace()
        vm.pridejPredvolbu(Predvolba(1, "Med", Halere(25_000)))
        vm.qr(Halere(10_000))
        assertNotNull(vm.uiState.value.nedokoncenaQr)

        val chyba = ProdejVysledek.Chyba("x")
        j.prodej.hotovostZaQr = chyba
        j.prodej.zaplaceno = chyba
        j.prodej.posledniPoHotovostiZaQr = chyba
        j.prodej.posledniPoZaplaceno = chyba
        j.prodej.otevrenaVynucena = chyba
        operace(r)
        j.prodej.otevrenaVynucena = null
        j.prodej.posledni = ProdejVysledek.Ok(null)
        vm.overZnovu()

        assertEquals(cislo, vm.uiState.value.nedokoncenaQr?.poradCis)
        assertEquals(false, vm.uiState.value.lzeHotove)
    }

    @Test
    fun casPrideleniZDneskaJeJenCasJinakIDatum() {
        val nyni = 1_800_000_000L
        assertEquals(formatCas(nyni), casPrideleni(nyni, nyni))
        val vcera = nyni - 86_400L
        assertEquals("${formatDatum(vcera)} ${formatCas(vcera)}", casPrideleni(vcera, nyni))
    }
}
