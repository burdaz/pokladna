@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.certifikat.PruhKlice
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RocniExport
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.NapovedaCasu
import cz.ok3nko.pokladna.jadro.Pripravenost
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.ProdejUiState
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PripominkaExportuViewModelTest {
    private fun roky(vararg r: RocniExport) = ExportVysledek.Ok(r.toList())

    private fun rok(rok: Int, nepotvrzene: Int = 0) = TestovaciTovarny.rocniExport(rok, nepotvrzene)

    private fun jadro(vararg r: RocniExport) = FakeJadro().apply { export.pripominkyVysledek = roky(*r) }

    private fun vm(j: FakeJadro) = PripominkaExportuViewModel(FakeZdroj(j))

    @Test
    fun ukazeNejstarsiRokINepotvrzene() = testVm {
        val vm = vm(jadro(rok(2028), rok(2027, nepotvrzene = 3)))
        assertEquals(PripominkaExportu(2027, 3), vm.pripominka.value)
    }

    /** `core` vrací prázdný seznam v PLAYGROUNDu i v `JEN_OVERENI`. */
    @Test
    fun prazdnySeznamNicNeukaze() = testVm {
        assertNull(vm(jadro()).pripominka.value)
    }

    @Test
    fun poOvereniNeboPotvrzeniPruhZmizi() = testVm {
        val j = jadro(rok(2027))
        val vm = vm(j)
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
        // návrat z Exportu: `core` už rok nehlásí
        j.export.pripominkyVysledek = roky()
        vm.obnov()
        assertNull(vm.pripominka.value)
    }

    @Test
    fun odlozeniZapiseAUkazeDalsiRok() = testVm {
        val j = jadro(rok(2027), rok(2028))
        val vm = vm(j)
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2028, 0), vm.pripominka.value)
        vm.odloz(2028)
        assertNull(vm.pripominka.value)
        assertEquals(listOf("odloz:2027", "odloz:2028"), j.export.volani.filter { it.startsWith("odloz") })
    }

    @Test
    fun neuspesneOdlozeniPruhNecha() = testVm {
        val j = jadro(rok(2027))
        j.export.odlozVysledek = ExportVysledek.Chyba("X")
        val vm = vm(j)
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
    }

    @Test
    fun chybaNacteniSkryjePruhALogNemaTextVyjimky() = testVm {
        val log = mutableListOf<String>()
        val j = jadro(rok(2027))
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val vm = PripominkaExportuViewModel(FakeZdroj(j), logger)
        j.export.vyjimka = IllegalStateException("content://secret 12345")
        vm.obnov()
        assertNull(vm.pripominka.value)
        val vsechno = log.joinToString("\n")
        assertTrue("IllegalStateException" in vsechno, vsechno)
        assertFalse("secret" in vsechno, vsechno)
        assertFalse("12345" in vsechno, vsechno)

        j.export.vyjimka = null
        j.export.pripominkyVysledek = ExportVysledek.JenOvereni
        vm.obnov()
        assertNull(vm.pripominka.value)
    }

    /** Obnova procesu: ViewModel vznikne dřív než jádro a načte se sám po jeho otevření. */
    @Test
    fun poObnoveProcesuSeNacteAzSeOtevreDb() = testVm {
        val zdroj = FakeZdroj()
        val vm = PripominkaExportuViewModel(zdroj)
        vm.obnov()
        vm.odloz(2027)
        assertNull(vm.pripominka.value)
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro(rok(2027)))
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
    }

    @Test
    fun zkousceAPlatformeBezExportuSeNenabizi() {
        assertTrue(pripominkaNabizena(zkusebni = false, exportDostupny = true))
        assertFalse(pripominkaNabizena(zkusebni = true, exportDostupny = true))
        assertFalse(pripominkaNabizena(zkusebni = false, exportDostupny = false))
    }

    private fun ui(vararg pruhy: PruhProdeje, karta: KartaProdeje? = null) =
        ProdejUiState(pripravenost = Pripravenost(karta, pruhy.toList()))

    private fun fronta(odmitnute: Int = 0, po24h: Int = 0, po48h: Int = 0) =
        PruhProdeje.Fronta(blokace = null, odmitnute = odmitnute, po24h = po24h, po48h = po48h, opakovana8 = 0)

    @Test
    fun kritickaKartaNeboPruhMaPrednost() {
        val ok = PruhKlice.SKRYTO
        assertTrue(pripominkaNerusi(ui(), ok))
        assertTrue(pripominkaNerusi(ui(fronta(po24h = 2)), ok))
        assertTrue(pripominkaNerusi(ui(), PruhKlice.NEZJISTENO))

        assertFalse(pripominkaNerusi(ProdejUiState(), ok), "během načítání nic")
        assertFalse(pripominkaNerusi(ui(karta = KartaProdeje.ZARIZENI_CEKA), ok))
        assertFalse(pripominkaNerusi(ui(fronta(odmitnute = 1)), ok))
        assertFalse(pripominkaNerusi(ui(fronta(po48h = 1)), ok))
        assertFalse(pripominkaNerusi(ui(PruhProdeje.CasKriticke(600, NapovedaCasu.Zadna)), ok))
        val odlozena = UpozorneniPriOtevreni.OdlozeneDb(listOf("x.db"))
        assertFalse(pripominkaNerusi(ui(PruhProdeje.Upozorneni(odlozena)), ok))
        assertFalse(pripominkaNerusi(ui(), PruhKlice.KLIC_CHYBI))
        assertFalse(pripominkaNerusi(ui(), PruhKlice.BEZ_CERTIFIKATU))
    }
}
