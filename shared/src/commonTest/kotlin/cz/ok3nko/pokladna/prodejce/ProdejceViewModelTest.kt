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
        zmen(PoleFormulare.ICO, "12345679")
    }

    @Test
    fun prazdneIcoNeulozeAniPriZmeneJenUctu() = testVm {
        val (vm, j) = sestav()
        j.nastaveni.udaje = UdajeProdejce("Jan Novák", null, "Praha", null, null, null, null, null)
        val bezIca = ProdejceViewModel(FakeZdroj(j))
        bezIca.zmen(PoleFormulare.UCET, "19-2000145399/0800")
        bezIca.nastavOkamzitou(false)
        bezIca.uloz()
        val s = bezIca.stav.value
        assertTrue(j.nastaveni.ulozene.isEmpty())
        assertTrue(j.nastaveni.okamzita, "neukládá se ani okamžitá platba")
        assertEquals(mapOf<PoleProdejce, ChybaPoleProdejce>(PoleProdejce.ICO to ChybaPoleProdejce.Povinne), s.chyby)
        assertEquals(VysledekUlozeni.CHYBI_ICO, s.vysledek)
        assertFalse(s.hotovo)
        assertTrue(s.lzeUlozit)
        // úprava pole chybu i kartu smaže
        bezIca.zmen(PoleFormulare.ICO, "1")
        assertNull(bezIca.stav.value.chyby[PoleProdejce.ICO])
        assertNull(bezIca.stav.value.vysledek)
        vm.zmen(PoleFormulare.ICO, "")
        vm.uloz()
        assertTrue(j.nastaveni.ulozene.isEmpty(), "smazané IČO se také neuloží")
    }

    @Test
    fun preskocitUcetBezIcaNeulozi() = testVm {
        val (vm, j) = sestav(prazdny())
        vm.zmen(PoleFormulare.JMENO, "Jan Novák")
        vm.zmen(PoleFormulare.ADRESA, "Praha")
        vm.preskocUcet()
        assertTrue(j.nastaveni.ulozene.isEmpty())
        assertEquals(VysledekUlozeni.CHYBI_ICO, vm.stav.value.vysledek)
        assertFalse(vm.stav.value.hotovo)
    }

    @Test
    fun prazdnaPovinnaPoleSeUkazouNaraz() = testVm {
        val (vm, j) = sestav(prazdny())
        vm.uloz()
        assertTrue(j.nastaveni.ulozene.isEmpty())
        val povinne = ChybaPoleProdejce.Povinne
        assertEquals(
            mapOf<PoleProdejce, ChybaPoleProdejce>(
                PoleProdejce.JMENO to povinne,
                PoleProdejce.ICO to povinne,
                PoleProdejce.ADRESA to povinne,
            ),
            vm.stav.value.chyby,
        )
        vm.zmen(PoleFormulare.JMENO, "Jan")
        assertEquals(setOf(PoleProdejce.ICO, PoleProdejce.ADRESA), vm.stav.value.chyby.keys)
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

    /** Formulář načtený před `ulozTexty` a uložený po něm nevrátí starou patičku (docs/51 kap. 8.4, oponent D2). */
    @Test
    fun formularNeprepiseTextPaticka() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = j.nastaveni.udaje?.copy(textPaticka = "Stará patička")
        val (vm, _) = sestav(j)
        // mezitím editor uloží text na konci a vynuluje text_paticka
        j.nastaveni.predZapisem = { j.nastaveni.udaje = j.nastaveni.udaje?.copy(textPaticka = null) }
        vm.zmen(PoleFormulare.POPIS, "Med")
        vm.uloz()
        assertEquals(listOf(true), j.nastaveni.ponechatPaticku)
        assertNull(j.nastaveni.udaje?.textPaticka)
        assertEquals("Med", j.nastaveni.udaje?.vychoziPopis)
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
        vm.zmen(PoleFormulare.ICO, "12345679")
        vm.uloz()
        val s = vm.stav.value
        assertEquals(ChybaPoleProdejce.Povinne, s.chyby[PoleProdejce.JMENO])
        assertEquals(ChybaPoleProdejce.Ucet(ChybaUctu.CISLO_KONTROLNI_SOUCET), s.chyby[PoleProdejce.IBAN])
        assertEquals(VysledekUlozeni.NEPLATNE_UDAJE, s.vysledek, "karta dole: pole s chybou může být odscrollované")
        assertFalse(s.hotovo)
        // úprava pole chybu daného pole i kartu smaže
        vm.zmen(PoleFormulare.JMENO, "Jan")
        assertNull(vm.stav.value.vysledek)
        assertNull(vm.stav.value.chyby[PoleProdejce.JMENO])
        assertNotNull(vm.stav.value.chyby[PoleProdejce.IBAN])
    }

    @Test
    fun vyhrazenyPopisSeUkazeUPoleAZmenaHoSmaze() = testVm {
        val (vm, j) = sestav()
        j.nastaveni.ulozVysledek = VysledekProdejce.NeplatneUdaje(
            mapOf(PoleProdejce.VYCHOZI_POPIS to ChybaPoleProdejce.VyhrazenyNazev),
        )
        vm.zmen(PoleFormulare.POPIS, "Spropitné")
        vm.uloz()
        val pole = checkNotNull(PoleFormulare.POPIS.naPoleCore())
        assertEquals(ChybaPoleProdejce.VyhrazenyNazev, vm.stav.value.chyby[pole])
        assertFalse(vm.stav.value.hotovo)
        vm.zmen(PoleFormulare.POPIS, "Med")
        assertNull(vm.stav.value.chyby[pole])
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
