package cz.ok3nko.pokladna.onboarding

import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Nastavení › Údaje pokladny: potvrzení změn, chyba čtení a nabídka certifikátu (docs/44 kap. 7). */
class UpravaUdajuTest {
    /** Pokladna z [FakeJadro]: EIČ CZ12345678, jednotka 1, ID MOBIL-ABCD. */
    private fun sestav(eicCertifikatu: String? = EIC): Pair<OnboardingViewModel, FakeJadro> {
        val j = FakeJadro()
        j.certifikaty.aktivniInfo = eicCertifikatu?.let { InfoCertifikatu(1, it, 0, 1, "abcd", "CA") }
        val vm = OnboardingViewModel(FakeZdroj(j), Random(1))
        vm.nactiUdaje()
        return vm to j
    }

    private fun OnboardingViewModel.zmeny() = stav.value.zmeny?.map { Triple(it.pole, it.stare, it.nove) }

    @Test
    fun dialogUkazeJenZmenenaPole() = testVm {
        val (vm, j) = sestav()
        vm.zmenIdJednotky("291")
        vm.uloz()
        assertEquals(listOf(Triple(PoleUdaju.ID_JEDNOTKY, "1", "291")), vm.zmeny())
        assertTrue(j.konfigurace.upraveno.isEmpty(), "před potvrzením se nic neukládá")
        vm.potvrdZmeny()
        vm.potvrdZmeny() // dvojí ťuknutí
        assertEquals(listOf(UdajePokladny(EIC, 291, "MOBIL-ABCD", 2_000)), j.konfigurace.upraveno.map { it.first })
        assertTrue(vm.stav.value.hotovo)
        assertNull(vm.stav.value.zmeny)
    }

    @Test
    fun bezeZmenyNicNeuklada() = testVm {
        val (vm, j) = sestav()
        vm.zmenIdJednotky("01") // totéž číslo, jen jinak zapsané
        vm.uloz()
        assertNull(vm.stav.value.zmeny)
        assertTrue(vm.stav.value.hotovo)
        assertTrue(j.konfigurace.upraveno.isEmpty())
    }

    @Test
    fun zrusitNicNeuloziAZnovuSePta() = testVm {
        val (vm, j) = sestav()
        vm.zmenIdPokl("STANEK1")
        vm.uloz()
        vm.zrusDialog()
        vm.potvrdZmeny()
        assertTrue(j.konfigurace.upraveno.isEmpty())
        assertFalse(vm.stav.value.hotovo)
        vm.uloz()
        assertNotNull(vm.stav.value.zmeny)
    }

    @Test
    fun varovaniZCoreMaVlastniDialogPoPotvrzeniZmen() = testVm {
        val (vm, j) = sestav()
        j.konfigurace.upravVysledek =
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY), neodeslanych = 3)
        vm.zmenEic("CZ87654321")
        vm.uloz()
        vm.potvrdZmeny()
        assertEquals(3, vm.stav.value.dialog?.neodeslanych)
        j.konfigurace.upravVysledek = ZmenaZVysledek.Zmeneno(true)
        vm.potvrdVarovani()
        assertNull(vm.stav.value.zmeny, "změny už obsluha potvrdila")
        assertEquals(
            listOf(emptySet(), setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY)),
            j.konfigurace.upraveno.map { it.second },
        )
        assertTrue(vm.stav.value.hotovo)
    }

    @Test
    fun poZmeneEicNabidneCertifikat() = testVm {
        val (vm, _) = sestav()
        vm.zmenEic("CZ87654321")
        vm.uloz()
        vm.potvrdZmeny()
        assertTrue(vm.stav.value.hotovo && vm.stav.value.nabidnoutCertifikat)
        vm.hotovoSpotrebovano()
        assertFalse(vm.stav.value.hotovo || vm.stav.value.nabidnoutCertifikat)
        // další změna bez EIČ už nenabízí; porovnává se s nově uloženými údaji
        vm.zmenIdJednotky("22")
        vm.uloz()
        assertEquals(listOf(Triple(PoleUdaju.ID_JEDNOTKY, "1", "22")), vm.zmeny())
        vm.potvrdZmeny()
        assertTrue(vm.stav.value.hotovo)
        assertFalse(vm.stav.value.nabidnoutCertifikat)
    }

    @Test
    fun certifikatUzMaNoveEicNebozadnyNenabizi() = testVm {
        for (eic in listOf("CZ87654321", null)) {
            val (vm, _) = sestav(eicCertifikatu = eic)
            vm.zmenEic("CZ87654321")
            vm.uloz()
            vm.potvrdZmeny()
            assertTrue(vm.stav.value.hotovo)
            assertFalse(vm.stav.value.nabidnoutCertifikat, "certifikát $eic")
        }
    }

    /** Chyba čtení se nesmí tvářit jako první nastavení; „Zkusit znovu“ formulář načte. */
    @Test
    fun chybaCteniAOpakovani() = testVm {
        val j = FakeJadro()
        val uspech = j.cteniPokladny
        j.cteniPokladny = CtenaPokladna.Nedostupna
        val vm = OnboardingViewModel(FakeZdroj(j), Random(1))
        vm.nactiUdaje()
        assertTrue(vm.stav.value.nacteniSelhalo)
        assertFalse(vm.stav.value.prace)
        assertEquals(FormularUdaju(), vm.stav.value.formular)
        j.cteniPokladny = uspech
        vm.nactiUdaje()
        assertFalse(vm.stav.value.nacteniSelhalo)
        assertTrue(vm.stav.value.uprava)
        assertEquals(EIC, vm.stav.value.formular.eic)
    }

    /** Obnova procesu: formulář se otevře dřív než DB a do načtení nejde uložit. */
    @Test
    fun cekaNaOtevreniDb() = testVm {
        val j = FakeJadro()
        val zdroj = FakeZdroj(StavJadra.Otevira)
        val vm = OnboardingViewModel(zdroj, Random(1))
        vm.nactiUdaje()
        assertTrue(vm.stav.value.prace)
        vm.zmenEic("CZ87654321")
        assertEquals("", vm.stav.value.formular.eic, "vstup během načítání by se přepsal")
        vm.uloz()
        assertTrue(vm.stav.value.chybnaPole.isEmpty(), "během načítání se uložení ani nezkusí")
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertTrue(vm.stav.value.uprava)
        assertFalse(vm.stav.value.prace)
        assertEquals(EIC, vm.stav.value.formular.eic)
        assertTrue(j.konfigurace.zalozeno.isEmpty() && j.konfigurace.upraveno.isEmpty())
    }

    /** Zpět na krok údajů poté, co je změnila jiná obrazovka: starý formulář nesmí vrátit starou jednotku. */
    @Test
    fun poNavratuZpetSeUdajeNactouZnovu() = testVm {
        val (vm, j) = sestav()
        vm.uloz()
        vm.hotovoSpotrebovano()
        j.cteniPokladny = CtenaPokladna.Existuje(UdajePokladny(EIC, 291, "MOBIL-ABCD", 2_000))
        vm.nactiUdaje()
        assertEquals("291", vm.stav.value.formular.idJednotky)
        vm.zmenIdPokl("STANEK1")
        vm.uloz()
        assertEquals(listOf(Triple(PoleUdaju.ID_POKL, "MOBIL-ABCD", "STANEK1")), vm.zmeny())
        vm.potvrdZmeny()
        assertEquals(291, j.konfigurace.upraveno.single().first.idJednotky)
    }

    private companion object {
        const val EIC = "CZ12345678"
    }
}
