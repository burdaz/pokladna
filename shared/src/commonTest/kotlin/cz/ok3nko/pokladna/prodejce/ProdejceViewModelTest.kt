package cz.ok3nko.pokladna.prodejce

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.konfigurace.ChybaUctu
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
import cz.ok3nko.pokladna.core.nastaveni.ChybaPoleProdejce
import cz.ok3nko.pokladna.core.nastaveni.PoleProdejce
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.nastaveni.VysledekProdejce
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProdejceViewModelTest {
    private fun sestav(j: FakeJadro = FakeJadro()) = ProdejceViewModel(FakeZdroj(j)) to j

    private fun prazdny(): FakeJadro = FakeJadro().also { it.nastaveni.udaje = null }

    private fun ProdejceViewModel.vyplnPovinne() {
        zmen(PoleFormulare.JMENO, "Jan Novák")
        zmen(PoleFormulare.ADRESA, "Stánková 1, Praha")
    }

    @Test
    fun predvyplniUlozenyFormular() = testVm {
        val (vm, _) = sestav()
        val s = vm.stav.value
        assertFalse(s.nacitam)
        assertEquals("Jan Novák", s.formular.jmeno)
        assertEquals("19-2000145399/0800", s.formular.ucet)
        assertTrue(s.formular.okamzita)
    }

    @Test
    fun ulozeniPosilaVsechnaPoleAPrazdnaNaNull() = testVm {
        val (vm, j) = sestav(prazdny())
        vm.vyplnPovinne()
        vm.zmen(PoleFormulare.ICO, "1234a5678")
        vm.zmen(PoleFormulare.UCET, "19-2000145399/0800")
        vm.zmen(PoleFormulare.POPIS, "Med")
        vm.uloz()
        val u = j.nastaveni.ulozene.single()
        assertEquals(
            UdajeProdejce(
                "Jan Novák",
                "12345678",
                "Stánková 1, Praha",
                null,
                null,
                "Med",
                "19-2000145399/0800",
                null,
            ),
            u,
        )
        assertTrue(vm.stav.value.hotovo)
    }

    @Test
    fun ulozeniBezPinuAProdejceZustavaOkamzitaPlatbaSePropisuje() = testVm {
        val (vm, j) = sestav()
        vm.nastavOkamzitou(false)
        vm.uloz()
        assertFalse(j.nastaveni.okamzita)
        assertTrue(vm.stav.value.hotovo)
    }

    @Test
    fun chybyPoPolichSeZobrazi() = testVm {
        val (vm, j) = sestav(prazdny())
        j.nastaveni.ulozVysledek = VysledekProdejce.NeplatneUdaje(
            mapOf(
                PoleProdejce.JMENO to ChybaPoleProdejce.Povinne,
                PoleProdejce.IBAN to ChybaPoleProdejce.Ucet(ChybaUctu.CISLO_KONTROLNI_SOUCET),
            ),
        )
        vm.uloz()
        val s = vm.stav.value
        assertEquals(ChybaPoleProdejce.Povinne, s.chyby[PoleProdejce.JMENO])
        assertEquals(ChybaPoleProdejce.Ucet(ChybaUctu.CISLO_KONTROLNI_SOUCET), s.chyby[PoleProdejce.IBAN])
        assertFalse(s.hotovo)
        // úprava pole chybu daného pole smaže
        vm.zmen(PoleFormulare.JMENO, "Jan")
        assertNull(vm.stav.value.chyby[PoleProdejce.JMENO])
        assertNotNull(vm.stav.value.chyby[PoleProdejce.IBAN])
    }

    @Test
    fun preskocitUcetUlozJmenoAAdresuBezUctu() = testVm {
        val (vm, j) = sestav(prazdny())
        vm.vyplnPovinne()
        vm.zmen(PoleFormulare.UCET, "19-2000145399/0800")
        vm.preskocUcet()
        val u = j.nastaveni.ulozene.single()
        assertNull(u.iban)
        assertEquals("Jan Novák", u.jmeno)
        assertTrue(vm.stav.value.hotovo)
    }

    @Test
    fun varovaniUctuZustaneNaObrazovceAPokracujePoPotvrzeni() = testVm {
        val (vm, j) = sestav()
        j.nastaveni.ulozVysledek = VysledekProdejce.Ulozeno(
            UdajeProdejce("Jan Novák", null, "Praha", null, null, null, "CZ…", null),
            setOf(VarovaniUctu.VNITRNI_MOD11),
        )
        vm.uloz()
        assertEquals(setOf(VarovaniUctu.VNITRNI_MOD11), vm.stav.value.varovaniUctu)
        assertFalse(vm.stav.value.hotovo)
        assertFalse(vm.stav.value.lzeUlozit)
        vm.potvrdVarovani()
        assertTrue(vm.stav.value.hotovo)
    }

    @Test
    fun selhaniOkamziteOznamiUlozeniAProdejceZustaneUlozen() = testVm {
        val (vm, j) = sestav()
        j.nastaveni.nastavOkamzitouVysledek = ProdejVysledek.Chyba("x")
        vm.nastavOkamzitou(false)
        vm.uloz()
        val s = vm.stav.value
        assertEquals(VysledekUlozeni.OKAMZITA_NEULOZENA, s.vysledek)
        assertFalse(s.hotovo)
        assertEquals(1, j.nastaveni.ulozene.size) // údaje prodejce jsou uložené
        // lze zkusit znovu
        assertTrue(s.lzeUlozit)
    }

    @Test
    fun selhaniOkamziteNezahodiVarovaniUctu() = testVm {
        val (vm, j) = sestav()
        j.nastaveni.nastavOkamzitouVysledek = ProdejVysledek.Chyba("x")
        j.nastaveni.ulozVysledek = VysledekProdejce.Ulozeno(
            UdajeProdejce("Jan Novák", null, "Praha", null, null, null, "CZ…", null),
            setOf(VarovaniUctu.VNITRNI_MOD11),
        )
        vm.uloz()
        val s = vm.stav.value
        assertEquals(VysledekUlozeni.OKAMZITA_NEULOZENA, s.vysledek)
        assertEquals(setOf(VarovaniUctu.VNITRNI_MOD11), s.varovaniUctu)
        assertFalse(s.hotovo)
    }

    @Test
    fun jenOvereniAChybyJsouKarta() = testVm {
        val vysledky = listOf(
            VysledekProdejce.JenOvereni to VysledekUlozeni.JEN_OVERENI,
            VysledekProdejce.DbNedostupna(ZdraviDb.POSKOZENA) to VysledekUlozeni.DB_NEDOSTUPNA,
            VysledekProdejce.Chyba("X") to VysledekUlozeni.CHYBA,
        )
        for ((v, ocekavano) in vysledky) {
            val (vm, j) = sestav()
            j.nastaveni.ulozVysledek = v
            vm.uloz()
            assertEquals(ocekavano, vm.stav.value.vysledek)
            assertFalse(vm.stav.value.hotovo)
        }
    }

    @Test
    fun selhaneCteniNeprepisePrazdnymFormularem() = testVm {
        val j = FakeJadro()
        j.nastaveni.cteni = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        val (vm, _) = sestav(j)
        assertTrue(vm.stav.value.nacteniSelhalo)
        vm.uloz()
        // bez načtených údajů se neukládá (úplná náhrada řádku by smazala neznámá pole)
        assertTrue(j.nastaveni.ulozene.isEmpty())
        j.nastaveni.cteni = null
        vm.nacti()
        assertFalse(vm.stav.value.nacteniSelhalo)
        assertEquals("Jan Novák", vm.stav.value.formular.jmeno)
    }

    @Test
    fun toStringNeobsahujeOsobniUdaje() = testVm {
        val (vm, _) = sestav()
        val t = vm.stav.value.formular.toString()
        assertFalse("Novák" in t)
        assertFalse("2000145399" in t)
    }

    @Test
    fun zavrenaEvidenceNeulozi() = testVm {
        val zdroj = FakeZdroj(StavJadra.Neotevreno)
        val vm = ProdejceViewModel(zdroj)
        assertTrue(vm.stav.value.nacitam)
        vm.uloz() // jádro není otevřené: nic se nestane
        assertTrue(vm.stav.value.nacitam)
    }
}
