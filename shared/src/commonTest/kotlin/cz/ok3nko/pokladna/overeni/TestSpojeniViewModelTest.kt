package cz.ok3nko.pokladna.overeni

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.DruhChybyPripravy
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.overeni.DuvodNepouzitelnosti
import cz.ok3nko.pokladna.core.overeni.VysledekOvereniSpojeni
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** U10b: test spojení ověřovacím módem – všechny výsledky `VysledekOvereniSpojeni`, zákaz souběhu. */
class TestSpojeniViewModelTest {
    private fun ok(vararg varovani: Int) = VysledekOvereniSpojeni.Ok(EetEnvironment.PLAYGROUND, varovani.toList(), 100)

    private fun vysledek(j: FakeJadro, v: VysledekOvereniSpojeni): VysledekTestu {
        j.overeni.vysledek = v
        val vm = TestSpojeniViewModel(FakeZdroj(j))
        vm.otestuj()
        return assertIs<StavTestu.Hotovo>(vm.stav.value).vysledek
    }

    @Test
    fun okBezVarovaniJeSpojeniNavazanoNeOvereno() = testVm {
        val v = vysledek(FakeJadro(), ok())
        assertEquals(DruhTestu.SPOJENI_NAVAZANO, v.druh)
        assertTrue(v.uspech)
        assertFalse(v.odkazUdaje)
    }

    @Test
    fun varovani1JeChybaNastaveniSOdkazemNaUdajeACertifikat() = testVm {
        val v = vysledek(FakeJadro(), ok(1))
        assertEquals(DruhTestu.NASTAVENI_EIC, v.druh)
        assertFalse(v.uspech)
        assertTrue(v.odkazUdaje)
        assertTrue(v.odkazCertifikat)
    }

    @Test
    fun varovani6JeChybaNastaveniOdkazNaUdaje() = testVm {
        val v = vysledek(FakeJadro(), ok(6))
        assertEquals(DruhTestu.NASTAVENI_JEDNOTKA, v.druh)
        assertFalse(v.uspech)
        assertTrue(v.odkazUdaje)
        assertFalse(v.odkazCertifikat)
    }

    @Test
    fun varovani1A6SpolecneAJinaVarovaniInformace() = testVm {
        val oba = vysledek(FakeJadro(), ok(6, 1, 4))
        assertEquals(DruhTestu.NASTAVENI_EIC_A_JEDNOTKA, oba.druh)
        assertEquals(listOf(4), oba.kody) // ostatní kódy se neztrácejí
        val v = vysledek(FakeJadro(), ok(9, 9, 12))
        assertEquals(DruhTestu.SPOJENI_S_VAROVANIM, v.druh)
        assertEquals(listOf(9, 12), v.kody)
        assertTrue(v.uspech)
    }

    @Test
    fun varovaniOCaseJeVarovaniNeZelenyUspech() = testVm {
        val v = vysledek(FakeJadro(), ok(4, 5))
        assertEquals(DruhTestu.CAS_VAROVANI, v.druh)
        assertEquals(listOf(4, 5), v.kody)
        assertFalse(v.uspech)
        // 1/6 mají přednost, kódy o čase zůstanou
        assertEquals(listOf(5), vysledek(FakeJadro(), ok(1, 5)).kody)
    }

    @Test
    fun odmitnuto6JeEicSOdkazyNaUdajeACertifikat() = testVm {
        val v = vysledek(FakeJadro(), VysledekOvereniSpojeni.Odmitnuto(6))
        assertEquals(DruhTestu.ODMITNUTO_EIC, v.druh)
        assertTrue(v.odkazUdaje)
        assertTrue(v.odkazCertifikat)
    }

    @Test
    fun odmitnuto4JeCertifikatAKlic() = testVm {
        val v = vysledek(FakeJadro(), VysledekOvereniSpojeni.Odmitnuto(4))
        assertEquals(DruhTestu.CERTIFIKAT_KLIC, v.druh)
        assertTrue(v.odkazCertifikat)
    }

    @Test
    fun jineKodyOdmitnuti() = testVm {
        val j = FakeJadro()
        val v = vysledek(j, VysledekOvereniSpojeni.Odmitnuto(7))
        assertEquals(DruhTestu.ODMITNUTO, v.druh)
        assertEquals(7, v.kod)
        assertEquals(DruhTestu.ODMITNUTO_BEZ_KODU, vysledek(j, VysledekOvereniSpojeni.Odmitnuto(null)).druh)
        assertEquals(DruhTestu.DOCASNA_CHYBA, vysledek(j, VysledekOvereniSpojeni.DocasnaChyba(-1)).druh)
    }

    @Test
    fun zavrenoNepovolenoAOdesilacNedostupnyMajiVlastniDruh() = testVm {
        val j = FakeJadro()
        assertEquals(DruhTestu.ZAVRENO, vysledek(j, VysledekOvereniSpojeni.Zavreno).druh)
        assertEquals(DruhTestu.NEPOVOLENO, vysledek(j, VysledekOvereniSpojeni.Nepovoleno).druh)
        assertEquals(DruhTestu.ODESILAC_NEDOSTUPNY, vysledek(j, VysledekOvereniSpojeni.OdesilacNedostupny).druh)
        assertFalse(vysledek(j, VysledekOvereniSpojeni.Zavreno).uspech)
    }

    @Test
    fun sitATimeout() = testVm {
        val j = FakeJadro()
        assertEquals(DruhTestu.TIMEOUT, vysledek(j, VysledekOvereniSpojeni.Nedoruceno(DuvodNedoruceni.TIMEOUT)).druh)
        assertEquals(DruhTestu.SIT, vysledek(j, VysledekOvereniSpojeni.Nedoruceno(DuvodNedoruceni.SIT)).druh)
        assertEquals(DruhTestu.NEDORUCENO, vysledek(j, VysledekOvereniSpojeni.Nedoruceno(DuvodNedoruceni.HTTP)).druh)
    }

