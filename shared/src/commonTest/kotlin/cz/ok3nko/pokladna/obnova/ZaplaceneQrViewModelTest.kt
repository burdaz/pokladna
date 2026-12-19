package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ZaplaceneQrViewModelTest {
    private class Prostredi(scope: TestScope, qr: List<ZaplacenaQr>) {
        val jadro = FakeJadro().also { it.prodej.zaplaceneQr = qr.toMutableList() }
        val zdroj = FakeZdroj(jadro)
        val vm = ZaplaceneQrViewModel(zdroj, scope.backgroundScope)
    }

    private fun qr(cislo: String = "2810000007") = ZaplacenaQr(cislo, 12_300, 1_800_000_000L)

    @Test
    fun seznamSeNacteZDbAPrazdnySeNezobrazuje() = testVm {
        val prazdny = Prostredi(this, emptyList())
        assertEquals(0, prazdny.vm.stav.value.polozky.size)
        val p = Prostredi(this, listOf(qr(), qr("2810000008")))
        assertEquals(2, p.vm.stav.value.polozky.size)
    }

    @Test
    fun zaevidovatOdebereKartuAZavolaJadroSCislem() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(0, p.vm.stav.value.polozky.size)
        assertNull(p.vm.stav.value.hlaska)
        assertNull(p.vm.stav.value.prace)
    }

    @Test
    fun platbaNepriselaOdebereKartuBezTrzby() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.vm.odmitnout("2810000007")
        runCurrent()
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveOdmitnuta)
        assertEquals(emptyList(), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(0, p.vm.stav.value.polozky.size)
    }

    @Test
    fun prodejPoObnoveJeZastavenDoVolbyCislaZarizeniAKartaZustane() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI)
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals(HlaskaQrPoObnove.ZASTAVEN, p.vm.stav.value.hlaska)
        assertEquals(1, p.vm.stav.value.polozky.size)
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.RestartRady
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals(HlaskaQrPoObnove.ZASTAVEN, p.vm.stav.value.hlaska)
    }

    @Test
    fun uzNeexistujiciPlatbaJenZmiziBezChyby() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.RezervaceNeplatna
        // jiný telefon nebo předchozí tap ji už vyřídil: seznam se přečte znovu z DB
        p.jadro.prodej.zaplaceneQr.clear()
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals(0, p.vm.stav.value.polozky.size)
        assertNull(p.vm.stav.value.hlaska)
    }

    @Test
    fun jinaChybaJeObecnaHlaskaAKartaZustane() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.Nenakonfigurovano
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals(HlaskaQrPoObnove.ZASTAVEN, p.vm.stav.value.hlaska)
        p.jadro.prodej.zaevidujPoObnove = ProdejVysledek.JenOvereni
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals(HlaskaQrPoObnove.CHYBA, p.vm.stav.value.hlaska)
        assertEquals(1, p.vm.stav.value.polozky.size)
    }

    @Test
    fun druheTukniZaBehuAkceNicNespusti() = testVm {
        val p = Prostredi(this, listOf(qr()))
        p.jadro.prodej.branaQr = CompletableDeferred()
        p.vm.zaevidovat("2810000007")
        runCurrent()
        assertEquals("2810000007", p.vm.stav.value.prace)
        p.vm.zaevidovat("2810000007")
        p.vm.odmitnout("2810000007")
        runCurrent()
        p.jadro.prodej.branaQr!!.complete(Unit)
        runCurrent()
        // jediná akce doběhla; druhé ťuknutí i „Platba nepřišla“ za běhu nic nespustily
        assertEquals(listOf("2810000007"), p.jadro.prodej.poObnoveZaevidovana)
        assertEquals(emptyList(), p.jadro.prodej.poObnoveOdmitnuta)
        assertNull(p.vm.stav.value.prace)
    }

    @Test
    fun seznamSeNacteZNoveOtevrenehoJadraPoObnove() = testVm {
        val p = Prostredi(this, emptyList())
        val nove = FakeJadro().also { it.prodej.zaplaceneQr = mutableListOf(qr()) }
        p.zdroj.stavFlow.value = StavJadra.Otevira
        p.zdroj.stavFlow.value = StavJadra.Otevreno(nove)
        runCurrent()
        assertEquals(1, p.vm.stav.value.polozky.size)
    }
}
