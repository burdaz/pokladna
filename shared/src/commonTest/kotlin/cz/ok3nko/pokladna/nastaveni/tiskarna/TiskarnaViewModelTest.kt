package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.FakeKreslic
import cz.ok3nko.pokladna.printing.FakePodminky
import cz.ok3nko.pokladna.printing.FakeTransport
import cz.ok3nko.pokladna.printing.FakeUloziste
import cz.ok3nko.pokladna.printing.FakeVydavatel
import cz.ok3nko.pokladna.printing.FakeZamek
import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.TransportTisku
import cz.ok3nko.pokladna.printing.UlozisteTiskarny
import cz.ok3nko.pokladna.printing.VysledekPripojeni
import cz.ok3nko.pokladna.printing.ZadaniTisku
import cz.ok3nko.pokladna.printing.sPrijmem
import cz.ok3nko.pokladna.printing.testProfil
import cz.ok3nko.pokladna.printing.testTextyStranky
import cz.ok3nko.pokladna.printing.testZadani
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TiskarnaViewModelTest {
    private class Uloziste(private val zaklad: FakeUloziste) : UlozisteTiskarny by zaklad {
        var selhava = false
        var profil: ProfilTiskarny?
            get() = zaklad.profil
            set(p) {
                zaklad.profil = p
            }

        override suspend fun uloz(p: ProfilTiskarny) = !selhava && zaklad.uloz(p)

        override suspend fun uprav(zmena: (ProfilTiskarny) -> ProfilTiskarny?): Boolean {
            val novy = zaklad.profil?.let(zmena) ?: return true
            return uloz(novy)
        }
    }

    private class Transport(private val zaklad: FakeTransport, var seznam: List<KandidatTiskarny>) :
        TransportTisku by zaklad {
        override fun kandidati(trvaniMs: Long) = flowOf(seznam)
    }

    private class Sestava(
        val vm: TiskarnaViewModel,
        val sluzba: TiskovaSluzba,
        val uloziste: Uloziste,
        val transport: FakeTransport,
        val podminky: FakePodminky,
    ) {
        val stav get() = vm.uiState.value
    }

    /** [odpovida] = tiskárna přes SPP odpovídá na stavový dotaz (`null` = transport nečte, ne/ano = čte). */
    private fun TestScope.sestav(profil: ProfilTiskarny? = null, odpovida: Boolean? = null): Sestava {
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        val transport = FakeTransport()
        if (odpovida != null) {
            val prijem = transport.spojeni.sPrijmem(testScheduler.timeSource)
            if (!odpovida) prijem.odpoved = null
        }
        val kandidati = Transport(transport, listOf(TISKARNA, NEZNAME))
        val uloziste = Uloziste(FakeUloziste(profil))
        val podminky = FakePodminky()
        val sluzba = TiskovaSluzba(
            listOf(kandidati),
            uloziste,
            FakeZamek(),
            FakeKreslic(),
            FakeVydavatel(),
            podminky,
            { testTextyStranky() },
            scope,
            testScheduler.timeSource,
        )
        val vm = TiskarnaViewModel(TiskPlatformy(sluzba, uloziste, listOf(kandidati)), scope)
        return Sestava(vm, sluzba, uloziste, transport, podminky)
    }

    private fun TestScope.sOtazkou(profil: ProfilTiskarny = testProfil()): Sestava {
        val s = sestav(profil)
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        return s
    }

    @Test
    fun neznameZarizeniSeBezPotvrzeniNeuloziAniNetiskne() = testVm {
        val s = sestav()
        s.vm.otevriVyber()
        s.vm.nactiSparovane()
        assertEquals(2, s.stav.vyber.sparovane.size)

        s.vm.vyber(NEZNAME)
        advanceUntilIdle()
        assertEquals(NEZNAME, s.stav.potvrditKandidata)
        assertNull(s.uloziste.profil)
        assertTrue(s.transport.spojeni.bloky.isEmpty())

        s.vm.zrusKandidata()
        advanceUntilIdle()
        assertNull(s.uloziste.profil)
        assertTrue(s.transport.spojeni.bloky.isEmpty())

        s.vm.vyber(NEZNAME)
        s.vm.potvrdKandidata()
        advanceUntilIdle()
        assertEquals(NEZNAME.adresa, s.uloziste.profil?.adresa)
        assertTrue(s.transport.spojeni.bloky.isNotEmpty())
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertFalse(s.stav.vyber.otevreny)
    }

    @Test
    fun tiskarnaSeTiskneHnedAOvereniSeUlozi() = testVm {
        val s = sestav()
        s.vm.otevriVyber()
        s.vm.vyber(TISKARNA)
        advanceUntilIdle()
        assertNull(s.stav.potvrditKandidata)
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertEquals(StavTisku.Necinny, s.sluzba.stav.value)
        assertFalse(s.uloziste.profil!!.overeno)

        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertTrue(s.uloziste.profil!!.overeno)
        assertEquals(ZpravaTiskarny.Overeno, s.stav.zprava)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertTrue(s.stav.lzeZrychlit)
    }

    @Test
    fun nepotvrzenyKonecZkusebniStrankyUkazeVarovaniUOtazky() = testVm {
        val s = sestav(testProfil(overeno = false).copy(potvrzujeKonec = true), odpovida = false)
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        assertEquals(true, assertIs<TiskUi.Otazka>(s.stav.tisk).nepotvrzenyKonec)
        // nic se nezměnilo na profilu ani nespustilo samo
        assertFalse(s.uloziste.profil!!.overeno)
        assertEquals(1, s.transport.spojeni.pocetDotazu)
    }

    @Test
    fun potvrzenyKonecNemaVarovani() = testVm {
        val s = sestav(testProfil(overeno = false), odpovida = true)
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        assertEquals(false, assertIs<TiskUi.Otazka>(s.stav.tisk).nepotvrzenyKonec)
        // služba se mezitím naučila potvrzovat konec: „V pořádku“ to nepovažuje za změnu profilu
        assertTrue(s.uloziste.profil!!.potvrzujeKonec)
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertTrue(s.uloziste.profil!!.overeno)
        assertEquals(ZpravaTiskarny.Overeno, s.stav.zprava)
    }

    @Test
    fun zrusitVDotiskuUkonciCekaniNaTiskarnuAUkazeOtazkuSVarovanim() = testVm {
        val s = sestav(testProfil(overeno = false).copy(potvrzujeKonec = true), odpovida = false)
        s.vm.zkusebniTisk()
        advanceTimeBy(500)
        assertEquals(TiskUi.Dotisk(cekaNaPotvrzeni = true), s.stav.tisk)
        assertTrue(s.stav.tiskBezi)
        s.vm.zrusTisk()
        advanceTimeBy(200)
        assertEquals(true, assertIs<TiskUi.Otazka>(s.stav.tisk).nepotvrzenyKonec)
    }

    @Test
    fun pominulaChybaBluetoothSeZavreAZkusebniTiskSeSamNespusti() = testVm {
        val s = sestav(testProfil(overeno = false))
        s.podminky.chyba = ChybaTisku.BT_VYPNUTY
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        assertEquals(TiskUi.Chyba(ChybaTisku.BT_VYPNUTY), s.stav.tisk)
        s.vm.poZmeneBluetooth(StavBluetoothUi.VYPNUTY)
        assertEquals(TiskUi.Chyba(ChybaTisku.BT_VYPNUTY), s.stav.tisk, "pořád vypnuté")
        s.podminky.chyba = null
        s.vm.poZmeneBluetooth(StavBluetoothUi.ZAPNUTY)
        advanceUntilIdle()
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertEquals(StavTisku.Necinny, s.sluzba.stav.value)
        assertTrue(s.transport.spojeni.bloky.isEmpty(), "nic se nevytisklo")
    }

    @Test
    fun chybejiciOpravneniSeZavrePoPovoleniAleJinaChybaZustane() = testVm {
        val s = sestav(testProfil(overeno = false))
        s.podminky.chyba = ChybaTisku.CHYBI_OPRAVNENI
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        s.vm.poZmeneBluetooth(StavBluetoothUi.CHYBI_OPRAVNENI)
        assertEquals(TiskUi.Chyba(ChybaTisku.CHYBI_OPRAVNENI), s.stav.tisk)
        s.vm.poZmeneBluetooth(StavBluetoothUi.VYPNUTY)
        assertEquals(TiskUi.Nic, s.stav.tisk)

        s.podminky.chyba = ChybaTisku.BT_NEPODPOROVAN
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        s.vm.poZmeneBluetooth(StavBluetoothUi.ZAPNUTY)
        assertEquals(TiskUi.Chyba(ChybaTisku.BT_NEPODPOROVAN), s.stav.tisk)

        s.podminky.chyba = null
        s.transport.priPripojeni = { VysledekPripojeni.Nedostupna }
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        s.vm.poZmeneBluetooth(StavBluetoothUi.ZAPNUTY)
        assertEquals(TiskUi.Chyba(ChybaTisku.NEDOSTUPNA), s.stav.tisk)
    }

    @Test
    fun prikazHvezdickaZpomaliPrenosAUkazeVetu() = testVm {
        val s = sestav(testProfil().copy(paketB = 256, prodlevaMs = 10))
        advanceUntilIdle()
        s.vm.prepniPokrocile()
        s.vm.nastavPrikaz(PrikazRastru.ESC_HVEZDICKA_24)
        advanceUntilIdle()
        val p = assertNotNull(s.uloziste.profil)
        assertEquals(PrikazRastru.ESC_HVEZDICKA_24, p.prikazRastru)
        assertEquals(20 to 25, p.paketB to p.prodlevaMs)
        assertFalse(p.overeno)
        assertEquals(true, s.stav.pokrocile?.pomalyPrenos)
        // pole blok a prodleva ukazují nové hodnoty hned
        assertEquals("20", s.stav.pokrocile?.texty?.get(PoleProfilu.BLOK))
        assertEquals("25", s.stav.pokrocile?.texty?.get(PoleProfilu.PRODLEVA))
        // další změna věta zhasne
        s.vm.nastavPreskakovani(true)
        advanceUntilIdle()
        assertEquals(false, s.stav.pokrocile?.pomalyPrenos)
    }

    @Test
    fun prikazHvezdickaBezZmenyPrenosuVetuNeukaze() = testVm {
        val s = sestav(testProfil().copy(paketB = 20, prodlevaMs = 50))
        advanceUntilIdle()
        s.vm.prepniPokrocile()
        s.vm.nastavPrikaz(PrikazRastru.ESC_HVEZDICKA_8)
        advanceUntilIdle()
        assertEquals(PrikazRastru.ESC_HVEZDICKA_8, s.uloziste.profil?.prikazRastru)
        assertEquals(20 to 50, s.uloziste.profil?.let { it.paketB to it.prodlevaMs })
        assertEquals(false, s.stav.pokrocile?.pomalyPrenos)
    }

    @Test
    fun navratNaGsPrenosNemeniAVetuNeukaze() = testVm {
        val s = sestav(testProfil().copy(paketB = 20, prodlevaMs = 25, prikazRastru = PrikazRastru.ESC_HVEZDICKA_24))
        advanceUntilIdle()
        s.vm.prepniPokrocile()
        s.vm.nastavPrikaz(PrikazRastru.GS_V_0)
        advanceUntilIdle()
        assertEquals(PrikazRastru.GS_V_0, s.uloziste.profil?.prikazRastru)
        assertEquals(20 to 25, s.uloziste.profil?.let { it.paketB to it.prodlevaMs })
        assertEquals(false, s.stav.pokrocile?.pomalyPrenos)
    }

    @Test
    fun zmenaProfiluMeziTiskemAOdpovediNeoveri() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.uloziste.profil = s.uloziste.profil!!.copy(sirkaBodu = 576)
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertFalse(s.uloziste.profil!!.overeno)
        assertEquals(ZpravaTiskarny.ProfilZmenen, s.stav.zprava)
    }

    @Test
    fun priznakySluzbyOvereniNebrani() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.uloziste.profil = s.uloziste.profil!!.copy(mozneRozpracovano = true, zmerenoBps = 123)
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertTrue(s.uloziste.profil!!.overeno)
    }

    @Test
    fun pruvodceUloziZmenuATiskneZnovu() = testVm {
        val s = sOtazkou()
        val bloku = s.transport.spojeni.bloky.size
        s.vm.odpovez(OdpovedTisku.NESMYSLY)
        advanceUntilIdle()
        assertEquals(ProfilTiskarny.PAKET_MIN, s.uloziste.profil!!.paketB)
        assertFalse(s.uloziste.profil!!.overeno)
        assertTrue(s.transport.spojeni.bloky.size > bloku)
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        assertNull(s.stav.zprava, "„Zkouším“ jen během tisku")
    }

    @Test
    fun behemPokusuJeVidetCoSeZkousi() = testVm {
        val s = sOtazkou()
        val brana = CompletableDeferred<Unit>()
        s.transport.priPripojeni = {
            brana.await()
            VysledekPripojeni.Nedostupna
        }
        s.vm.odpovez(OdpovedTisku.NESMYSLY)
        assertEquals(ZpravaTiskarny.Zkousim(ZmenaPruvodce.POMALEJSI_PRENOS), s.stav.zprava)
        brana.complete(Unit)
        advanceUntilIdle()
        assertEquals(TiskUi.Chyba(ChybaTisku.NEDOSTUPNA), s.stav.tisk)
        assertNull(s.stav.zprava)
    }

    @Test
    fun otevrenePokrocileNevratiZmenuPruvodce() = testVm {
        val s = sOtazkou()
        s.vm.prepniPokrocile()
        s.vm.odpovez(OdpovedTisku.NESMYSLY)
        advanceUntilIdle()
        s.vm.zmenPole(PoleProfilu.SIRKA, "576")
        s.vm.ulozPole()
        val p = assertNotNull(s.uloziste.profil)
        assertEquals(576, p.sirkaBodu)
        assertEquals(ProfilTiskarny.PAKET_MIN to 25, p.paketB to p.prodlevaMs)
    }

    @Test
    fun kdyzNicNepomuzeUloziSeVychoziProfil() = testVm {
        val s = sOtazkou()
        repeat(3) {
            s.vm.odpovez(OdpovedTisku.NIC_NEVYJELO)
            advanceUntilIdle()
        }
        assertEquals(ZpravaTiskarny.NicNepomuze, s.stav.zprava)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        val p = assertNotNull(s.uloziste.profil)
        assertTrue(p.stejnyTisk(testProfil()))
        assertFalse(p.overeno)
    }

    @Test
    fun zmizelaTiskarnaPoChybeNabidneVyber() = testVm {
        val s = sestav(testProfil())
        s.transport.priPripojeni = { VysledekPripojeni.Nedostupna }
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        s.uloziste.profil = null
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        assertNull(s.stav.profil)
        assertEquals(TiskUi.Nic, s.stav.tisk)
    }

    @Test
    fun neuspesneZrychleniSeVrati() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        s.vm.zrychlit()
        advanceUntilIdle()
        assertTrue(s.uloziste.profil!!.preskakovatPrazdne)
        assertFalse(s.uloziste.profil!!.overeno)
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        s.vm.odpovezZnacky(OdpovedZnacek.STEJNE)
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(s.stav.tisk)

        s.vm.odpovez(OdpovedTisku.ROZTAZENE)
        advanceUntilIdle()
        assertFalse(s.uloziste.profil!!.preskakovatPrazdne)
        assertTrue(s.uloziste.profil!!.overeno)
        assertEquals(PosunEscJ.SEDI, s.uloziste.profil!!.posunEscJ, "ověřená jednotka se nevrací")
        assertFalse(s.uloziste.profil!!.mozneRozpracovano, "SPP posílá výplň vždy, příznak nepoužívá")
        assertEquals(ZpravaTiskarny.ZrychleniSelhalo, s.stav.zprava)
        assertEquals(TiskUi.Nic, s.stav.tisk)
    }

    @Test
    fun zrychleniNejdrivOveriJednotkuAAnoVedeKBeznemuOveruti() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertTrue(s.stav.lzeZrychlit)
        s.vm.zrychlit()
        advanceUntilIdle()
        val znacky = assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertTrue(s.stav.cekaNaObsluhu)
        // odpověď „Jak vypadá?“ před otázkou na značky se ignoruje
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertEquals(znacky, s.stav.tisk)

        s.vm.odpovezZnacky(OdpovedZnacek.STEJNE)
        advanceUntilIdle()
        assertEquals(TiskUi.Otazka(znacky.dobaMs, znacky.nepotvrzenyKonec), s.stav.tisk)
        assertEquals(PosunEscJ.SEDI, s.uloziste.profil!!.posunEscJ)
        assertFalse(s.uloziste.profil!!.overeno)

        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        advanceUntilIdle()
        val p = s.uloziste.profil!!
        assertTrue(p.overeno && p.preskakovatPrazdne && p.posunEscJ == PosunEscJ.SEDI)
        assertEquals(ZpravaTiskarny.Overeno, s.stav.zprava)
    }

    @Test
    fun sppBlokProfiluSeSkutecnymBlokemSpojeniNemeni() = testVm {
        val s = sestav(testProfil(overeno = false))
        s.transport.maxZapisB = 100
        s.vm.zkusebniTisk()
        advanceUntilIdle()
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        advanceUntilIdle()
        assertTrue(s.uloziste.profil!!.overeno)
        assertEquals(ProfilTiskarny.PAKET_SPP, s.uloziste.profil!!.paketB, "uložení skutečného bloku je jen u BLE")
        assertFalse(s.stav.blokNedostupny)
    }

    @Test
    fun necitelnaStrankaUSppVratiProfilAJednotkuNemeni() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        val overeny = s.uloziste.profil!!
        s.vm.zrychlit()
        advanceUntilIdle()
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)

        s.vm.odpovezZnacky(OdpovedZnacek.NECITELNE)
        advanceUntilIdle()
        assertEquals(overeny, s.uloziste.profil, "vrátil se ověřený profil, jednotka zůstává neověřená")
        assertEquals(PosunEscJ.NEOVERENO, s.uloziste.profil!!.posunEscJ)
        assertFalse(s.uloziste.profil!!.mozneRozpracovano)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertEquals(ZpravaTiskarny.ZrychleniSelhalo, s.stav.zprava)
        assertFalse(s.stav.chybaUlozeni)
    }

    /** Nepodařené vrácení nechá otázku (odpověď jde zopakovat) a neukáže „vráceno“. */
    @Test
    fun necitelnaStrankaSChybouUlozeniNechaOtazku() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        val overeny = s.uloziste.profil!!
        s.vm.zrychlit()
        advanceUntilIdle()
        val zkouseny = s.uloziste.profil!!
        assertTrue(zkouseny.preskakovatPrazdne)

        s.uloziste.selhava = true
        s.vm.odpovezZnacky(OdpovedZnacek.NECITELNE)
        advanceUntilIdle()
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertTrue(s.stav.chybaUlozeni)
        assertTrue(s.stav.zprava != ZpravaTiskarny.Vraceno)
        assertEquals(zkouseny, s.uloziste.profil)

        s.uloziste.selhava = false
        s.vm.odpovezZnacky(OdpovedZnacek.NECITELNE)
        advanceUntilIdle()
        assertEquals(overeny, s.uloziste.profil)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertFalse(s.stav.chybaUlozeni)
    }

    @Test
    fun jednotkaNesediVratiProfilAUSppSeZrychleniUzNenabizi() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        s.vm.zrychlit()
        advanceUntilIdle()
        assertIs<TiskUi.OtazkaZnacek>(s.stav.tisk)
        assertTrue(s.uloziste.profil!!.preskakovatPrazdne)

        s.vm.odpovezZnacky(OdpovedZnacek.RUZNE)
        advanceUntilIdle()
        val p = s.uloziste.profil!!
        assertFalse(p.preskakovatPrazdne)
        assertTrue(p.overeno, "vrátil se ověřený profil před zrychlením")
        assertEquals(PosunEscJ.NESEDI, p.posunEscJ)
        assertEquals(ZpravaTiskarny.JednotkaNesedi, s.stav.zprava)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertFalse(s.stav.lzeZrychlit)

        // u SPP už není co zrychlit: nic se netiskne ani nemění
        val bloku = s.transport.spojeni.bloky.size
        s.vm.zrychlit()
        advanceUntilIdle()
        assertEquals(bloku, s.transport.spojeni.bloky.size)
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertEquals(p, s.uloziste.profil)
    }

    @Test
    fun jednotkaSeNeptaKdyzUzJeZnamaNeboPreskakovaniZapnulaObsluha() = testVm {
        val znama = sestav(testProfil(overeno = true).copy(posunEscJ = PosunEscJ.SEDI))
        znama.vm.zrychlit()
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(znama.stav.tisk)

        val rucne = sestav(testProfil(overeno = true).copy(preskakovatPrazdne = true))
        rucne.vm.zkusebniTisk()
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(rucne.stav.tisk)
    }

    @Test
    fun novyVyberTiskarnyVraciJednotkuNaNeovereno() = testVm {
        val s = sestav(testProfil().copy(posunEscJ = PosunEscJ.NESEDI, potvrzujeKonec = true))
        s.vm.otevriVyber()
        s.vm.nactiSparovane()
        s.vm.vyber(TISKARNA)
        advanceUntilIdle()
        val p = s.uloziste.profil!!
        assertEquals(TISKARNA.adresa, p.adresa)
        assertEquals(PosunEscJ.NEOVERENO, p.posunEscJ)
        assertFalse(p.potvrzujeKonec)
    }

    @Test
    fun zrychleniSChybouSeVrati() = testVm {
        val s = sestav(testProfil())
        s.transport.priPripojeni = { VysledekPripojeni.Nedostupna }
        s.vm.zrychlit()
        advanceUntilIdle()
        assertEquals(testProfil(), s.uloziste.profil)
        assertEquals(TiskUi.Chyba(ChybaTisku.NEDOSTUPNA), s.stav.tisk)
        assertEquals(StavTisku.Necinny, s.sluzba.stav.value)
    }

    @Test
    fun opusteniObrazovkyVratiNepotvrzenyTextovyRezim() = testVm {
        val s = sestav(testProfil())
        s.vm.rychlyTisk()
        advanceUntilIdle()
        assertIs<TiskUi.Otazka>(s.stav.tisk)
        s.vm.onCleared()
        advanceUntilIdle()
        assertEquals(testProfil().rezim, s.uloziste.profil!!.rezim)
        assertTrue(s.uloziste.profil!!.overeno)
        assertFalse(s.uloziste.profil!!.mozneRozpracovano)
    }

    @Test
    fun novaObrazovkaSeNaCiziZkusebniStrankuNepta() = testVm {
        val s = sestav(testProfil(overeno = false))
        assertTrue(s.sluzba.tiskni(ZadaniTisku.ZkusebniStranka))
        advanceUntilIdle()
        assertEquals(TiskUi.Nic, s.stav.tisk)
        assertEquals(StavTisku.Necinny, s.sluzba.stav.value)
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertFalse(s.uloziste.profil!!.overeno)
    }

    @Test
    fun ciziUlohaTiskIZmenyBlokuje() = testVm {
        val s = sestav(testProfil())
        val brana = CompletableDeferred<Unit>()
        s.transport.priPripojeni = {
            brana.await()
            VysledekPripojeni.Nedostupna
        }
        assertTrue(s.sluzba.tiskni(testZadani()))
        assertEquals(TiskUi.CiziUloha, s.stav.tisk)
        assertTrue(s.stav.tiskBezi)

        s.vm.zkusebniTisk()
        s.vm.predvolbaSirky(true)
        s.vm.zrychlit()
        assertEquals(testProfil(), s.uloziste.profil)
        assertEquals(TiskUi.CiziUloha, s.stav.tisk)

        brana.complete(Unit)
        advanceUntilIdle()
        assertEquals(TiskUi.Nic, s.stav.tisk)
        // koncový stav cizí úlohy patří jejímu vlastníkovi
        assertIs<StavTisku.Chyba>(s.sluzba.stav.value)
    }

    @Test
    fun behemVlastnihoTiskuSeProfilNemeni() = testVm {
        val s = sestav(testProfil())
        val brana = CompletableDeferred<Unit>()
        s.transport.priPripojeni = {
            brana.await()
            VysledekPripojeni.Nedostupna
        }
        s.vm.zkusebniTisk()
        s.vm.predvolbaSirky(true)
        s.vm.nastavPreskakovani(true)
        assertEquals(testProfil(), s.uloziste.profil)
        brana.complete(Unit)
    }

    @Test
    fun neulozenyProfilNetiskneAUkazeChybu() = testVm {
        val s = sestav()
        s.uloziste.selhava = true
        s.vm.vyber(TISKARNA)
        advanceUntilIdle()
        assertTrue(s.stav.chybaUlozeni)
        assertNull(s.stav.profil)
        assertTrue(s.transport.spojeni.bloky.isEmpty())
    }

    @Test
    fun neulozeneOvereniNechaOtazku() = testVm {
        val s = sOtazkou(testProfil(overeno = false))
        s.uloziste.selhava = true
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertTrue(s.stav.chybaUlozeni)
        assertIs<TiskUi.Otazka>(s.stav.tisk)

        s.uloziste.selhava = false
        s.vm.odpovez(OdpovedTisku.V_PORADKU)
        assertTrue(s.uloziste.profil!!.overeno)
        assertFalse(s.stav.chybaUlozeni)
    }

    @Test
    fun pokrocileOveriRozsahyAZrusiOvereni() = testVm {
        val s = sestav(testProfil())
        s.vm.prepniPokrocile()
        s.vm.zmenPole(PoleProfilu.SIRKA, "300")
        s.vm.zmenPole(PoleProfilu.BLOK, "")
        s.vm.ulozPole()
        assertEquals(setOf(PoleProfilu.SIRKA, PoleProfilu.BLOK), s.stav.pokrocile?.chyby)
        assertEquals(testProfil(), s.uloziste.profil)

        s.vm.zmenPole(PoleProfilu.SIRKA, "832")
        s.vm.zmenPole(PoleProfilu.BLOK, "128")
        s.vm.ulozPole()
        val p = assertNotNull(s.uloziste.profil)
        assertEquals(832, p.sirkaBodu)
        assertEquals(128, p.paketB)
        assertFalse(p.overeno)
    }

    @Test
    fun zapomenutiAzPoPotvrzeni() = testVm {
        val s = sestav(testProfil())
        s.vm.chciZapomenout()
        assertNotNull(s.uloziste.profil)
        s.vm.zapomen()
        assertNull(s.uloziste.profil)
        assertNull(s.stav.profil)
        assertFalse(s.stav.potvrditZapomenuti)
    }

    private companion object {
        val TISKARNA = KandidatTiskarny(
            DruhPripojeni.SPP,
            "AA:BB:CC:DD:EE:01",
            "PT-210",
            "…:EE:01",
            rssi = null,
            pravdepodobneTiskarna = true,
        )
        val NEZNAME = KandidatTiskarny(
            DruhPripojeni.SPP,
            "AA:BB:CC:DD:EE:02",
            "Neznámé",
            "…:EE:02",
            rssi = null,
            pravdepodobneTiskarna = false,
        )
    }
}
