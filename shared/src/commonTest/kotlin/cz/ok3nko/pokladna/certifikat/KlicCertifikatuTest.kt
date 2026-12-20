package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.nastaveni.NastaveniViewModel
import cz.ok3nko.pokladna.nastaveni.PrehledNastaveni
import cz.ok3nko.pokladna.prodej.NastaveniProdejeDocasne
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Trvalý pruh o klíči certifikátu na Prodeji a ve Stavu EET (docs/43, Z3c) a řádek Certifikát v Nastavení. */
class KlicCertifikatuTest {
    @Test
    fun chybejiciKlicAcertifikatSePrevadejiNaPruhBezDuplicity() {
        assertEquals(PruhKlice.SKRYTO, pruhKlice(StavKlice.POUZITELNY, emptySet()))
        assertEquals(PruhKlice.KLIC_CHYBI, pruhKlice(StavKlice.CHYBI, emptySet()))
        assertEquals(PruhKlice.BEZ_CERTIFIKATU, pruhKlice(StavKlice.BEZ_CERTIFIKATU, emptySet()))
        // existující pruh „Bez certifikátu“ z fronty se nezdvojuje
        assertEquals(PruhKlice.SKRYTO, pruhKlice(StavKlice.BEZ_CERTIFIKATU, setOf(Blokace.CERT_NEPOUZITELNY)))
        // nezjištěno je jen varování
        assertEquals(PruhKlice.NEZJISTENO, pruhKlice(StavKlice.NEZJISTENO, emptySet()))
        // iOS a zkušební proces trezor nemají: žádné trvalé varování
        assertEquals(PruhKlice.SKRYTO, pruhKlice(StavKlice.NEPODPOROVANO, emptySet()))
    }

    @Test
    fun pruhSeNactePriOtevreniAPoImportuZmizneBezRestartu() = testVm {
        val jadro = FakeJadro().also { it.stavKliceHodnota = StavKlice.CHYBI }
        val vm = KlicCertifikatuViewModel(FakeZdroj(jadro))
        runCurrent()
        assertEquals(PruhKlice.KLIC_CHYBI, vm.pruh.value)
        // import certifikátu: po návratu z obrazovky (ON_RESUME) se stav čte znovu
        jadro.stavKliceHodnota = StavKlice.POUZITELNY
        vm.obnov()
        runCurrent()
        assertEquals(PruhKlice.SKRYTO, vm.pruh.value)
    }

    @Test
    fun nezjistenyStavJeJenVarovaniAProdejNeblokuje() = testVm {
        val jadro = FakeJadro().also { it.stavKliceHodnota = StavKlice.NEZJISTENO }
        val vm = KlicCertifikatuViewModel(FakeZdroj(jadro))
        runCurrent()
        assertEquals(PruhKlice.NEZJISTENO, vm.pruh.value)
    }

    @Test
    fun zmenaBlokaciFrontyPruhPrepocita() = testVm {
        val jadro = FakeJadro().also { it.stavKliceHodnota = StavKlice.BEZ_CERTIFIKATU }
        val vm = KlicCertifikatuViewModel(FakeZdroj(jadro))
        runCurrent()
        assertEquals(PruhKlice.BEZ_CERTIFIKATU, vm.pruh.value)
        jadro.fronta.stavFlow.value = jadro.fronta.stavFlow.value.copy(blokace = setOf(Blokace.CERT_NEPOUZITELNY))
        runCurrent()
        assertEquals(PruhKlice.SKRYTO, vm.pruh.value)
    }

    @Test
    fun radekCertifikatVNastaveniPriChybejicimKliciNeukazujePlatnost() = testVm {
        val jadro = FakeJadro().also { it.stavKliceHodnota = StavKlice.CHYBI }
        val sestaveni = SestaveniInfo(overeneProTest(ladici = true))
        val v = NastaveniViewModel(sestaveni, NastaveniProdejeDocasne(), FakeZdroj(jadro))
        v.nactiPrehled()
        runCurrent()
        assertTrue(v.uiState.value.prehled.klicChybi)
        jadro.stavKliceHodnota = StavKlice.POUZITELNY
        v.nactiPrehled()
        runCurrent()
        assertFalse(v.uiState.value.prehled.klicChybi)
        assertEquals(PrehledNastaveni(udaje = v.uiState.value.prehled.udaje), v.uiState.value.prehled)
    }
}
