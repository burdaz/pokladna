package cz.ok3nko.pokladna.obnova

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Čekající tržby v náhledu obnovy (docs/43 kap. 2.8, R11): formát období a stav obrazovky z hotového náhledu. */
class ObnovaCekajiciTest {
    private fun cas(s: String) = assertNotNull(EetFormat.parseDateTime(s), s)

    private fun TestScope.vmSNahledem(n: NahledUi): ObnovaViewModel {
        val obnova = FakeObnovaPristup().also { it.nactiVysledek = ObnovaVysledek.Ok(n) }
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val vm = ObnovaViewModel(novySpravce(this, obnova, soubory, FakeObnovaRelace()))
        vm.vybrano(umisteni())
        runCurrent()
        return vm
    }

    private fun ObnovaViewModel.nahled() = assertIs<StavObnovy.Nahled>(stav.value.stav).nahled

    @Test
    fun obdobiJednohoDneJeJednoDatum() {
        assertEquals("1. 3. 2027", obdobi(cas("2027-03-01T00:00:00+01:00"), cas("2027-03-01T23:59:59+01:00")))
    }

    @Test
    fun obdobiPresPrelomRokuPodlePrazskehoCasu() {
        // 0:30 v Praze je v UTC ještě 31. 12.
        val od = cas("2027-12-31T23:50:00+01:00")
        assertEquals("31. 12. 2027 – 1. 1. 2028", obdobi(od, cas("2028-01-01T00:30:00+01:00")))
    }

    @Test
    fun souctyAObdobiSeDostanouNaObrazovku() = testVm {
        val vm = vmSNahledem(nahled())
        val c = assertNotNull(vm.nahled().cekajici)
        assertEquals(listOf(123_400L, -5_050L), listOf(c.kladne, c.zaporne))
        assertEquals(listOf(1_799_900_000L, 1_799_999_000L), listOf(c.od, c.doo))
        // žádné další potvrzení: stačí zaškrtnout údaje
        vm.zmenUdajeSpravne(true)
        assertTrue(vm.stav.value.lzeObnovit)
    }

    @Test
    fun bezCekajicichNicNeniCoUkazat() = testVm {
        val n = vmSNahledem(nahled(cekajici = null)).nahled()
        assertEquals(0L, n.ceka)
        assertNull(n.cekajici)
    }
}
