package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.NahledVydani
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePdfUctenky
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.FakeKreslic
import cz.ok3nko.pokladna.printing.FakePodminky
import cz.ok3nko.pokladna.printing.FakeTransport
import cz.ok3nko.pokladna.printing.FakeUloziste
import cz.ok3nko.pokladna.printing.FakeVydavatel
import cz.ok3nko.pokladna.printing.FakeZamek
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.ZadaniTisku
import cz.ok3nko.pokladna.printing.jakoBle
import cz.ok3nko.pokladna.printing.sPrijmem
import cz.ok3nko.pokladna.printing.testProfil
import cz.ok3nko.pokladna.printing.testProfilBle
import cz.ok3nko.pokladna.printing.testTextyStranky
import cz.ok3nko.pokladna.printing.testZadani
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Tisk z obrazovky Účtenka (docs/47 kap. 8) se skutečnou `TiskovaSluzba` nad fake porty. */
@OptIn(ExperimentalCoroutinesApi::class)
class UctenkaTiskViewModelTest {
    private class T(
        scope: TestScope,
        profil: ProfilTiskarny?,
        val transport: FakeTransport = FakeTransport(DruhPripojeni.BLE).jakoBle(),
    ) {
        val uloziste = FakeUloziste(profil)
        val vydavatel = FakeVydavatel()
        val jadro = FakeJadro()
        val pdf = FakePdfUctenky()
        val podminky = FakePodminky()
        val sluzba = TiskovaSluzba(
            transporty = listOf(transport),
            uloziste = uloziste,
            zamek = FakeZamek(),
            kreslic = FakeKreslic(),
            vydavatel = vydavatel,
            podminky = podminky,
            textyStranky = { testTextyStranky() },
            scope = scope,
            cas = scope.testTimeSource,
        )
        val tisk = TiskPlatformy(sluzba, uloziste, listOf(transport))

        init {
            jadro.historie.detaily[1] = detail(radek(1))
            jadro.uctenky.vydani = { _, _ ->
                VysledekUctenky.Ok(VydanaUctenka(testUctenka(), 1, zaznamenano = true, jeKopie = false))
            }
        }

        /** Data se zdrží, dokud se brána neotevře. */
        fun zadrz(): CompletableDeferred<Unit> {
            val brana = CompletableDeferred<Unit>()
            transport.spojeni.priZapisu = { poradi, _ -> if (poradi == 1) brana.await() }
            return brana
        }

        fun vm(tiskarna: TiskPlatformy? = tisk) = UctenkaViewModel(
            trzbaId = 1,
            zdroj = FakeZdroj(jadro),
            pdf = pdf,
            texty = { testTextyUctenky() },
            sdilej = {},
            tisk = tiskarna,
        )
    }

    private fun TestScope.sestav(profil: ProfilTiskarny? = testProfilBle()) = T(this, profil)

    private val UctenkaViewModel.prubeh get() = uiState.value.tisk.prubeh

    @Test
    fun bezPodporyTiskuSeNicNenabizi() = testVm {
        val t = sestav()
        val vm = t.vm(tiskarna = null)
        assertEquals(DostupnostTisku.NEPODPOROVANO, vm.uiState.value.tisk.dostupnost)
        vm.vytiskni()
        advanceUntilIdle()
        assertEquals(PrubehUctenky.Nic, vm.prubeh)
    }

    @Test
    fun tiskarnaSeZnovuCtePoNavratu() = testVm {
        val t = sestav(profil = null)
        val vm = t.vm()
        assertEquals(DostupnostTisku.BEZ_OVERENE, vm.uiState.value.tisk.dostupnost)
        t.uloziste.profil = testProfilBle()
        vm.poNavratu()
        assertEquals(DostupnostTisku.OVERENA, vm.uiState.value.tisk.dostupnost)
    }

    @Test
    fun chybaCteniProfiluNechaUctenku() = testVm {
        val t = sestav()
        t.uloziste.vyjimkaNacti = RuntimeException("x")
        val vm = t.vm()
        assertEquals(FazeUctenky.HOTOVO, vm.uiState.value.faze)
        assertEquals(DostupnostTisku.BEZ_OVERENE, vm.uiState.value.tisk.dostupnost)
    }

