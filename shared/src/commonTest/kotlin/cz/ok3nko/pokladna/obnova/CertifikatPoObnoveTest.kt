@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Potlačení dialogu volby Z do potvrzení výsledku a krok „Importujte certifikát“ (docs/43 kap. 2.3 kroky 8–9). O kroku
 * rozhoduje čtecí dotaz na klíč v telefonu (`StavKlice`), ne blokace fronty: bez klíče se výzva ukáže i bez čekajících
 * tržeb.
 */
class CertifikatPoObnoveTest {
    private class Prostredi(scope: TestScope, klic: StavKlice) {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val spravce = novySpravce(scope, obnova, soubory, FakeObnovaRelace())
        val jadro = FakeJadro().also { it.stavKliceHodnota = klic }
        val vm = CertifikatPoObnoveViewModel(FakeZdroj(jadro), spravce)
    }

    private fun TestScope.hotovo(p: Prostredi) {
        p.spravce.vybrano(umisteni())
        runCurrent()
        p.spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertTrue(p.spravce.stav.value is StavObnovy.Hotovo)
    }

    @Test
    fun klicChybiVyzvaAzPoVolbeZAPoPozdejiKonec() = testVm {
        val p = Prostredi(this, StavKlice.CHYBI)
        hotovo(p)
        // výsledek ještě nepotvrzen: žádná výzva
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
        p.jadro.rozhodnutiFlow.value = TestovaciTovarny.rozhodnutiZarizeni(DuvodRozhodnuti.OBNOVA)
        p.spravce.potvrdVysledek()
        runCurrent()
        // volba Z ještě čeká: výzva se neukáže
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
        assertEquals(StavObnovy.Klid, p.spravce.stav.value)
        p.jadro.rozhodnutiFlow.value = null
        runCurrent()
        assertEquals(KrokCertifikatu.VYZVA, p.vm.krok.value)
        p.vm.zavrit()
        runCurrent()
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
        assertFalse(p.spravce.certifikatKrok.value)
    }

    @Test
    fun klicChybiVyzvaJeIBezCekajicichTrzeb() = testVm {
        // fronta je prázdná a bez blokací: starý způsob (odvození z blokací) by výzvu nevyvolal
        val p = Prostredi(this, StavKlice.CHYBI)
        assertEquals(0, p.jadro.fronta.stav.value.cekajici)
        hotovo(p)
        p.spravce.potvrdVysledek()
        runCurrent()
        assertEquals(KrokCertifikatu.VYZVA, p.vm.krok.value)
    }

    @Test
    fun bezAktivnihoCertifikatuVyzvaJe() = testVm {
        val p = Prostredi(this, StavKlice.BEZ_CERTIFIKATU)
        hotovo(p)
        p.spravce.potvrdVysledek()
        runCurrent()
        assertEquals(KrokCertifikatu.VYZVA, p.vm.krok.value)
    }

    @Test
    fun nezjistenyStavKliceJeVyzvaSTextemOnezjisteniAnicNeblokuje() = testVm {
        val p = Prostredi(this, StavKlice.NEZJISTENO)
        hotovo(p)
        p.spravce.potvrdVysledek()
        runCurrent()
        assertEquals(KrokCertifikatu.VYZVA_NEZJISTENO, p.vm.krok.value)
        p.vm.zavrit()
        runCurrent()
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
    }

    @Test
    fun sPouzitelnymKliceVTelefonuKrokSeTiseUkonci() = testVm {
        val p = Prostredi(this, StavKlice.POUZITELNY)
        hotovo(p)
        p.spravce.potvrdVysledek()
        runCurrent()
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
        assertFalse(p.spravce.certifikatKrok.value)
    }

    @Test
    fun potvrzeniBezVysledkuNicNedela() = testVm {
        val p = Prostredi(this, StavKlice.CHYBI)
        p.spravce.potvrdVysledek()
        assertFalse(p.spravce.certifikatKrok.value)
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
    }
}