    @Test
    fun ostatniVetveMajiDruh() = testVm {
        val j = FakeJadro()
        val ocekavano = mapOf(
            VysledekOvereniSpojeni.Nenakonfigurovano to DruhTestu.NENAKONFIGUROVANO,
            VysledekOvereniSpojeni.CertifikatChybi to DruhTestu.CERTIFIKAT_CHYBI,
            VysledekOvereniSpojeni.CertifikatNepouzitelny(DuvodNepouzitelnosti.ALIAS) to
                DruhTestu.CERTIFIKAT_NEPOUZITELNY,
            VysledekOvereniSpojeni.LokalniChyba(DruhChybyPripravy.PODPIS) to DruhTestu.LOKALNI_CHYBA,
            VysledekOvereniSpojeni.NeplatnaOdpoved to DruhTestu.NEPLATNA_ODPOVED,
            VysledekOvereniSpojeni.ProstrediNesedi to DruhTestu.PROSTREDI_NESEDI,
            VysledekOvereniSpojeni.DbNedostupna(ZdraviDb.OK) to DruhTestu.DB_NEDOSTUPNA,
            VysledekOvereniSpojeni.Chyba("X") to DruhTestu.CHYBA,
        )
        ocekavano.forEach { (v, druh) -> assertEquals(druh, vysledek(j, v).druh, v.toString()) }
    }

    @Test
    fun tlacitkoJeBehemBehuZakazaneJedenTestNarazy() = testVm {
        val j = FakeJadro()
        val brana = CompletableDeferred<Unit>()
        j.overeni.brana = brana
        val vm = TestSpojeniViewModel(FakeZdroj(j))
        vm.otestuj()
        assertEquals(StavTestu.Bezi, vm.stav.value)
        vm.otestuj() // dvojí ťuk
        assertEquals(1, j.overeni.pocet)
        brana.complete(Unit)
        assertIs<StavTestu.Hotovo>(vm.stav.value)
        // po dokončení lze test opakovat („Zkusit znovu“)
        vm.otestuj()
        assertEquals(2, j.overeni.pocet)
    }

    /** Oprava údajů nebo certifikátu zneplatní hotový výsledek i test, který při odchodu ještě běžel. */
    @Test
    fun odchodNaOpravuZneplatniVysledekIBeziciTest() = testVm {
        val j = FakeJadro()
        val vm = TestSpojeniViewModel(FakeZdroj(j))
        vm.otestuj()
        assertIs<StavTestu.Hotovo>(vm.stav.value)
        vm.odchodNaOpravu()
        assertEquals(StavTestu.Nespusteno, vm.stav.value)
        assertEquals(1, j.overeni.pocet) // sám nic neposílá
        val brana = CompletableDeferred<Unit>()
        j.overeni.brana = brana
        vm.otestuj()
        vm.odchodNaOpravu()
        assertEquals(StavTestu.Bezi, vm.stav.value) // běžící test se nepřerušuje
        brana.complete(Unit)
        assertEquals(StavTestu.Nespusteno, vm.stav.value)
        vm.otestuj()
        assertIs<StavTestu.Hotovo>(vm.stav.value) // nový test po opravě platí
    }

    /** Odkazy z karty testu i řádky v Nastavení: zneplatní výsledek a přejdou. */
    @Test
    fun akceSOpravouZneplatniAPrejdou() = testVm {
        val vm = TestSpojeniViewModel(FakeZdroj(FakeJadro()))
        val kroky = mutableListOf<String>()
        val akce = akceTestuSOpravou(vm, { kroky += "udaje" }, { kroky += "certifikat" })
        for (odchod in listOf(akce.onUdajePokladny, akce.onCertifikat)) {
            akce.onTestovat()
            assertIs<StavTestu.Hotovo>(vm.stav.value)
            odchod()
            assertEquals(StavTestu.Nespusteno, vm.stav.value)
        }
        assertEquals(listOf("udaje", "certifikat"), kroky)
    }

    @Test
    fun pocetKrokuOnboardinguJeJedenProVsechnyKroky() {
        // Prodejce (4.) i Test spojení (5.) berou počet z jedné konstanty; Test je poslední krok
        assertEquals(
            cz.ok3nko.pokladna.onboarding.POCET_KROKU_ONBOARDINGU,
            cz.ok3nko.pokladna.onboarding.KrokOnboardingu.entries.size,
        )
        assertEquals(5, cz.ok3nko.pokladna.onboarding.KrokOnboardingu.OVERENI.ordinal + 1)
    }

    @Test
    fun bezOtevreneEvidenceJeDbNedostupna() = testVm {
        val vm = TestSpojeniViewModel(FakeZdroj(StavJadra.ZadnaDb()))
        vm.otestuj()
        assertEquals(DruhTestu.DB_NEDOSTUPNA, assertIs<StavTestu.Hotovo>(vm.stav.value).vysledek.druh)
    }

    @Test
    fun vyjimkaZCoreJeObecnaChyba() = testVm {
        val j = FakeJadro()
        val vm = TestSpojeniViewModel(
            FakeZdroj(
                object : cz.ok3nko.pokladna.jadro.Jadro by j {
                    override val overeni = object : cz.ok3nko.pokladna.core.overeni.OvereniSpojeni {
                        override suspend fun overSpojeni(): VysledekOvereniSpojeni = error("boom")
                    }
                },
            ),
        )
        vm.otestuj()
        assertEquals(DruhTestu.CHYBA, assertIs<StavTestu.Hotovo>(vm.stav.value).vysledek.druh)
    }
}
