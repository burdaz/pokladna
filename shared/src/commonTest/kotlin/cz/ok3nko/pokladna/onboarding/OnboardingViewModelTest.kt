package cz.ok3nko.pokladna.onboarding

import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class OnboardingViewModelTest {
    private fun vm(j: FakeJadro) = OnboardingViewModel(FakeZdroj(j), Random(1))

    private fun FakeJadro.bezPokladny() = apply { cteniPokladny = CtenaPokladna.Zadna }

    private fun OnboardingViewModel.vypln() {
        zmenEic("cz12345678")
        zmenIdJednotky("12x3")
        zmenIdPokl("MOBIL-ABCD")
    }

    @Test
    fun odpovednostSePotvrzuje() = testVm {
        val v = vm(FakeJadro())
        assertFalse(v.stav.value.odpovednostPotvrzena)
        v.potvrdOdpovednost(true)
        assertTrue(v.stav.value.odpovednostPotvrzena)
    }

    @Test
    fun eicSePredvyplniZCertifikatuAIdPoklJeVychozi() = testVm {
        val j = FakeJadro().bezPokladny()
        j.certifikaty.aktivniInfo = InfoCertifikatu(1, "CZ99999999", 0, 1, "abcd", "CA")
        val v = vm(j)
        v.nactiUdaje()
        val f = v.stav.value.formular
        assertEquals("CZ99999999", f.eic)
        assertTrue(f.idPokl.startsWith("MOBIL-"))
        assertEquals(true, v.stav.value.certifikatAktivni)
        assertFalse(v.stav.value.uprava)
    }

    @Test
    fun prazdnyCertifikatVarovani() = testVm {
        val v = vm(FakeJadro().bezPokladny())
        v.nactiUdaje()
        assertEquals(false, v.stav.value.certifikatAktivni)
    }

    @Test
    fun ulozeniZalozilo() = testVm {
        val j = FakeJadro().bezPokladny()
        val v = vm(j)
        v.nactiUdaje()
        v.vypln()
        v.uloz()
        assertEquals(1, j.konfigurace.zalozeno.size)
        assertEquals(UdajePokladny("CZ12345678", 123, "MOBIL-ABCD", 3_000), j.konfigurace.zalozeno.single().first)
        assertTrue(v.stav.value.hotovo)
        assertTrue(v.stav.value.uprava)
    }

    @Test
    fun poZpetSeUkladaPresUpravPokladnu() = testVm {
        val j = FakeJadro().bezPokladny()
        // první uložení: značka se zapisuje → zůstat na kroku
        j.konfigurace.zalozVysledek = ZmenaZVysledek.Zmeneno(znackaZapsana = false)
        val v = vm(j)
        v.nactiUdaje()
        v.vypln()
        v.uloz()
        assertEquals(VysledekUdaju.ZNACKA_ZAPISUJE_SE, v.stav.value.vysledek)
        assertFalse(v.stav.value.hotovo)
        assertTrue(v.stav.value.uprava)
        // další uložení (po úpravě údajů) = upravPokladnu, ne zalozPokladnu
        v.zmenIdPokl("MOBIL-ZZZZ")
        v.uloz()
        v.potvrdZmeny()
        assertEquals(1, j.konfigurace.zalozeno.size)
        assertEquals(1, j.konfigurace.upraveno.size)
        assertEquals("MOBIL-ZZZZ", j.konfigurace.upraveno.single().first.idPokl)
    }

    @Test
    fun obnovenyVmNactePokladnuAPouzijeUpravu() = testVm {
        val j = FakeJadro() // pokladna existuje
        val v = vm(j)
        v.nactiUdaje()
        assertTrue(v.stav.value.uprava)
        assertEquals("CZ12345678", v.stav.value.formular.eic)
        assertEquals("1", v.stav.value.formular.idJednotky)
        v.zmenIdJednotky("2")
        v.uloz()
        v.potvrdZmeny()
        assertEquals(1, j.konfigurace.upraveno.size)
        assertEquals(0, j.konfigurace.zalozeno.size)
        // úprava převezme mezní dobu existující pokladny (FakeJadro: 2 000 ms), ne výchozí
        assertEquals(2_000L, j.konfigurace.upraveno.single().first.mezniDobaMs)
    }

    @Test
    fun nactiUdajeBezJadraNeoznaciPredvyplneno() = testVm {
        val z = FakeZdroj()
        val v = OnboardingViewModel(z, Random(1))
        v.nactiUdaje()
        // jádro se otevře později: druhé volání už předvyplní
        z.stavFlow.value = cz.ok3nko.pokladna.jadro.StavJadra.Otevreno(FakeJadro().bezPokladny())
        v.nactiUdaje()
        assertTrue(v.stav.value.formular.idPokl.startsWith("MOBIL-"))
        assertFalse(v.stav.value.prace)
    }

    @Test
    fun neuplnyFormularSeNeodesle() = testVm {
        val j = FakeJadro().bezPokladny()
        val v = vm(j)
        v.uloz()
        assertEquals(setOf(PoleUdaju.EIC, PoleUdaju.ID_JEDNOTKY, PoleUdaju.ID_POKL), v.stav.value.chybnaPole)
        assertTrue(j.konfigurace.zalozeno.isEmpty())
    }

    @Test
    fun neplatnaPoleZCore() = testVm {
        val j = FakeJadro().bezPokladny()
        j.konfigurace.zalozVysledek = ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl", "idPokl"))
        val v = vm(j)
        v.vypln()
        v.uloz()
        assertEquals(setOf(PoleUdaju.EIC, PoleUdaju.ID_POKL), v.stav.value.chybnaPole)
        assertFalse(v.stav.value.hotovo)
    }

    @Test
    fun potvrzeniVarovaniSeSjednocuje() = testVm {
        val j = FakeJadro().bezPokladny()
        j.konfigurace.zalozVysledek =
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT))
        val v = vm(j)
        v.vypln()
        v.uloz()
        assertNotNull(v.stav.value.dialog)
        j.konfigurace.zalozVysledek = ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.EIC_KONTROLNI_SOUCET))
        v.potvrdVarovani()
        j.konfigurace.zalozVysledek = ZmenaZVysledek.Zmeneno(true)
        v.potvrdVarovani()
        assertEquals(
            listOf(
                emptySet(),
                setOf(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT),
                setOf(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT, VarovaniUdaju.EIC_KONTROLNI_SOUCET),
            ),
            j.konfigurace.zalozeno.map { it.second },
        )
        assertTrue(v.stav.value.hotovo)
    }

    @Test
    fun ostatniVysledkyMajiKartu() = testVm {
        val ocekavano = mapOf(
            ZmenaZVysledek.Neaktualni to VysledekUdaju.NEAKTUALNI,
            ZmenaZVysledek.ZNeniVolne to VysledekUdaju.Z_NENI_VOLNE,
            ZmenaZVysledek.ZVycerpano to VysledekUdaju.Z_VYCERPANO,
            ZmenaZVysledek.IdPoklMusiBytNove to VysledekUdaju.ID_POKL_MUSI_BYT_NOVE,
            ZmenaZVysledek.ZnackaNezapsana to VysledekUdaju.ZNACKA_NEZAPSANA,
            ZmenaZVysledek.Nepovoleno to VysledekUdaju.NEPOVOLENO,
            ZmenaZVysledek.Zavreno to VysledekUdaju.ZAVRENO,
            ZmenaZVysledek.VyzadujePotvrzeni to VysledekUdaju.VYZADUJE_POTVRZENI,
            ZmenaZVysledek.Chyba("X") to VysledekUdaju.CHYBA,
        )
        ocekavano.forEach { (z, karta) ->
            val j = FakeJadro().bezPokladny()
            j.konfigurace.zalozVysledek = z
            val v = vm(j)
            v.vypln()
            v.uloz()
            assertEquals(karta, v.stav.value.vysledek, z.toString())
            assertFalse(v.stav.value.hotovo)
        }
    }

    @Test
    fun stavNeobsahujeTajemstvi() = testVm {
        // heslo ani .p12 do OnboardingViewModelu nevstupují; stav má jen formulář údajů a příznaky
        val v = vm(FakeJadro().bezPokladny())
        v.vypln()
        assertTrue(v.stav.value.formular.eic.startsWith("CZ"))
    }
}
