package cz.ok3nko.pokladna.nastaveni

import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.NastaveniProdejeDocasne
import cz.ok3nko.pokladna.prodej.NastaveniProdejeJadro
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.vratka.VratkaViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NastaveniViewModelTest {
    private fun vm(
        ladici: Boolean = true,
        nastaveni: NastaveniProdeje = NastaveniProdejeDocasne(),
        zdroj: FakeZdroj = FakeZdroj(),
    ) = NastaveniViewModel(SestaveniInfo(overeneProTest(ladici = ladici)), nastaveni, zdroj)

    /** Řádky Údaje pokladny a Certifikát: po otevření DB, po návratu znovu, chyba čtení = jen popis. */
    @Test
    fun prehledSeNactePriKazdemZobrazeni() = testVm {
        val jadro = FakeJadro()
        val zdroj = FakeZdroj()
        val v = vm(zdroj = zdroj)
        v.nactiPrehled()
        assertEquals(PrehledNastaveni(), v.uiState.value.prehled)
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro)
        assertEquals(1, v.uiState.value.prehled.udaje?.idJednotky)
        assertNull(v.uiState.value.prehled.certifikatDo)
        jadro.cteniPokladny = CtenaPokladna.Existuje(UdajePokladny("CZ12345678", 291, "STANEK1", 2_000))
        jadro.certifikaty.aktivniInfo = InfoCertifikatu(1, "CZ12345678", 0, 99, "abcd", "CA")
        v.nactiPrehled()
        assertEquals(291, v.uiState.value.prehled.udaje?.idJednotky)
        assertEquals(99L, v.uiState.value.prehled.certifikatDo)
        jadro.cteniPokladny = CtenaPokladna.Nedostupna
        v.nactiPrehled()
        assertNull(v.uiState.value.prehled.udaje)
        // pásmo konce platnosti z `core` (docs/49)
        jadro.certifikaty.aktivniInfo =
            InfoCertifikatu(1, "CZ12345678", 0, 99, "abcd", "CA", PasmoCertifikatu.VELMI_BRZY)
        v.nactiPrehled()
        assertEquals(PasmoCertifikatu.VELMI_BRZY, v.uiState.value.prehled.certifikatPasmo)
    }

    private class Sestava(val jadro: FakeJadro, val nastaveni: NastaveniProdejeJadro, val vm: NastaveniViewModel)

    private fun TestScope.sestav(limit: Halere = Halere(100_000L)): Sestava {
        val jadro = FakeJadro().also { it.nastaveni.limitVratky = limit }
        val n = NastaveniProdejeJadro(FakeZdroj(jadro), backgroundScope)
        return Sestava(jadro, n, vm(nastaveni = n))
    }

    @Test
    fun diagnostikaDostupnaJenVLadicimSestaveni() = testVm {
        assertTrue(vm(ladici = true).uiState.value.diagnostikaDostupna)
        assertFalse(vm(ladici = false).uiState.value.diagnostikaDostupna)
    }

    @Test
    fun limitSeNactePriOtevreniJadra() = testVm {
        val s = sestav(Halere(250_000L))
        assertEquals(Halere(250_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun neotevreneJadroDavaVychoziLimit() = testVm {
        val n = NastaveniProdejeJadro(FakeZdroj(StavJadra.Neotevreno), backgroundScope)
        assertEquals(NastaveniProdeje.VYCHOZI_LIMIT_VRATKY, vm(nastaveni = n).uiState.value.limitVratky)
        assertEquals(ProdejVysledek.Nenakonfigurovano, n.nastavLimitVratkyBezDokladu(Halere(200_000L)))
    }

    @Test
    fun editaceZacneSAktualnimiKcAUlozi() = testVm {
        val s = sestav(Halere(250_000L))
        s.vm.zacniEditaciLimitu()
        assertEquals("2500", s.vm.uiState.value.editaceLimitu?.text)
        s.vm.zmenText("3 0a00")
        assertEquals("3000", s.vm.uiState.value.editaceLimitu?.text)
        s.vm.ulozLimit()
        assertEquals(listOf(Halere(300_000L)), s.jadro.nastaveni.ulozeneLimity)
        assertNull(s.vm.uiState.value.editaceLimitu)
        assertEquals(Halere(300_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun zruseniEditaceNicNeuklada() = testVm {
        val s = sestav()
        s.vm.zacniEditaciLimitu()
        s.vm.zmenText("5")
        s.vm.zrusEditaci()
        assertNull(s.vm.uiState.value.editaceLimitu)
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        assertEquals(Halere(100_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun prazdnePoleJeNeplatne() = testVm {
        val s = sestav()
        s.vm.zacniEditaciLimitu()
        s.vm.zmenText("")
        s.vm.ulozLimit()
        assertEquals(ChybaLimitu.NEPLATNE, s.vm.uiState.value.editaceLimitu?.chyba)
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        s.vm.zmenText("1")
        assertNull(s.vm.uiState.value.editaceLimitu?.chyba)
    }

    @Test
    fun mimoRozsahSeNeulozi() = testVm {
        val s = sestav()
        for (t in listOf("0", "1000001")) {
            s.vm.zacniEditaciLimitu()
            s.vm.zmenText(t)
            s.vm.ulozLimit()
            assertEquals(ChybaLimitu.MIMO_ROZSAH, s.vm.uiState.value.editaceLimitu?.chyba, t)
        }
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        assertEquals(Halere(100_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun hranicniHodnotyJsouPlatne() = testVm {
        val s = sestav()
        for (t in listOf("1", "1000000")) {
            s.vm.zacniEditaciLimitu()
            s.vm.zmenText(t)
            s.vm.ulozLimit()
            assertNull(s.vm.uiState.value.editaceLimitu, t)
        }
        assertEquals(listOf(Halere(100L), Halere(100_000_000L)), s.jadro.nastaveni.ulozeneLimity)
    }

    @Test
    fun chybaCoreZustaneVEditaci() = testVm {
        val s = sestav()
        s.jadro.nastaveni.nastavLimitVysledek = ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        s.vm.zacniEditaciLimitu()
        s.vm.ulozLimit()
        assertEquals(ChybaLimitu.MIMO_ROZSAH, s.vm.uiState.value.editaceLimitu?.chyba)
        s.jadro.nastaveni.nastavLimitVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        s.vm.ulozLimit()
        val e = s.vm.uiState.value.editaceLimitu
        assertEquals(ChybaLimitu.ULOZENI, e?.chyba)
        assertFalse(e?.uklada ?: true)
        assertEquals(Halere(100_000L), s.vm.uiState.value.limitVratky)
    }

    @Test
    fun jenOvereniANenakonfigurovanoNenabizejiOpakovani() = testVm {
        val s = sestav()
        for (v in listOf(ProdejVysledek.JenOvereni, ProdejVysledek.Nenakonfigurovano)) {
            s.jadro.nastaveni.nastavLimitVysledek = v
            s.vm.zacniEditaciLimitu()
            s.vm.ulozLimit()
            assertEquals(ChybaLimitu.NELZE_MENIT, s.vm.uiState.value.editaceLimitu?.chyba, "$v")
        }
    }

    @Test
    fun oddelovacSCislicemiZaNimJeNeplatnyAneslepujeSe() = testVm {
        val s = sestav()
        for (t in listOf("1,5", "1.000", "10,50", "1,000")) {
            s.vm.zacniEditaciLimitu()
            s.vm.zmenText(t)
            s.vm.ulozLimit()
            assertEquals(ChybaLimitu.NEPLATNE, s.vm.uiState.value.editaceLimitu?.chyba, t)
        }
        assertTrue(s.jadro.nastaveni.ulozeneLimity.isEmpty())
        // koncový oddělovač se ignoruje
        s.vm.zmenText("1500,")
        s.vm.ulozLimit()
        assertEquals(listOf(Halere(150_000L)), s.jadro.nastaveni.ulozeneLimity)
    }

    @Test
    fun ulozeniLimituDobehneAAktualizujeNastaveni() = testVm {
        val s = sestav()
        val brana = CompletableDeferred<Unit>()
        s.jadro.nastaveni.branaZapisuLimitu = brana
        s.vm.zacniEditaciLimitu()
        s.vm.zmenText("2000")
        s.vm.ulozLimit()
        // zápis běží v aplikačním scope; hodnota se po dokončení projeví v nastavení
        brana.complete(Unit)
        assertEquals(Halere(200_000L), s.nastaveni.limitVratkyBezDokladu.value)
    }

    // --- NastaveniProdejeJadro ---

    @Test
    fun limitSledujeVymenuJadraOtevrenoOteviraOtevreno() = testVm {
        val a = FakeJadro().also { it.nastaveni.limitVratky = Halere(200_000L) }
        val b = FakeJadro().also { it.nastaveni.limitVratky = Halere(300_000L) }
        val zdroj = FakeZdroj(a)
        val n = NastaveniProdejeJadro(zdroj, backgroundScope)
        assertEquals(Halere(200_000L), n.limitVratkyBezDokladu.value)
        zdroj.stavFlow.value = StavJadra.Otevira
        assertEquals(NastaveniProdeje.VYCHOZI_LIMIT_VRATKY, n.limitVratkyBezDokladu.value)
        zdroj.stavFlow.value = StavJadra.Otevreno(b)
        assertEquals(Halere(300_000L), n.limitVratkyBezDokladu.value)
    }

    @Test
    fun chybaCteniDaVychoziLimit() = testVm {
        val a = FakeJadro().also {
            it.nastaveni.limitVratky = Halere(200_000L)
            it.nastaveni.chybaCteniLimitu = true
        }
        val n = NastaveniProdejeJadro(FakeZdroj(a), backgroundScope)
        assertEquals(NastaveniProdeje.VYCHOZI_LIMIT_VRATKY, n.limitVratkyBezDokladu.value)
    }

    @Test
    fun zapisDoStarehoJadraPoVymeneNepreprieHodnotuNovehoJadra() = testVm {
        val a = FakeJadro().also { it.nastaveni.limitVratky = Halere(200_000L) }
        val b = FakeJadro().also { it.nastaveni.limitVratky = Halere(300_000L) }
        val zdroj = FakeZdroj(a)
        val n = NastaveniProdejeJadro(zdroj, backgroundScope)
        val brana = CompletableDeferred<Unit>()
        a.nastaveni.branaZapisuLimitu = brana
        val vysledek = async { n.nastavLimitVratkyBezDokladu(Halere(500_000L)) }
        zdroj.stavFlow.value = StavJadra.Otevreno(b)
        assertEquals(Halere(300_000L), n.limitVratkyBezDokladu.value)
        brana.complete(Unit)
        assertEquals(ProdejVysledek.Ok(Unit), vysledek.await())
        assertEquals(listOf(Halere(500_000L)), a.nastaveni.ulozeneLimity)
        assertEquals(Halere(300_000L), n.limitVratkyBezDokladu.value)
    }

    @Test
    fun vratkaViewModelZachytiZmenuLimituZaBehu() = testVm {
        val j = FakeJadro()
        val zdroj = FakeZdroj(j)
        val n = NastaveniProdejeJadro(zdroj, backgroundScope)
        val vm = VratkaViewModel(
            zdroj = zdroj,
            relace = ProdejRelace(zdroj, backgroundScope),
            nastaveni = n,
            sestaveni = SestaveniInfo(overeneProTest(ladici = true)),
        )
        backgroundScope.launch { vm.uiState.collect {} }
        assertEquals(Halere(100_000L), vm.uiState.value.limit)
        n.nastavLimitVratkyBezDokladu(Halere(50_000L))
        assertEquals(Halere(50_000L), vm.uiState.value.limit)
    }
}
