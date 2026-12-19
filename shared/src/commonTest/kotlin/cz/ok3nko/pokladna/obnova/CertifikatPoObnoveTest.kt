@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Potlačení dialogu volby Z do potvrzení výsledku a krok „Importujte certifikát“ (docs/43 kap. 2.3 kroky 8–9). */
class CertifikatPoObnoveTest {
    private class Prostredi(scope: TestScope) {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val spravce = SpravceObnovy(obnova, soubory, FakeObnovaRelace(), scope.backgroundScope)
        val jadro = FakeJadro()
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
    fun poPotvrzeniVysledkuZbydeKrokAVyzvaSeUkazeAzPoVolbeZ() = testVm {
        val p = Prostredi(this)
        p.jadro.fronta.stavFlow.value = p.jadro.fronta.stavFlow.value.copy(blokace = setOf(Blokace.CERT_NEPOUZITELNY))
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
        assertEquals(KrokCertifikatu.VYZVA, p.vm.krok.value)
        p.vm.zavrit()
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
        assertFalse(p.spravce.certifikatKrok.first())
    }

    @Test
    fun jePouzitelnyKlicKrokSeTiseUkonci() = testVm {
        val p = Prostredi(this)
        hotovo(p)
        p.spravce.potvrdVysledek()
        runCurrent()
        assertEquals(KrokCertifikatu.ZADNY, p.vm.krok.value)
        assertFalse(p.spravce.certifikatKrok.value)
    }

    @Test
    fun potvrzeniBezVysledkuNicNedela() = testVm {
        val p = Prostredi(this)
        p.spravce.potvrdVysledek()
        assertFalse(p.spravce.certifikatKrok.value)
    }
}