    @Test
    fun tiskVydavaJenSluzbaADalsiVydaniJeKopie() = testVm {
        val t = sestav()
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        assertEquals(PrubehUctenky.Hotovo(kopie = false, nouzove = false), vm.prubeh)
        assertTrue(vm.uiState.value.dalsiVydaniJeKopie)
        assertEquals(1, t.vydavatel.volani)
        assertEquals(0, t.jadro.uctenky.pocet(KanalUctenky.TISK))
    }

    @Test
    fun nouzovyTiskUkazeVarovaniBezPriznakuKopie() = testVm {
        val t = sestav()
        t.vydavatel.vysledek = {
            VysledekUctenky.Ok(VydanaUctenka(testUctenka(), null, zaznamenano = false, jeKopie = true))
        }
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.nouzove)
        assertFalse(vm.uiState.value.dalsiVydaniJeKopie)
    }

    @Test
    fun dvojiTuknutiJedenTiskAPdfBehemNejNejde() = testVm {
        val t = sestav()
        val brana = t.zadrz()
        val vm = t.vm()
        vm.vytiskni()
        vm.vytiskni()
        assertTrue(vm.uiState.value.tisk.tiskne)
        vm.poslatPdf()
        assertEquals(0, t.jadro.uctenky.pocet(KanalUctenky.PDF))
        brana.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, t.vydavatel.volani)
        assertIs<PrubehUctenky.Hotovo>(vm.prubeh)
    }

    @Test
    fun behemPdfNelzeTisknout() = testVm {
        val t = sestav()
        val vm = t.vm()
        vm.poslatPdf()
        vm.vytiskni()
        advanceUntilIdle()
        assertEquals(0, t.vydavatel.volani)
    }

    @Test
    fun prerusenyTiskPoZapisuOznaciDalsiJakoKopii() = testVm {
        val t = sestav()
        t.transport.spojeni.priZapisu = { poradi, _ -> if (poradi == 1) throw IllegalArgumentException() }
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        assertEquals(PrubehUctenky.Chyba(ChybaTisku.JINA, vydaniZapsano = true), vm.prubeh)
        assertTrue(vm.uiState.value.dalsiVydaniJeKopie)
    }

    @Test
    fun jinaUlohaJenBlokujeAJejiVysledekSeNepotvrzuje() = testVm {
        val t = sestav()
        val brana = t.zadrz()
        assertTrue(t.sluzba.tiskni(testZadani(trzba = 2)))
        val vm = t.vm()
        assertEquals(PrubehUctenky.CiziUloha(zkusebniStranka = false), vm.prubeh)
        vm.vytiskni()
        assertEquals(PrubehUctenky.CiziUloha(zkusebniStranka = false), vm.prubeh)
        brana.complete(Unit)
        advanceUntilIdle()
        assertEquals(PrubehUctenky.Nic, vm.prubeh)
        vm.onCleared()
        assertIs<StavTisku.Hotovo>(t.sluzba.stav.value)
    }

    @Test
    fun zkusebniStrankaMaVlastniHlasku() = testVm {
        val t = sestav()
        val brana = t.zadrz()
        assertTrue(t.sluzba.tiskni(ZadaniTisku.ZkusebniStranka))
        val vm = t.vm()
        assertEquals(PrubehUctenky.CiziUloha(zkusebniStranka = true), vm.prubeh)
        brana.complete(Unit)
    }

    @Test
    fun novyViewModelPrevezmeBeziciIKoncovyStav() = testVm {
        val t = sestav()
        val brana = t.zadrz()
        val prvni = t.vm()
        prvni.vytiskni()
        prvni.onCleared() // běžící tisk se neruší
        val druhy = t.vm()
        assertTrue(druhy.uiState.value.tisk.tiskne)
        brana.complete(Unit)
        advanceUntilIdle()
        assertIs<PrubehUctenky.Hotovo>(druhy.prubeh)
        val treti = t.vm()
        assertIs<PrubehUctenky.Hotovo>(treti.prubeh)
        assertTrue(treti.uiState.value.dalsiVydaniJeKopie)
        treti.onCleared()
        assertEquals(StavTisku.Necinny, t.sluzba.stav.value)
    }

    @Test
    fun pdfUzavreVysledekTisku() = testVm {
        val t = sestav()
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        vm.poslatPdf()
        assertEquals(PrubehUctenky.Nic, vm.prubeh)
        assertEquals(StavTisku.Necinny, t.sluzba.stav.value)
    }

    /** Displej po tisku ukazuje vytištěnou účtenku (mezitím mohl přijít POK), ne tu z otevření. */
    @Test
    fun poTiskuJeNaDisplejiVytistenaUctenka() = testVm {
        val t = sestav()
        val vytistena = VydanaUctenka(testUctenka(), 2, zaznamenano = true, jeKopie = false)
        t.vydavatel.vysledek = { VysledekUctenky.Ok(vytistena) }
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        assertSame(vytistena.uctenka, vm.uiState.value.uctenka)
    }

    @Test
    fun prerusenyNouzovyTiskVaruje() = testVm {
        val t = sestav()
        val nouzova = VydanaUctenka(testUctenka(), null, zaznamenano = false, jeKopie = true)
        t.vydavatel.vysledek = { VysledekUctenky.Ok(nouzova) }
        t.transport.spojeni.priZapisu = { poradi, _ -> if (poradi == 1) throw IllegalArgumentException() }
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals(PrubehUctenky.Chyba(ChybaTisku.JINA, vydaniZapsano = false), s.tisk.prubeh)
        assertTrue(s.nouzove)
        assertFalse(s.dalsiVydaniJeKopie)
        assertSame(nouzova.uctenka, s.uctenka)
    }

    @Test
    fun chybaBluetoothSeUzavreAzKdyzPomine() = testVm {
        val t = sestav()
        val vm = t.vm()
        t.podminky.chyba = ChybaTisku.CHYBI_OPRAVNENI
        vm.vytiskni()
        advanceUntilIdle()
        vm.poZmeneBluetooth(StavBluetoothUi.CHYBI_OPRAVNENI)
        assertIs<PrubehUctenky.Chyba>(vm.prubeh)
        vm.poZmeneBluetooth(StavBluetoothUi.VYPNUTY)
        assertEquals(PrubehUctenky.Nic, vm.prubeh)
        t.podminky.chyba = ChybaTisku.BT_VYPNUTY
        vm.vytiskni()
        advanceUntilIdle()
        vm.poZmeneBluetooth(StavBluetoothUi.VYPNUTY)
        assertIs<PrubehUctenky.Chyba>(vm.prubeh)
        vm.poZmeneBluetooth(StavBluetoothUi.ZAPNUTY)
        assertEquals(PrubehUctenky.Nic, vm.prubeh)
        assertEquals(StavTisku.Necinny, t.sluzba.stav.value)
        assertEquals(0, t.vydavatel.volani, "tisk se sám nespustí")
    }

    @Test
    fun zapnuteBluetoothNezavreJinouChybu() = testVm {
        val t = sestav()
        t.podminky.chyba = ChybaTisku.BT_NEPODPOROVAN
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        vm.poZmeneBluetooth(StavBluetoothUi.ZAPNUTY)
        assertIs<PrubehUctenky.Chyba>(vm.prubeh)
    }

    /** Upozornění na KOPII mlčí během tisku originálu i vedle chyby, která totéž už říká. */
    @Test
    fun upozorneniNaKopiiNeniBehemTisku() = testVm {
        val t = sestav()
        val brana = t.zadrz()
        t.vm().vytiskni()
        t.jadro.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(true, false, null))
        val druhy = t.vm()
        assertTrue(druhy.uiState.value.dalsiVydaniJeKopie)
        assertFalse(druhy.uiState.value.upozornitNaKopii)
        brana.complete(Unit)
        advanceUntilIdle()
        assertTrue(druhy.uiState.value.upozornitNaKopii)
        val poChybe = UctenkaUiState(
            dalsiVydaniJeKopie = true,
            tisk = TiskUctenky(prubeh = PrubehUctenky.Chyba(ChybaTisku.PRERUSENO, vydaniZapsano = true)),
        )
        assertFalse(poChybe.upozornitNaKopii)
    }

    /** Tiskárna přes SPP, která už odpovídala (`potvrzujeKonec`), ale tentokrát na konec úlohy neodpoví. */
    private fun TestScope.sestavSppBezOdpovedi(): T {
        val transport = FakeTransport(DruhPripojeni.SPP)
        transport.spojeni.sPrijmem(testTimeSource).odpoved = null
        return T(this, testProfil().copy(potvrzujeKonec = true), transport)
    }

    @Test
    fun nepotvrzenyKonecUkazeVarovaniANemeniKopiiAniVydani() = testVm {
        val t = sestavSppBezOdpovedi()
        val vm = t.vm()
        vm.vytiskni()
        advanceUntilIdle()
        val hotovo = assertIs<PrubehUctenky.Hotovo>(vm.prubeh)
        assertTrue(hotovo.nepotvrzenyKonec)
        assertFalse(hotovo.kopie, "varování nemění, co se vytisklo")
        assertFalse(hotovo.nouzove)
        assertEquals(1, t.vydavatel.volani)
        assertTrue(vm.uiState.value.dalsiVydaniJeKopie)
        // věta o KOPII je součástí varování, nezobrazí se podruhé
        assertFalse(vm.uiState.value.upozornitNaKopii)
        // nic se samo nespustí
        advanceTimeBy(120_000)
        assertEquals(1, t.vydavatel.volani)
    }

    @Test
    fun zrusitVDotiskuUkonciCekaniAHotovoJeNepotvrzene() = testVm {
        val t = sestavSppBezOdpovedi()
        val vm = t.vm()
        vm.vytiskni()
        advanceTimeBy(500)
        assertEquals(PrubehUctenky.Dotisk(cekaNaPotvrzeni = true), vm.prubeh)
        assertTrue(vm.uiState.value.tisk.tiskne)
        vm.zrusTisk()
        advanceTimeBy(200)
        val hotovo = assertIs<PrubehUctenky.Hotovo>(vm.prubeh)
        assertTrue(hotovo.nepotvrzenyKonec)
        assertEquals(1, t.vydavatel.volani)
    }

    @Test
    fun uTiskarnyKteraNeodpovidaSeNicNeCekaAZrusitSeNenabizi() = testVm {
        val transport = FakeTransport(DruhPripojeni.SPP)
        transport.spojeni.sPrijmem(testTimeSource).odpoved = null
        val t = T(this, testProfil(), transport)
        val vm = t.vm()
        vm.vytiskni()
        advanceTimeBy(500)
        assertEquals(PrubehUctenky.Dotisk(cekaNaPotvrzeni = false), vm.prubeh)
        advanceUntilIdle()
        assertFalse(assertIs<PrubehUctenky.Hotovo>(vm.prubeh).nepotvrzenyKonec)
    }

    /** Nastavení vrací nepotvrzené zrychlení až po svém zavření. */
    @Test
    fun overeniVraceneTesnePoNavratuSeNacte() = testVm {
        val t = sestav(profil = testProfilBle(overeno = false))
        val vm = t.vm()
        advanceUntilIdle()
        vm.poNavratu()
        t.uloziste.profil = testProfilBle()
        assertEquals(DostupnostTisku.BEZ_OVERENE, vm.uiState.value.tisk.dostupnost)
        advanceUntilIdle()
        assertEquals(DostupnostTisku.OVERENA, vm.uiState.value.tisk.dostupnost)
    }

    /** Nové načtení po doplnění údajů prodejce nesmí tisk z obrazovky odebrat. */
    @Test
    fun doplneniProdejceNechaTiskarnu() = testVm {
        val t = sestav()
        t.jadro.uctenky.nahled = VysledekUctenky.ProdejceNenastaven
        val vm = t.vm()
        assertEquals(FazeUctenky.PRODEJCE_CHYBI, vm.uiState.value.faze)
        t.jadro.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(false, false, null))
        vm.poNavratu()
        advanceUntilIdle()
        assertEquals(FazeUctenky.HOTOVO, vm.uiState.value.faze)
        assertEquals(DostupnostTisku.OVERENA, vm.uiState.value.tisk.dostupnost)
    }
}
