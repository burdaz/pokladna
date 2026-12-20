package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ObnovaViewModelTest {
    private class Prostredi(scope: TestScope) {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val spravce = novySpravce(scope, obnova, soubory, FakeObnovaRelace())
        val vm = ObnovaViewModel(spravce)
    }

    @Test
    fun obnovitJdeAzPoZaskrtnutiUdaju() = testVm {
        val p = Prostredi(this)
        p.vm.vybrano(umisteni())
        runCurrent()
        assertFalse(p.vm.stav.value.lzeObnovit)
        p.vm.zmenUdajeSpravne(true)
        assertTrue(p.vm.stav.value.lzeObnovit)
        p.vm.obnov()
        runCurrent()
        assertIs<StavObnovy.Hotovo>(p.vm.stav.value.stav)
    }

    @Test
    fun obnovitBezZaskrtnutiNicNespusti() = testVm {
        val p = Prostredi(this)
        p.vm.vybrano(umisteni())
        runCurrent()
        p.vm.obnov()
        runCurrent()
        assertEquals(0, p.obnova.pocetObnov)
    }

    @Test
    fun priPochybnemCaseJeTreaOdpovedetAno() = testVm {
        val p = Prostredi(this)
        p.obnova.nactiVysledek = ObnovaVysledek.Ok(nahled(casDoUvahy = true))
        p.vm.vybrano(umisteni())
        runCurrent()
        p.vm.zmenUdajeSpravne(true)
        assertFalse(p.vm.stav.value.lzeObnovit)
        p.vm.odpovezCas(ano = true)
        runCurrent()
        assertTrue(p.vm.stav.value.lzeObnovit)
    }

    @Test
    fun novyVyberZaskrtnutiUdajuVynuluje() = testVm {
        val p = Prostredi(this)
        p.vm.vybrano(umisteni())
        runCurrent()
        p.vm.zmenUdajeSpravne(true)
        p.vm.zrusit()
        runCurrent()
        p.vm.vybrano(umisteni())
        runCurrent()
        assertFalse(p.vm.stav.value.udajeSpravne)
    }

    @Test
    fun beziZaCteniAZaVymenyAZaBehuNelzeOdejit() = testVm {
        val p = Prostredi(this)
        p.obnova.branaObnov = CompletableDeferred()
        p.vm.vybrano(umisteni())
        runCurrent()
        p.vm.zmenUdajeSpravne(true)
        p.vm.obnov()
        runCurrent()
        assertTrue(p.vm.stav.value.bezi)
        assertFalse(p.vm.zrusit())
        assertEquals(StavObnovy.Obnovuje, p.vm.stav.value.stav)
        p.obnova.branaObnov!!.complete(Unit)
        runCurrent()
        assertFalse(p.vm.stav.value.bezi)
    }

    @Test
    fun zaniknutiViewModeluZrusiNedokoncenouObnovuASmazeKopii() = testVm {
        val p = Prostredi(this)
        p.vm.vybrano(umisteni())
        runCurrent()
        val pred = p.obnova.pocetUklid
        p.vm.uvolni()
        runCurrent()
        assertEquals(StavObnovy.Klid, p.spravce.stav.value)
        assertEquals(pred + 1, p.obnova.pocetUklid)
    }

    @Test
    fun obnovaPrezijeZaniknutiViewModeluAViNovaObrazovkaVidiVysledek() = testVm {
        val p = Prostredi(this)
        p.obnova.branaObnov = CompletableDeferred()
        p.vm.vybrano(umisteni())
        runCurrent()
        p.vm.zmenUdajeSpravne(true)
        p.vm.obnov()
        runCurrent()
        // obrazovka zanikla (otočení, odchod): výměna běží dál v aplikačním scope
        p.vm.uvolni()
        runCurrent()
        assertEquals(StavObnovy.Obnovuje, p.spravce.stav.value)
        p.obnova.branaObnov!!.complete(Unit)
        runCurrent()
        val nova = ObnovaViewModel(p.spravce)
        assertIs<StavObnovy.Hotovo>(nova.stav.value.stav)
    }

    @Test
    fun ibanTelefonuSeCteJenPriNahleduAJenNaObrazovku() = testVm {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val spravce = novySpravce(this, obnova, soubory, FakeObnovaRelace())
        val jadro = cz.ok3nko.pokladna.jadro.FakeJadro()
        val vm = ObnovaViewModel(spravce, cz.ok3nko.pokladna.jadro.FakeZdroj(jadro))
        assertEquals(null, vm.stav.value.soucasnyIban)
        vm.vybrano(umisteni())
        runCurrent()
        assertEquals("19-2000145399/0800", vm.stav.value.soucasnyIban)
        assertFalse(vm.stav.value.toString().contains("2000145399"))
        vm.zrusit()
        runCurrent()
        assertEquals(null, vm.stav.value.soucasnyIban)
    }

    @Test
    fun ibanVTelefonuKterySeNepodariloNacistJeVarovani() = testVm {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val spravce = novySpravce(this, obnova, soubory, FakeObnovaRelace())
        val jadro = cz.ok3nko.pokladna.jadro.FakeJadro()
        jadro.nastaveni.cteni = cz.ok3nko.pokladna.core.prodej.ProdejVysledek.Chyba("x")
        val vm = ObnovaViewModel(spravce, cz.ok3nko.pokladna.jadro.FakeZdroj(jadro))
        vm.vybrano(umisteni())
        runCurrent()
        assertTrue(vm.stav.value.ibanNenacten)
        assertEquals(null, vm.stav.value.soucasnyIban)
        // bez otevřeného jádra (telefon bez DB) se nic nehlásí
        val bezJadra = ObnovaViewModel(spravce, cz.ok3nko.pokladna.jadro.FakeZdroj())
        runCurrent()
        assertFalse(bezJadra.stav.value.ibanNenacten)
    }

    @Test
    fun uiNevypisujeUdajeZalohy() = testVm {
        val p = Prostredi(this)
        p.vm.vybrano(umisteni())
        runCurrent()
        val text = p.vm.stav.value.toString() + p.vm.stav.value.stav.toString()
        listOf("CZ65", "CZ12345678", "Novák").forEach { assertFalse(text.contains(it), it) }
    }
}
