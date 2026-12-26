package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.DenikTisku
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.EscPos
import cz.ok3nko.pokladna.printing.FakeKreslic
import cz.ok3nko.pokladna.printing.FakePodminky
import cz.ok3nko.pokladna.printing.FakeTransport
import cz.ok3nko.pokladna.printing.FakeUloziste
import cz.ok3nko.pokladna.printing.FakeVydavatel
import cz.ok3nko.pokladna.printing.FakeZamek
import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.printing.TEST_BLE_CIL
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.TransportTisku
import cz.ok3nko.pokladna.printing.UlozisteTiskarny
import cz.ok3nko.pokladna.printing.VysledekPripojeni
import cz.ok3nko.pokladna.printing.ZapisOdmitnut
import cz.ok3nko.pokladna.printing.jakoBle
import cz.ok3nko.pokladna.printing.testProfil
import cz.ok3nko.pokladna.printing.testProfilBle
import cz.ok3nko.pokladna.printing.testTextyStranky
import cz.ok3nko.pokladna.printing.testZadani
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Nastavení › Tiskárna s Bluetooth LE (docs/47 kap. 5.3, 7.1, 13.4 O3, 13.6). */
@OptIn(ExperimentalCoroutinesApi::class)
class TiskarnaBleViewModelTest {
    /** BLE transport s řízeným hledáním; deník zaznamená konec hledání a připojení. */
    private class Ble(val zaklad: FakeTransport, private val denik: DenikTisku) : TransportTisku by zaklad {
        var hledani: Flow<List<KandidatTiskarny>> = flowOf(listOf(BLE_TISKARNA, BLE_JINE))

        override fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>> = flow {
            try {
                hledani.collect { emit(it) }
            } finally {
                denik.pridej("konec hledani")
            }
        }
    }

    private class Spp(private val zaklad: FakeTransport) : TransportTisku by zaklad {
        override fun kandidati(trvaniMs: Long) = flowOf(emptyList<KandidatTiskarny>())
    }

    /** Úložiště s háčkem po uložení (např. cizí tisk, který obsadí službu). */
    private class Ulozeni(val fake: FakeUloziste) : UlozisteTiskarny by fake {
        var poUlozeni: () -> Unit = {}
        var selhavaUprava = false

        override suspend fun uloz(p: ProfilTiskarny) = fake.uloz(p).also { poUlozeni() }

        override suspend fun uprav(zmena: (ProfilTiskarny) -> ProfilTiskarny?) = !selhavaUprava && fake.uprav(zmena)
    }

    private class Sestava(
        val vm: TiskarnaViewModel,
        val uloziste: FakeUloziste,
        val ble: Ble,
        val denik: DenikTisku,
        val sluzba: TiskovaSluzba,
        val ulozeni: Ulozeni,
    ) {
        val stav get() = vm.uiState.value
        val profil get() = uloziste.profil!!
    }

    private fun TestScope.sestav(profil: ProfilTiskarny? = null): Sestava {
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        val denik = DenikTisku()
        val ble = Ble(FakeTransport(DruhPripojeni.BLE, denik).jakoBle(), denik)
        val transporty = listOf(Spp(FakeTransport()), ble)
        val uloziste = FakeUloziste(profil)
        val ulozeni = Ulozeni(uloziste)
        val sluzba = TiskovaSluzba(
            transporty,
            ulozeni,
            FakeZamek(),
            FakeKreslic(),
            FakeVydavatel(),
            FakePodminky(),
            { testTextyStranky() },
            scope,
            testScheduler.timeSource,
        )
        val vm = TiskarnaViewModel(TiskPlatformy(sluzba, ulozeni, transporty), scope)
        return Sestava(vm, uloziste, ble, denik, sluzba, ulozeni)
    }

    private fun po20B() = testProfilBle().copy(paketB = ProfilTiskarny.PAKET_BLE)

