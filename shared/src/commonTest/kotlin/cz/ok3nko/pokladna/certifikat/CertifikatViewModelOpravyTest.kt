@file:OptIn(TestovaciApiEet::class)

package cz.ok3nko.pokladna.certifikat

import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.VysledekNacteni
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Opravy po review (O7): zrušení během načítání, časovač při aktivaci, `zahod` během práce. */
@OptIn(ExperimentalCoroutinesApi::class)
class CertifikatViewModelOpravyTest {
    private class S(val jadro: FakeJadro) {
        var zavrenych = 0
        lateinit var vm: CertifikatViewModel
    }

    private fun TestScope.sestav(nacteni: (S) -> VysledekNacteni): S {
        val s = S(FakeJadro())
        s.vm = CertifikatViewModel(
            zdroj = FakeZdroj(s.jadro),
            jeLadici = true,
            nactiP12 = { _, _ -> nacteni(s) },
            posud = { _, _ -> PosudekP12(false, PopisCertifikatu("CZ12345678", 1_900_000_000)) },
            io = UnconfinedTestDispatcher(testScheduler),
            zavri = { s.zavrenych++ },
        )
        return s
    }

    private fun ok() = VysledekNacteni.Ok(NactenyP12.testovaci(byteArrayOf(1), emptyList()))

    @Test
    fun zruseniViewModeluBehemNacitaniZavreP12() = testVm {
        val s = sestav {
            it.vm.viewModelScope.cancel() // onCleared dorazí v průběhu načítání
            ok()
        }
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        assertFalse(s.vm.drziP12)
        assertEquals(1, s.zavrenych)
    }

    @Test
    fun aktivaceZrusiCasovacAPoVyzadujePotvrzeniSeSpustiZnovu() = testVm {
        val s = sestav { ok() }
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        testScheduler.advanceTimeBy(CertifikatViewModel.PLATNOST_P12_MS - 10_000)
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(emptySet())
        s.vm.aktivuj()
        // časovač se restartoval: po původním termínu ještě drží
        testScheduler.advanceTimeBy(CertifikatViewModel.PLATNOST_P12_MS - 20_000)
        assertTrue(s.vm.drziP12)
        testScheduler.advanceTimeBy(30_000)
        assertFalse(s.vm.drziP12)
        assertEquals(ChybaCertifikatu.VYPRSELO, s.vm.stav.value.chyba)
    }

    @Test
    fun zahodSeBehemNacitaniIgnoruje() = testVm {
        val s = sestav {
            // během načítání (prace = true) se zahodit nesmí
            it.vm.zahod()
            ok()
        }
        s.vm.nacti(byteArrayOf(9), "x".toCharArray())
        assertTrue(s.vm.drziP12)
        assertEquals(0, s.zavrenych)
        s.jadro.certifikaty.vysledky += ImportVysledek.Aktivovan(1, ZmenaCertifikatu.NOVY, emptySet())
        s.vm.aktivuj()
        assertTrue(s.vm.stav.value.aktivovano)
    }
}
