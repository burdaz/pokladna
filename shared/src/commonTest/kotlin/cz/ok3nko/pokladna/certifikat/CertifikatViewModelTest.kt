@file:OptIn(TestovaciApiEet::class)

package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.ChybaP12
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.VysledekNacteni
import cz.ok3nko.pokladna.core.konfigurace.DuvodOdmitnutiImportu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CertifikatViewModelTest {
    private class S(val vm: CertifikatViewModel, val jadro: FakeJadro) {
        var zavrenych = 0
    }

    private fun TestScope.sestav(
        produkcni: Boolean = false,
        nacteni: () -> VysledekNacteni = { VysledekNacteni.Ok(NactenyP12.testovaci(byteArrayOf(1), emptyList())) },
        platnost: Long = CertifikatViewModel.PLATNOST_P12_MS,
    ): S {
        val j = FakeJadro()
        lateinit var s: S
        val vm = CertifikatViewModel(
            zdroj = FakeZdroj(j),
            jeLadici = true,
            nactiP12 = { _, _ -> nacteni() },
            posud = { _, _ ->
                PosudekP12(produkcni, if (produkcni) null else PopisCertifikatu("CZ12345678", 1_900_000_000))
            },
            io = UnconfinedTestDispatcher(testScheduler),
            zavri = { s.zavrenych++ },
            platnostP12Ms = platnost,
        )
        s = S(vm, j)
        return s
    }

    @Test
    fun nacteniUspeje() = testVm {
        val s = sestav()
        val heslo = "tajne".toCharArray()
        s.vm.nacti(byteArrayOf(9), heslo)
        assertEquals("CZ12345678", s.vm.stav.value.nacteny?.eic)
        assertTrue(s.vm.drziP12)
        assertTrue(heslo.all { it == '\u0000' }, "heslo se vynuluje")
    }

    @Test
    fun chybaP12Mapovani() = testVm {
        val s = sestav(nacteni = { VysledekNacteni.Chyba(ChybaP12.HESLO_NEBO_SOUBOR, null, "X") })
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        assertEquals(ChybaCertifikatu.P12_HESLO_NEBO_SOUBOR, s.vm.stav.value.chyba)
        assertFalse(s.vm.drziP12)
    }

    @Test
    fun produkcniVDebuguSeHnedZavre() = testVm {
        val s = sestav(produkcni = true)
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        assertEquals(ChybaCertifikatu.PRODUKCNI_V_DEBUG, s.vm.stav.value.chyba)
        assertNull(s.vm.stav.value.nacteny)
        assertFalse(s.vm.drziP12)
        assertEquals(1, s.zavrenych)
    }

    @Test
    fun aktivaceZavrep12() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        s.jadro.certifikaty.vysledky +=
            ImportVysledek.Aktivovan(1, ZmenaCertifikatu.NOVY, setOf(VarovaniCertifikatu.BRZY_KONCI))
        s.vm.aktivuj()
        assertTrue(s.vm.stav.value.aktivovano)
        assertEquals(setOf(VarovaniCertifikatu.BRZY_KONCI), s.vm.stav.value.aktivovanoInfo)
        assertFalse(s.vm.drziP12)
        assertEquals(1, s.zavrenych)
    }

    @Test
    fun potvrzeniVarovaniSeSjednocuje() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(setOf(VarovaniCertifikatu.OID_NEZNAME))
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(setOf(VarovaniCertifikatu.EIC_FRONTA_JINY), 3)
        s.vm.aktivuj()
        assertEquals(setOf(VarovaniCertifikatu.OID_NEZNAME), s.vm.stav.value.dialog?.varovani)
        assertTrue(s.vm.drziP12, ".p12 zůstává po VyzadujePotvrzeni")
        s.vm.potvrdVarovani()
        assertEquals(3, s.vm.stav.value.dialog?.neodeslanychJinyEic)
        s.vm.potvrdVarovani()
        assertEquals(
            listOf(
                emptySet(),
                setOf(VarovaniCertifikatu.OID_NEZNAME),
                setOf(VarovaniCertifikatu.OID_NEZNAME, VarovaniCertifikatu.EIC_FRONTA_JINY),
            ),
            s.jadro.certifikaty.importy,
        )
        assertTrue(s.vm.stav.value.aktivovano)
    }

    @Test
    fun odmitnutiMapovaniAZavreni() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        s.jadro.certifikaty.vysledky += ImportVysledek.Odmitnut(DuvodOdmitnutiImportu.JesteNeplati)
        s.vm.aktivuj()
        assertEquals(ChybaCertifikatu.JESTE_NEPLATI, s.vm.stav.value.chyba)
        assertFalse(s.vm.drziP12)
        assertEquals(ChybaCertifikatu.PROSLY, CertifikatViewModel.duvod(DuvodOdmitnutiImportu.Prosly))
    }

    @Test
    fun dockasnaChybaPonechaP12() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        s.jadro.certifikaty.vysledky += ImportVysledek.KlicNedostupny(5)
        s.vm.aktivuj()
        assertEquals(ChybaCertifikatu.KLIC_NEDOSTUPNY, s.vm.stav.value.chyba)
        assertTrue(s.vm.drziP12)
        assertFalse(s.vm.stav.value.prace)
    }

    @Test
    fun p12SeZahodiPo5Minutach() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        testScheduler.advanceTimeBy(CertifikatViewModel.PLATNOST_P12_MS - 1_000)
        assertTrue(s.vm.drziP12)
        testScheduler.advanceTimeBy(2_000)
        assertFalse(s.vm.drziP12)
        assertEquals(ChybaCertifikatu.VYPRSELO, s.vm.stav.value.chyba)
        assertEquals(1, s.zavrenych)
    }

    @Test
    fun zahodZavreP12() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        s.vm.zahod()
        assertFalse(s.vm.drziP12)
        assertEquals(1, s.zavrenych)
        assertNotNull(s.vm.stav.value)
    }

    @Test
    fun noveNacteniZavrePredchozi() = testVm {
        val s = sestav()
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        assertEquals(1, s.zavrenych)
        assertTrue(s.vm.drziP12)
    }
}