    private fun textovy() = po20B().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)

    private fun TestScope.zrychli(s: Sestava) {
        s.vm.zrychlit()
        advanceUntilIdle()
    }

    private fun TestScope.odpovez(s: Sestava, o: OdpovedTisku) {
        s.vm.odpovez(o)
        advanceUntilIdle()
    }

    @Test
    fun overenyProfilPo20BNabidneZrychleniIPoNovemOtevreni() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        assertFalse(s.stav.lzeZrychlit)
        assertTrue(s.stav.nabidnoutZrychleni)
    }

    @Test
    fun zvysenaProdlevaAniZapisBezOdezvyNabidkuNemaji() = testVm {
        val zpomaleny = sestav(po20B().copy(prodlevaMs = 25))
        advanceUntilIdle()
        assertFalse(zpomaleny.stav.nabidnoutZrychleni)

        val bezOdezvy = sestav(po20B().sCilem(TEST_BLE_CIL.copy(sOdezvou = false)).copy(overeno = true))
        advanceUntilIdle()
        assertFalse(bezOdezvy.stav.nabidnoutZrychleni)
    }

    @Test
    fun prvniKrokZvetsiJenBlokBezOtazkyNaZnacky() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        zrychli(s)
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertEquals(360, s.profil.paketB)
        assertFalse(s.profil.preskakovatPrazdne)
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertEquals(360, s.profil.paketB)
        assertTrue(s.profil.overeno)
    }

    @Test
    fun spatnaOdpovedVratiProfilANabidkuSkryje() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        zrychli(s)
        odpovez(s, OdpovedTisku.NESMYSLY)
        assertEquals(po20B(), s.profil.copy(zmerenoBps = null, mozneRozpracovano = false))
        assertTrue(s.profil.mozneRozpracovano, "tiskárna může čekat na zbytek pruhu")
        assertFalse(s.stav.nabidnoutZrychleni)
        assertEquals(ZpravaTiskarny.ZrychleniSelhalo, s.stav.zprava)
    }

    @Test
    fun prerusenyTiskPoPreskakovaniS500BNabidkuSkryje() = testVm {
        val s = sestav(po20B().copy(paketB = 500))
        advanceUntilIdle()
        s.ble.zaklad.spojeni.priZapisu = { poradi, _ -> if (poradi == 3) throw ZapisOdmitnut() }
        s.uloziste.profil = po20B().copy(paketB = 500, zmerenoBps = 100)
        s.vm.obnov()
        advanceUntilIdle()
        assertTrue(s.stav.nabidnoutZrychleni, "pomalý tisk, zbývá přeskakování")
        zrychli(s)
        assertEquals(TiskUi.Chyba(ChybaTisku.PRERUSENO), s.stav.tisk)
        assertEquals(500, s.profil.paketB)
        assertFalse(s.profil.preskakovatPrazdne)
        assertTrue(s.profil.mozneRozpracovano)
        assertFalse(s.stav.nabidnoutZrychleni)
        assertEquals(ZpravaTiskarny.ZrychleniSelhalo, s.stav.zprava)
    }

    @Test
    fun nedostupnaTiskarnaNabidkuNecha() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.priPripojeni = { VysledekPripojeni.Nedostupna }
        zrychli(s)
        assertEquals(TiskUi.Chyba(ChybaTisku.NEDOSTUPNA), s.stav.tisk)
        assertEquals(po20B(), s.profil)
        assertFalse(s.profil.mozneRozpracovano, "nic se neposlalo")
        assertTrue(s.stav.nabidnoutZrychleni)
        assertEquals(ZpravaTiskarny.Vraceno, s.stav.zprava)
    }

    @Test
    fun zrusenyTiskNabidkuNecha() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.priPripojeni = { awaitCancellation() }
        s.vm.zrychlit()
        advanceTimeBy(100)
        s.vm.zrusTisk()
        advanceUntilIdle()
        assertEquals(TiskUi.Chyba(ChybaTisku.ZRUSENO), s.stav.tisk)
        assertEquals(po20B(), s.profil)
        assertFalse(s.profil.mozneRozpracovano, "nic se neposlalo")
        assertTrue(s.stav.nabidnoutZrychleni)
    }

    @Test
    fun nespustenyTiskNabidkuNecha() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.priPripojeni = { awaitCancellation() }
        // službu obsadí cizí tisk mezi uložením zkoušeného profilu a spuštěním stránky
        s.ulozeni.poUlozeni = {
            s.ulozeni.poUlozeni = {}
            s.sluzba.tiskni(testZadani())
        }
        s.vm.zrychlit()
        advanceTimeBy(100)
        assertEquals(po20B(), s.profil)
        assertFalse(s.stav.zrychleniSelhalo)
        s.sluzba.zrus()
        advanceUntilIdle()
        assertTrue(s.stav.nabidnoutZrychleni)
    }

    @Test
    fun poNeuspechuARychlemTextuJdeDiakritikaZpetPo20B() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        zrychli(s)
        odpovez(s, OdpovedTisku.NESMYSLY)
        s.vm.rychlyTisk()
        advanceUntilIdle()
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertEquals(RezimTisku.TEXT_BEZ_DIAKRITIKY, s.profil.rezim)
        assertTrue(s.stav.zrychleniSelhalo, "textová stránka o bloku nic neříká")
        assertFalse(s.stav.zpetSVetsimBlokem)

        s.vm.sDiakritikou()
        advanceUntilIdle()
        assertEquals(RezimTisku.RASTR, s.profil.rezim)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)

        odpovez(s, OdpovedTisku.V_PORADKU)
        assertFalse(s.stav.zrychleniSelhalo, "rastrová stránka v pořádku")
        assertTrue(s.stav.nabidnoutZrychleni)
    }

    @Test
    fun navratZTextuUlozRastrASkutecnyBlok() = testVm {
        val s = sestav(textovy())
        advanceUntilIdle()
        assertTrue(s.stav.zpetSVetsimBlokem)
        s.ble.zaklad.maxZapisB = 182
        s.vm.sDiakritikou()
        advanceUntilIdle()
        assertEquals(360, s.profil.paketB)
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertEquals(RezimTisku.RASTR, s.profil.rezim)
        assertEquals(182, s.profil.paketB)
        assertTrue(s.profil.overeno)
    }

    @Test
    fun neuspesnyNavratZTextuVratiTextovyRezim() = testVm {
        val s = sestav(textovy())
        advanceUntilIdle()
        s.vm.sDiakritikou()
        advanceUntilIdle()
        odpovez(s, OdpovedTisku.NIC_NEVYJELO)
        assertEquals(RezimTisku.TEXT_BEZ_DIAKRITIKY, s.profil.rezim)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertTrue(s.profil.overeno)
        assertEquals(ZpravaTiskarny.ZustavaText, s.stav.zprava)
        assertTrue(s.profil.mozneRozpracovano)
        assertFalse(s.stav.zpetSVetsimBlokem)
    }

    @Test
    fun opusteniObrazovkyUOtazkyVratiTextovyRezim() = testVm {
        val s = sestav(textovy())
        advanceUntilIdle()
        s.vm.sDiakritikou()
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        s.vm.onCleared()
        advanceUntilIdle()
        assertEquals(RezimTisku.TEXT_BEZ_DIAKRITIKY, s.profil.rezim)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertTrue(s.profil.overeno)
        assertTrue(s.profil.mozneRozpracovano, "zkoušel se rastr s větším blokem")
    }

    @Test
    fun opusteniObrazovkyZaTiskuVratiTextovyRezim() = testVm {
        val s = sestav(textovy())
        advanceUntilIdle()
        s.ble.zaklad.priPripojeni = { awaitCancellation() }
        s.vm.sDiakritikou()
        advanceTimeBy(100)
        assertEquals(RezimTisku.RASTR, s.profil.rezim)
        s.vm.onCleared()
        advanceTimeBy(100)
        assertEquals(RezimTisku.TEXT_BEZ_DIAKRITIKY, s.profil.rezim)
        assertTrue(s.profil.overeno)
        s.sluzba.zrus()
        advanceUntilIdle()
    }

    @Test
    fun ulozeSeJenSkutecnyBlokAMalyNabidnePreskakovani() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.maxZapisB = 100
        zrychli(s)
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertEquals(100, s.profil.paketB)
        assertTrue(s.profil.overeno)
        assertTrue(s.stav.blokNedostupny)
        assertTrue(s.stav.nabidnoutZrychleni, "zbývá přeskakování")
    }

    /** Spojení s MTU 23: první „Zrychlit tisk“ blok nezvětší, skončí otázkou po „V pořádku“. */
    private fun TestScope.sMalymMtu(): Sestava {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.maxZapisB = ProfilTiskarny.PAKET_BLE
        zrychli(s)
        assertIs<TiskUi.Otazka>(s.stav.tisk, "krok s blokem se na značky neptá")
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertFalse(s.profil.preskakovatPrazdne)
        assertTrue(s.profil.overeno)
        assertTrue(s.stav.blokNedostupny)
        assertTrue(s.stav.lzeZrychlit)
        assertTrue(s.stav.nabidnoutZrychleni)

        zrychli(s)
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertTrue(s.profil.preskakovatPrazdne)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB, "blok se nezvětšil")
        return s
    }

    private fun TestScope.overZeSeNicNenabizi(s: Sestava) {
        assertFalse(s.stav.lzeZrychlit)
        assertFalse(s.stav.nabidnoutZrychleni)
        val pred = s.uloziste.ulozene.size
        zrychli(s)
        assertEquals(pred, s.uloziste.ulozene.size, "není co zkoušet")
        assertEquals(TiskUi.Nic, s.stav.tisk)
    }

    private fun TestScope.odpovezZnacky(s: Sestava, o: OdpovedZnacek) {
        s.vm.odpovezZnacky(o)
        advanceUntilIdle()
    }

    @Test
    fun maleMtuPreskakovaniSeStejnymiMezeramiANabidkaSeNezacykli() = testVm {
        val s = sMalymMtu()
        odpovezZnacky(s, OdpovedZnacek.STEJNE)
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertTrue(s.profil.preskakovatPrazdne)
        assertTrue(s.profil.overeno)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        overZeSeNicNenabizi(s)
    }

    @Test
    fun maleMtuSRuznymiMezeramiUzNicNenabizi() = testVm {
        val s = sMalymMtu()
        odpovezZnacky(s, OdpovedZnacek.RUZNE)
        assertEquals(PosunEscJ.NESEDI, s.profil.posunEscJ)
        assertFalse(s.profil.preskakovatPrazdne)
        assertTrue(s.profil.overeno)
        overZeSeNicNenabizi(s)
    }

    @Test
    fun maleMtuSNecitelnouStrankouUzNicNenabizi() = testVm {
        val s = sMalymMtu()
        odpovezZnacky(s, OdpovedZnacek.NECITELNE)
        assertEquals(PosunEscJ.NEOVERENO, s.profil.posunEscJ)
        assertFalse(s.profil.preskakovatPrazdne)
        assertTrue(s.profil.overeno, "vrátil se ověřený profil")
        assertTrue(s.stav.zrychleniSelhalo)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        // jen nenabízí: nový zkušební tisk s „V pořádku“ příznak zruší (docs/47 kap. 13.7)
        assertFalse(s.stav.lzeZrychlit)
        assertFalse(s.stav.nabidnoutZrychleni)
    }

    @Test
    fun maleMtuUTiskarnySNesedicimPosunemNenabiziNic() = testVm {
        val s = sestav(po20B().copy(posunEscJ = PosunEscJ.NESEDI))
        advanceUntilIdle()
        s.ble.zaklad.maxZapisB = ProfilTiskarny.PAKET_BLE
        zrychli(s)
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertTrue(s.stav.blokNedostupny)
        overZeSeNicNenabizi(s)
    }

    @Test
    fun dalsiUlohaPoRozsypaneStranceZacneVyplni() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        zrychli(s)
        odpovez(s, OdpovedTisku.NESMYSLY)
        val pred = s.ble.zaklad.spojeni.data.size
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        val dalsi = s.ble.zaklad.spojeni.data.drop(pred)
        val vypln = EscPos.vypln().bajty
        assertContentEquals((vypln + EscPos.init().bajty).toList(), dalsi.take(vypln.size + EscPos.init().bajty.size))
    }

    @Test
    fun prerusenyNavratZTextuVratiTextovyRezim() = testVm {
        val s = sestav(textovy())
        advanceUntilIdle()
        s.ble.zaklad.spojeni.priZapisu = { poradi, _ -> if (poradi == 3) throw ZapisOdmitnut() }
        s.vm.sDiakritikou()
        advanceUntilIdle()
        assertEquals(TiskUi.Chyba(ChybaTisku.PRERUSENO), s.stav.tisk)
        assertEquals(RezimTisku.TEXT_BEZ_DIAKRITIKY, s.profil.rezim)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertTrue(s.profil.overeno)
        assertEquals(ZpravaTiskarny.ZustavaText, s.stav.zprava)
    }

    @Test
    fun nepodareneVraceniTextuNechaOtazkuAOpakovanaOdpovedHoVrati() = testVm {
        val s = sestav(textovy())
        advanceUntilIdle()
        s.vm.sDiakritikou()
        advanceUntilIdle()
        val zkouseny = s.profil
        s.ulozeni.selhavaUprava = true
        odpovez(s, OdpovedTisku.NESMYSLY)
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertTrue(s.stav.chybaUlozeni)
        assertEquals(zkouseny, s.profil)
        assertNull(s.stav.zprava)

        s.ulozeni.selhavaUprava = false
        odpovez(s, OdpovedTisku.NESMYSLY)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertFalse(s.stav.chybaUlozeni)
        assertEquals(RezimTisku.TEXT_BEZ_DIAKRITIKY, s.profil.rezim)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertTrue(s.profil.overeno)
        assertEquals(ZpravaTiskarny.ZustavaText, s.stav.zprava)
    }

    @Test
    fun navratZTextuSRucnimPreskakovanimSeNaZnackyNepta() = testVm {
        val s = sestav(textovy().copy(preskakovatPrazdne = true))
        advanceUntilIdle()
        s.vm.sDiakritikou()
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertEquals(360, s.profil.paketB)
        assertFalse(s.profil.preskakovatPrazdne, "s neověřenou jednotkou se zkouší jen blok")
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertTrue(s.profil.overeno)
        assertFalse(s.profil.preskakovatPrazdne)
    }

    /** Ručně zapnuté přeskakování po 20 B: už krok s blokem se ptá na značky. */
    @Test
    fun ruzneMezeryPriKrokuSBlokemNechajiNabidkuBloku() = testVm {
        val s = sestav(po20B().copy(preskakovatPrazdne = true))
        advanceUntilIdle()
        zrychli(s)
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertEquals(360, s.profil.paketB)
        odpovezZnacky(s, OdpovedZnacek.RUZNE)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertEquals(PosunEscJ.NESEDI, s.profil.posunEscJ)
        assertFalse(s.profil.preskakovatPrazdne)
        assertTrue(s.profil.overeno)
        assertFalse(s.profil.mozneRozpracovano)
        assertTrue(s.stav.lzeZrychlit)
        assertTrue(s.stav.nabidnoutZrychleni)

        zrychli(s)
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertEquals(360, s.profil.paketB)
        assertFalse(s.profil.preskakovatPrazdne)
    }

    /** Oba příznaky o zrychlení: malý blok a nečitelná stránka s přeskakováním. */
    private fun TestScope.sObemaPriznaky(): Sestava {
        val s = sMalymMtu()
        odpovezZnacky(s, OdpovedZnacek.NECITELNE)
        assertTrue(s.stav.zrychleniSelhalo)
        assertTrue(s.stav.blokNedostupny)
        return s
    }

    @Test
    fun rucniZmenaProfiluZrusiPriznakyZrychleni() = testVm {
        val s = sObemaPriznaky()
        // stejná hodnota nic nemění
        s.vm.nastavPreskakovani(false)
        advanceUntilIdle()
        assertTrue(s.stav.zrychleniSelhalo)
        assertTrue(s.stav.blokNedostupny)

        s.vm.nastavPreskakovani(true)
        advanceUntilIdle()
        assertFalse(s.stav.zrychleniSelhalo)
        assertFalse(s.stav.blokNedostupny)
    }

    @Test
    fun jinaTiskarnaZrusiPriznakyZrychleni() = testVm {
        val s = sObemaPriznaky()
        s.vm.vyber(BLE_TISKARNA)
        advanceUntilIdle()
        assertEquals(BLE_TISKARNA.adresa, s.profil.adresa)
        assertFalse(s.stav.zrychleniSelhalo)
        assertFalse(s.stav.blokNedostupny)
    }

    @Test
    fun opusteniObrazovkyUOtazkyPoZrychleniVratiBlok() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        zrychli(s)
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertEquals(360, s.profil.paketB)
        s.vm.onCleared()
        advanceUntilIdle()
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertEquals(RezimTisku.RASTR, s.profil.rezim)
        assertTrue(s.profil.overeno)
        assertTrue(s.profil.mozneRozpracovano, "o stránce se neví, jestli vyšla")
    }

    @Test
    fun opusteniObrazovkyUOtazkyNaZnackyVratiPreskakovani() = testVm {
        val s = sMalymMtu()
        s.vm.onCleared()
        advanceUntilIdle()
        assertFalse(s.profil.preskakovatPrazdne)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertTrue(s.profil.overeno)
        assertTrue(s.profil.mozneRozpracovano)
    }

    @Test
    fun opusteniObrazovkyZaTiskuPoZrychleniVratiBlok() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.priPripojeni = { awaitCancellation() }
        s.vm.zrychlit()
        advanceTimeBy(100)
        assertEquals(360, s.profil.paketB)
        s.vm.onCleared()
        advanceTimeBy(100)
        assertEquals(ProfilTiskarny.PAKET_BLE, s.profil.paketB)
        assertTrue(s.profil.overeno)
        s.sluzba.zrus()
        advanceUntilIdle()
    }

    @Test
    fun poBlokuAsponSto80JdeDalsiKrokPreskakovani() = testVm {
        val s = sestav(po20B())
        advanceUntilIdle()
        s.ble.zaklad.maxZapisB = 182
        zrychli(s)
        odpovez(s, OdpovedTisku.V_PORADKU)
        assertEquals(182, s.profil.paketB)
        assertTrue(s.stav.nabidnoutZrychleni)
        zrychli(s)
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertTrue(s.profil.preskakovatPrazdne)
    }

    @Test
    fun hledaniNajdeZarizeniVOkoliAPoSkonceniJeNechaVidet() = testVm {
        val s = sestav()
        s.vm.otevriVyber()
        assertTrue(s.stav.vyber.lzeHledat)
        s.vm.hledej()
        advanceUntilIdle()
        assertEquals(listOf(BLE_TISKARNA, BLE_JINE), s.stav.vyber.okoli)
        assertFalse(s.stav.vyber.hledani)
        assertTrue(s.stav.vyber.prohledano)
        assertFalse(s.stav.vyber.chybaHledani)
    }

    @Test
    fun hledaniSeNespustiSeZavrenymVyberem() = testVm {
        val s = sestav()
        s.vm.hledej()
        advanceUntilIdle()
        assertTrue(s.stav.vyber.okoli.isEmpty())
        assertFalse(s.stav.vyber.prohledano)
    }

    @Test
    fun chybaHledaniSeUkaze() = testVm {
        val s = sestav()
        s.ble.hledani = flow { throw IllegalStateException("odebráno") }
        s.vm.otevriVyber()
        s.vm.hledej()
        advanceUntilIdle()
        assertTrue(s.stav.vyber.chybaHledani)
        assertFalse(s.stav.vyber.hledani)
    }

    @Test
    fun neznameBleZarizeniJenPoPotvrzeniATiskarnaHned() = testVm {
        val s = sestav()
        s.vm.otevriVyber()
        s.vm.hledej()
        advanceUntilIdle()
        s.vm.vyber(BLE_JINE)
        advanceUntilIdle()
        assertEquals(BLE_JINE, s.stav.potvrditKandidata)
        assertNull(s.uloziste.profil)

        s.vm.zrusKandidata()
        s.vm.vyber(BLE_TISKARNA)
        advanceUntilIdle()
        val p = s.uloziste.profil!!
        assertEquals(DruhPripojeni.BLE, p.druh)
        assertEquals(BLE_TISKARNA.adresa, p.adresa)
        assertEquals(ProfilTiskarny.PAKET_BLE, p.paketB, "výchozí paket 20 B (CLAUDE.md)")
        assertEquals(TEST_BLE_CIL, p.ble, "cíl doplnila zkušební stránka")
        assertIs<TiskUi.Otazka>(s.stav.tisk)
    }

    @Test
    fun vyberBehemHledaniHledaniUkonciPredPripojenim() = testVm {
        val s = sestav()
        s.ble.hledani = flow {
            emit(listOf(BLE_TISKARNA))
            awaitCancellation()
        }
        s.vm.otevriVyber()
        s.vm.hledej()
        advanceTimeBy(100)
        assertTrue(s.stav.vyber.hledani)
        s.vm.vyber(BLE_TISKARNA)
        advanceUntilIdle()
        val poradi = s.denik.udalosti.filter { it == "konec hledani" || it == "pripoj" }
        assertEquals(listOf("konec hledani", "pripoj"), poradi)
        assertFalse(s.stav.vyber.otevreny)
    }

    @Test
    fun prepnutiZapisuSOdezvouZmeniCilARusiOvereni() = testVm {
        val s = sestav(testProfilBle().copy(prodlevaMs = 0))
        advanceUntilIdle()
        s.vm.nastavZapisSOdezvou(false)
        advanceUntilIdle()
        val p = s.uloziste.profil!!
        assertFalse(p.ble!!.sOdezvou)
        assertFalse(p.overeno)
        assertEquals(ProfilTiskarny.PRODLEVA_BLE, p.prodlevaMs, "bez odezvy výchozí prodleva")

        s.vm.nastavZapisSOdezvou(true)
        advanceUntilIdle()
        assertTrue(s.uloziste.profil!!.ble!!.sOdezvou)
        assertEquals(0, s.uloziste.profil!!.prodlevaMs)
    }

    @Test
    fun ruzneMezeryVratiProfilAZrychleniNeoznaciZaNeuspesne() = testVm {
        val s = sestav(po20B().copy(paketB = 200))
        advanceUntilIdle()
        zrychli(s)
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertTrue(s.profil.preskakovatPrazdne)

        s.vm.odpovezZnacky(OdpovedZnacek.RUZNE)
        advanceUntilIdle()
        assertEquals(200, s.profil.paketB)
        assertEquals(PosunEscJ.NESEDI, s.profil.posunEscJ)
        assertTrue(s.profil.overeno)
        assertFalse(s.profil.mozneRozpracovano, "stránka vyšla celá")
        assertEquals(ZpravaTiskarny.JednotkaNesedi, s.stav.zprava)
        assertFalse(s.stav.zrychleniSelhalo)
    }

    @Test
    fun zavriVyberBehemHledaniUkonciHledaniAVyberZustanePrazdny() = testVm {
        val s = sestav()
        s.ble.hledani = flow {
            emit(listOf(BLE_TISKARNA))
            awaitCancellation()
        }
        s.vm.otevriVyber()
        s.vm.hledej()
        advanceTimeBy(100)
        assertTrue(s.stav.vyber.hledani)
        assertEquals(listOf(BLE_TISKARNA), s.stav.vyber.okoli)

        s.vm.zavriVyber()
        advanceUntilIdle()
        assertTrue("konec hledani" in s.denik.udalosti, "tok hledání byl zrušen")
        assertEquals(VyberUi(), s.stav.vyber, "ani hledani, ani prohledano, ani okoli")
        assertFalse(s.stav.vyber.prohledano)
    }

    @Test
    fun hledejBehemBezicihoTiskuSeIgnoruje() = testVm {
        val s = sestav(testProfilBle())
        advanceUntilIdle()
        s.ble.zaklad.priPripojeni = { awaitCancellation() }
        s.vm.zkusebniTisk()
        advanceTimeBy(100)
        assertTrue(s.stav.tiskBezi)
        s.vm.otevriVyber()
        s.vm.hledej()
        advanceTimeBy(100)
        assertFalse(s.stav.vyber.hledani)
        assertFalse(s.stav.vyber.prohledano)
        assertTrue(s.stav.vyber.okoli.isEmpty())
        assertFalse("konec hledani" in s.denik.udalosti, "hledání se vůbec nespustilo")
        s.vm.zrusTisk()
        advanceUntilIdle()
    }

    @Test
    fun opakovaneHledejNahradiPredchoziAVynulujeSeznam() = testVm {
        val s = sestav()
        s.ble.hledani = flow {
            emit(listOf(BLE_JINE))
            awaitCancellation()
        }
        s.vm.otevriVyber()
        s.vm.hledej()
        advanceTimeBy(100)
        assertEquals(listOf(BLE_JINE), s.stav.vyber.okoli)
        s.ble.hledani = flow {
            emit(listOf(BLE_TISKARNA))
            awaitCancellation()
        }
        s.vm.hledej()
        advanceTimeBy(100)
        assertEquals(listOf(BLE_TISKARNA), s.stav.vyber.okoli)
        assertTrue(s.stav.vyber.hledani, "druhé hledání běží")
        // `finally` zrušeného prvního hledání nesmí přepsat stav běžícího druhého
        assertFalse(s.stav.vyber.prohledano, "zrušené první hledání nesmí označit výběr za prohledaný")
    }

    @Test
    fun nastavZapisSOdezvouUSppNicNemeni() = testVm {
        val spp = testProfil(DruhPripojeni.SPP, overeno = true)
        val s = sestav(spp)
        advanceUntilIdle()
        s.vm.nastavZapisSOdezvou(false)
        advanceUntilIdle()
        assertEquals(spp, s.uloziste.profil)
        assertTrue(s.uloziste.profil!!.overeno)
        assertTrue(s.uloziste.ulozene.isEmpty())
    }

    @Test
    fun nastavZapisSOdezvouUBleBezCileNicNemeni() = testVm {
        val bezCile = testProfil(DruhPripojeni.BLE, overeno = true)
        assertNull(bezCile.ble)
        val s = sestav(bezCile)
        advanceUntilIdle()
        s.vm.nastavZapisSOdezvou(false)
        advanceUntilIdle()
        assertEquals(bezCile, s.uloziste.profil)
        assertNull(s.uloziste.profil!!.ble)
        assertTrue(s.uloziste.profil!!.overeno)
        assertTrue(s.uloziste.ulozene.isEmpty())
    }

    @Test
    fun nastavZapisSOdezvouNaStejnouHodnotuNicNemeniAOvereniZustane() = testVm {
        val p = testProfilBle()
        assertTrue(p.ble!!.sOdezvou)
        val s = sestav(p)
        advanceUntilIdle()
        s.vm.nastavZapisSOdezvou(true)
        advanceUntilIdle()
        assertTrue(
            s.uloziste.profil!!.overeno,
            "stejná hodnota nemá rušit ověření",
        )
        assertEquals(p, s.uloziste.profil)
    }

    /** Rozsypaná stránka po zrychlení (větší blok): jednotka se nedá posoudit, vrátí se ověřený profil (13.6). */
    @Test
    fun necitelnaStrankaPoZrychleniVratiProfilAJednotkuNemeni() = testVm {
        val vychozi = po20B().copy(paketB = 200)
        val s = sestav(vychozi)
        advanceUntilIdle()
        s.vm.zrychlit()
        advanceUntilIdle()
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)

        s.vm.odpovezZnacky(OdpovedZnacek.NECITELNE)
        advanceUntilIdle()
        val p = s.uloziste.profil!!
        assertEquals(200, p.paketB)
        assertFalse(p.preskakovatPrazdne)
        assertEquals(PosunEscJ.NEOVERENO, p.posunEscJ, "jednotka zůstává neověřená")
        assertTrue(p.overeno, "vrátil se ověřený profil před zrychlením")
        assertTrue(p.mozneRozpracovano)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertEquals(ZpravaTiskarny.ZrychleniSelhalo, s.stav.zprava)
        assertFalse(s.stav.chybaUlozeni)
        assertFalse(s.stav.lzeZrychlit, "stejné zrychlení by se nejspíš rozsypalo znovu")

        // cesta z UI: nový zkušební tisk, „V pořádku“, pak se „Zrychlit tisk“ nabídne a zeptá se na značky znovu
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        advanceUntilIdle()
        assertTrue(s.stav.lzeZrychlit)
        s.vm.zrychlit()
        advanceUntilIdle()
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
    }

    private companion object {
        val BLE_TISKARNA = KandidatTiskarny(
            DruhPripojeni.BLE,
            "AA:BB:CC:DD:EE:11",
            "PTP-II",
            "EE:11",
            rssi = -50,
            pravdepodobneTiskarna = true,
        )
        val BLE_JINE = KandidatTiskarny(
            DruhPripojeni.BLE,
            "AA:BB:CC:DD:EE:12",
            "Hodinky",
            "EE:12",
            rssi = -70,
            pravdepodobneTiskarna = false,
        )
    }
}
