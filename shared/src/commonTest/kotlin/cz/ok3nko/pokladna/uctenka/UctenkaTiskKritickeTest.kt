package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.EscPos
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.VysledekPripojeni
import cz.ok3nko.pokladna.printing.ZadaniTisku
import cz.ok3nko.pokladna.printing.testZadani
import cz.ok3nko.pokladna.printing.textNaPapire
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Kritické cesty tisku z obrazovky Účtenka (docs/47 kap. 8): stav vázaný na zadání (K1), okamžik zápisu vydání (Z-B′)
 * a log. Skutečné jsou `TiskovaSluzba` i `UctenkyService`; hlavní průchody má [UctenkaTiskViewModelTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UctenkaTiskKritickeTest {
    private val UctenkaViewModel.stav get() = uiState.value
    private val UctenkaViewModel.prubeh get() = stav.tisk.prubeh
    private val hotovo = PrubehUctenky.Hotovo(kopie = false, nouzove = false)
    private val kopie = PrubehUctenky.Hotovo(kopie = true, nouzove = false)

    private class Odpojeno : Exception(TAJNE)

    /** Kopie podle toho, co je na papíře, ne podle stavu. */
    private fun StanekTisku.kopieNaPapire() = vytisky.map { v -> textNaPapire(v, profil).any { "KOPIE" in it } }

    /** Úloha se postupně zastaví v připojování, odesílání a dotisku. */
    private fun StanekTisku.poFazich(test: TestScope, start: () -> Unit, vFazi: (StavTisku) -> Unit) {
        val spojit = CompletableDeferred<Unit>()
        val poslat = CompletableDeferred<Unit>()
        priPripojeni = { spojit.await().let { null } }
        priZapisu = { i, _ -> if (i == 3) poslat.await() }
        start()
        test.runCurrent()
        vFazi(assertIs<StavTisku.Pripojovani>(sluzba.stav.value))
        spojit.complete(Unit)
        test.runCurrent()
        vFazi(assertIs<StavTisku.Odesilani>(sluzba.stav.value))
        poslat.complete(Unit)
        test.runCurrent()
        vFazi(assertIs<StavTisku.Dotisk>(sluzba.stav.value))
        priPripojeni = { null }
        priZapisu = { _, _ -> }
    }

    // --- stav vázaný na zadání (K1)

    @Test
    fun ciziUlohaVKazdeFaziJenBlokuje() = testVm {
        for (zadani in listOf(testZadani(trzba = 2), ZadaniTisku.ZkusebniStranka)) {
            val s = StanekTisku(this)
            val cizi = PrubehUctenky.CiziUloha(zadani == ZadaniTisku.ZkusebniStranka)
            val drivejsi = s.vm()
            s.poFazich(this, { assertTrue(s.sluzba.tiskni(zadani)) }) { faze ->
                val novy = s.vm()
                for (vm in listOf(drivejsi, novy)) {
                    assertEquals(cizi, vm.prubeh, "$faze")
                    assertFalse(vm.stav.tisk.tiskne)
                    vm.vytiskni()
                    vm.zrusTisk()
                    assertEquals(cizi, vm.prubeh, "$faze")
                }
                novy.odejdi()
                assertEquals(faze, s.sluzba.stav.value, "odchod z jiné tržby běžící úlohu nemění")
            }
            advanceUntilIdle()
            assertIs<StavTisku.Hotovo>(s.sluzba.stav.value, "cizí tisk nikdo nezrušil")
            assertEquals(PrubehUctenky.Nic, drivejsi.prubeh)
            assertEquals(0, s.evidence.pocet(KanalUctenky.TISK), "nic se nevydalo na tržbu 1")
            drivejsi.vytiskni()
            advanceUntilIdle()
            assertEquals(hotovo, drivejsi.prubeh, "po konci cizí úlohy se tiskne normálně")
        }
    }

    @Test
    fun ciziKoncovyStavSeNeukazeAniNepotvrdi() = testVm {
        val konce = listOf<Pair<String, StanekTisku.() -> Unit>>(
            "hotovo" to {},
            "nouzově" to { evidence.zapisSelze = true },
            "přerušeno po zápisu" to { priZapisu = { i, _ -> if (i == 3) throw Odpojeno() } },
            "nedostupná" to { priPripojeni = { VysledekPripojeni.Nedostupna } },
        )
        for ((popis, priprav) in konce) {
            val s = StanekTisku(this)
            val drivejsi = s.vm()
            s.priprav()
            s.vm(trzba = 2).vytiskni()
            advanceUntilIdle()
            s.evidence.zapisSelze = false
            val konec = s.sluzba.stav.value
            assertEquals(2, (konec.zadani as ZadaniTisku.Uctenka).trzbaId.hodnota)
            val novy = s.vm()
            for (vm in listOf(drivejsi, novy)) {
                assertEquals(PrubehUctenky.Nic, vm.prubeh, popis)
                assertFalse(vm.stav.nouzove || vm.stav.dalsiVydaniJeKopie, popis)
                vm.poslatPdf() // uzavírá jen vlastní výsledek
                vm.odejdi()
            }
            assertEquals(konec, s.sluzba.stav.value, popis)
        }
    }

    @Test
    fun dvaViewModelyTezeTrzbyJednaUloha() = testVm {
        val s = StanekTisku(this)
        val a = s.vm()
        val b = s.vm()
        s.poFazich(this, { a.vytiskni() }) { faze ->
            assertEquals(a.prubeh, b.prubeh, "$faze")
            assertTrue(b.stav.tisk.tiskne)
            b.vytiskni()
            b.poslatPdf()
        }
        advanceUntilIdle()
        assertEquals(listOf(hotovo, hotovo), listOf(a.prubeh, b.prubeh))
        assertTrue(a.stav.dalsiVydaniJeKopie && b.stav.dalsiVydaniJeKopie)
        assertEquals(1, s.spojeni.size)
        assertEquals(listOf(KanalUctenky.TISK), s.evidence.zaznamy().filter { it.zakladaKopii })
        // odchod z jedné obrazovky výsledek uzavře, na druhé zůstane vidět
        b.odejdi()
        assertEquals(StavTisku.Necinny, s.sluzba.stav.value)
        assertEquals(hotovo, a.prubeh)
    }

    @Test
    fun dvaViewModelyRuznychTrzebSeNemichaji() = testVm {
        val s = StanekTisku(this)
        val a = s.vm(trzba = 1)
        val b = s.vm(trzba = 2)
        a.vytiskni()
        advanceUntilIdle()
        b.odejdi()
        assertIs<StavTisku.Hotovo>(s.sluzba.stav.value, "výsledek tržby 1 potvrzuje jen její obrazovka")
        val c = s.vm(trzba = 3)
        s.poFazich(this, { c.vytiskni() }) {
            assertTrue(c.stav.tisk.tiskne)
            assertEquals(PrubehUctenky.CiziUloha(zkusebniStranka = false), a.prubeh)
            a.zrusTisk()
        }
        advanceUntilIdle()
        assertEquals(hotovo, c.prubeh)
        a.odejdi()
        assertIs<StavTisku.Hotovo>(s.sluzba.stav.value, "tržba 1 nepotvrdí výsledek tržby 3")
        c.odejdi()
        assertEquals(StavTisku.Necinny, s.sluzba.stav.value)
        assertEquals(listOf(1, 0, 1), listOf(1L, 2L, 3L).map { s.evidence.pocet(KanalUctenky.TISK, it) })
    }

    @Test
    fun odchodVKterekoliFaziTiskNerusiAVysledekPrevezmeNovy() = testVm {
        for (odchodPri in listOf(StavTisku.Pripojovani::class, StavTisku.Odesilani::class, StavTisku.Dotisk::class)) {
            val s = StanekTisku(this)
            val prvni = s.vm()
            var druhy: UctenkaViewModel? = null
            s.poFazich(this, { prvni.vytiskni() }) { faze ->
                if (faze::class == odchodPri) {
                    prvni.odejdi()
                    assertEquals(faze, s.sluzba.stav.value)
                    druhy = s.vm()
                    assertTrue(druhy.stav.tisk.tiskne, "$faze")
                }
            }
            advanceUntilIdle()
            val vm = checkNotNull(druhy)
            assertEquals(hotovo, vm.prubeh, "$odchodPri")
            assertTrue(vm.stav.dalsiVydaniJeKopie)
            assertEquals(1, s.evidence.pocet(KanalUctenky.TISK))
        }
    }

    @Test
    fun chybuPoOdchoduUvidiAzNovyViewModel() = testVm {
        val s = StanekTisku(this)
        val brana = CompletableDeferred<Unit>()
        s.priZapisu = { i, _ ->
            if (i == 3) {
                brana.await()
                throw Odpojeno()
            }
        }
        val prvni = s.vm()
        prvni.vytiskni()
        prvni.odejdi()
        brana.complete(Unit)
        advanceUntilIdle()
        val vm = s.vm()
        assertEquals(PrubehUctenky.Chyba(ChybaTisku.PRERUSENO, vydaniZapsano = true), vm.prubeh)
        assertTrue(vm.stav.dalsiVydaniJeKopie)
        vm.odejdi()
        assertEquals(PrubehUctenky.Nic, s.vm().prubeh, "potvrzená chyba se znovu neukáže")
    }

    /** Hlavní vlákno ještě nezpracovalo stav služby: ViewModel o běžící úloze neví a `tiskni` vrátí `false`. */
    @Test
    fun odmitnuteZadaniUkazeCoOpravduBezi() {
        val ocekavano = listOf(
            testZadani(trzba = 1) to PrubehUctenky.Pripojovani,
            testZadani(trzba = 2) to PrubehUctenky.CiziUloha(zkusebniStranka = false),
            ZadaniTisku.ZkusebniStranka to PrubehUctenky.CiziUloha(zkusebniStranka = true),
        )
        for ((bezici, prubeh) in ocekavano) {
            sOpozdenymMain {
                val s = StanekTisku(this)
                val vm = s.vm()
                advanceUntilIdle()
                assertTrue(s.sluzba.tiskni(bezici))
                assertEquals(PrubehUctenky.Nic, vm.prubeh, "stav služby ještě nedorazil")
                vm.vytiskni()
                assertEquals(prubeh, vm.prubeh)
                advanceUntilIdle()
                val vlastni = bezici is ZadaniTisku.Uctenka && bezici.trzbaId.hodnota == 1L
                assertEquals(if (vlastni) hotovo else PrubehUctenky.Nic, vm.prubeh)
                assertEquals(if (vlastni) 1 else 0, s.evidence.pocet(KanalUctenky.TISK))
                assertEquals(1, s.spojeni.size)
            }
        }
    }

    private fun sOpozdenymMain(blok: suspend TestScope.() -> Unit) {
        val d = StandardTestDispatcher()
        Dispatchers.setMain(d)
        try {
            runTest(d) { blok() }
        } finally {
            Dispatchers.resetMain()
        }
    }

    /** `StateFlow` stejnou hodnotu znovu nepošle: průběh nesmí zůstat viset na „Připojuji“. */
    @Test
    fun opakovanaStejnaChybaNezustaneViset() = testVm {
        val s = StanekTisku(this)
        s.podminky.chyba = ChybaTisku.BT_VYPNUTY
        val vm = s.vm()
        repeat(3) {
            vm.vytiskni()
            advanceUntilIdle()
            assertEquals(PrubehUctenky.Chyba(ChybaTisku.BT_VYPNUTY, vydaniZapsano = false), vm.prubeh)
        }
        s.podminky.chyba = null
        vm.vytiskni()
        advanceUntilIdle()
        assertEquals(hotovo, vm.prubeh)
    }

    // --- okamžik zápisu vydání (Z-B′)

    private enum class Akce(val zapise: Boolean) {
        PDF(true),
        PDF_CHYBA(true),
        TISK(true),
        TISK_BEZ_SPOJENI(false),
        TISK_BEZ_RESETU(false),
        TISK_PRERUSENY(true),
        TISK_ZRUSENY_PO_VYDANI(true),
        TISK_NOUZOVY(false),
        NOVA_OBRAZOVKA(false),
    }

    private fun StanekTisku.priprav(a: Akce) {
        pdf.vysledek = if (a == Akce.PDF_CHYBA) VysledekPdf.Chyba("IOException") else VysledekPdf.Ok("/c/a.pdf")
        priPripojeni = { if (a == Akce.TISK_BEZ_SPOJENI) VysledekPripojeni.Nedostupna else null }
        // před `ESC @` může být nulová výplň; přerušení až po řádku „KOPIE“, aby bylo na papíře vidět
        val selhaniPo = when (a) {
            Akce.TISK_BEZ_RESETU -> 0
            Akce.TISK_PRERUSENY -> 6
            else -> -1
        }
        var odResetu = -1
        priZapisu = { _, blok ->
            if (odResetu >= 0 || blok.contentEquals(EscPos.init().bajty)) odResetu++
            if (odResetu == selhaniPo && selhaniPo >= 0) throw Odpojeno()
        }
        evidence.zapisSelze = a == Akce.TISK_NOUZOVY
        evidence.poZapisu = { if (a == Akce.TISK_ZRUSENY_PO_VYDANI) sluzba.zrus() }
    }

    /**
     * Všechny trojice výstupů: zapíší se jen ty, které mají, KOPIE je na papíře i v PDF právě po dřívějším zápisu
     * (a u nouzového vydání) a originál vyjde nejvýš jednou.
     */
    @Test
    fun nikdyDvaOriginaly() {
        for (a in Akce.entries) for (b in Akce.entries) for (c in Akce.entries) testVm { overSled(listOf(a, b, c)) }
    }

    private fun TestScope.overSled(sled: List<Akce>) {
        val s = StanekTisku(this)
        var vm = s.vm()
        var zapsano = 0
        val ocekavaneKopie = mutableListOf<Boolean>()
        for (a in sled) {
            s.priprav(a)
            when (a) {
                Akce.NOVA_OBRAZOVKA -> {
                    vm.odejdi()
                    vm = s.vm()
                }

                Akce.PDF, Akce.PDF_CHYBA -> vm.poslatPdf()

                else -> vm.vytiskni()
            }
            advanceUntilIdle()
            when (a) {
                Akce.PDF, Akce.PDF_CHYBA, Akce.TISK, Akce.TISK_PRERUSENY -> ocekavaneKopie += zapsano > 0
                Akce.TISK_NOUZOVY -> ocekavaneKopie += true
                else -> Unit
            }
            if (a.zapise) zapsano++
            val popis = "$sled po $a"
            assertEquals(zapsano, s.evidence.zaznamy().count { it.zakladaKopii }, popis)
            assertEquals(zapsano > 0, vm.stav.dalsiVydaniJeKopie, popis)
        }
        val skutecne = s.pdf.volani.map { it.jeKopie } + s.kopieNaPapire()
        assertEquals(ocekavaneKopie.sorted(), skutecne.sorted(), "$sled")
        assertTrue(skutecne.count { !it } <= 1, "$sled: víc originálů")
        val pdf = sled.zip(ocekavaneKopieSledu(sled)).filter { it.first in PDF }.map { it.second }
        assertEquals(pdf, s.pdf.volani.map { it.jeKopie }, "$sled")
    }

    private fun ocekavaneKopieSledu(sled: List<Akce>) = sled.indices.map { i -> sled.take(i).any { it.zapise } }

    @Test
    fun selhaniPredVydanimNechaOriginal() = testVm {
        for (selhani in listOf(Akce.TISK_BEZ_SPOJENI, Akce.TISK_BEZ_RESETU)) {
            val s = StanekTisku(this)
            val vm = s.vm()
            repeat(2) {
                s.priprav(selhani)
                vm.vytiskni()
                advanceUntilIdle()
                assertEquals(PrubehUctenky.Chyba(ChybaTisku.NEDOSTUPNA, vydaniZapsano = false), vm.prubeh)
            }
            assertEquals(listOf(KanalUctenky.DISPLEJ), s.evidence.zaznamy(), "$selhani")
            s.priprav(Akce.TISK)
            repeat(2) {
                vm.vytiskni()
                advanceUntilIdle()
            }
            assertEquals(listOf(false, true), s.kopieNaPapire(), "$selhani")
            assertEquals(kopie, vm.prubeh)
        }
    }

    @Test
    fun tiskVolaVJadruJenVydejTisk() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm()
        for (a in listOf(Akce.TISK, Akce.TISK_PRERUSENY, Akce.TISK_ZRUSENY_PO_VYDANI, Akce.TISK_NOUZOVY)) {
            s.priprav(a)
            s.jadro.pristupy.clear()
            vm.vytiskni()
            advanceUntilIdle()
            assertEquals(listOf("vydej 1 TISK"), s.jadro.pristupy, "$a")
        }
        for (a in listOf(Akce.TISK_BEZ_SPOJENI, Akce.TISK_BEZ_RESETU)) {
            s.priprav(a)
            s.jadro.pristupy.clear()
            vm.vytiskni()
            advanceUntilIdle()
            assertEquals(emptyList(), s.jadro.pristupy, "$a")
        }
    }

    @Test
    fun pdfATiskNikdyNebeziSoucasne() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm()
        s.poFazich(this, {
            vm.vytiskni()
            vm.vytiskni()
        }) { faze ->
            vm.poslatPdf()
            assertFalse(vm.stav.bezi, "$faze")
        }
        advanceUntilIdle()
        assertEquals(0, s.evidence.pocet(KanalUctenky.PDF))
        assertEquals(1, s.evidence.pocet(KanalUctenky.TISK))
        // PDF se zapisuje, pak čeká na sdílení: tisk ani po opakovaném ťuknutí nezačne
        val zapis = CompletableDeferred<Unit>()
        val sdileni = CompletableDeferred<Unit>()
        s.evidence.poZapisu = { zapis.await() }
        s.sdilej = { sdileni.await() }
        vm.poslatPdf()
        try {
            for (brana in listOf(zapis, sdileni)) {
                assertTrue(vm.stav.bezi)
                vm.vytiskni()
                vm.poslatPdf()
                runCurrent()
                assertEquals(1, s.spojeni.size)
                brana.complete(Unit)
            }
        } finally {
            // zápis vydání tisku je nezrušitelný: se zavřenou bránou by test po chybě visel, místo aby spadl
            zapis.complete(Unit)
            sdileni.complete(Unit)
        }
        advanceUntilIdle()
        assertEquals(1, s.evidence.pocet(KanalUctenky.PDF))
        assertEquals(1, s.evidence.pocet(KanalUctenky.TISK))
        assertTrue(s.pdf.volani.single().jeKopie)
    }

    /** Nová obrazovka si přečte evidenci těsně před zápisem vydání; výsledek čtení dorazí až po konci tisku. */
    @Test
    fun zastaralyNahledNeprepiseZapsaneVydani() = testVm {
        for (preruseny in listOf(false, true)) {
            val s = StanekTisku(this)
            val spojit = CompletableDeferred<Unit>()
            s.priprav(if (preruseny) Akce.TISK_PRERUSENY else Akce.TISK)
            s.priPripojeni = { spojit.await().let { null } }
            s.vm().vytiskni()
            val cteni = CompletableDeferred<Unit>()
            s.evidence.poCteni = { cteni.await() }
            val novy = s.vm()
            assertEquals(FazeUctenky.NACITANI, novy.stav.faze)
            s.evidence.poCteni = {}
            spojit.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, s.evidence.pocet(KanalUctenky.TISK))
            cteni.complete(Unit)
            advanceUntilIdle()
            assertEquals(FazeUctenky.HOTOVO, novy.stav.faze)
            assertTrue(novy.stav.dalsiVydaniJeKopie, "preruseny=$preruseny")
            assertNotEquals(PrubehUctenky.Nic, novy.prubeh)
        }
    }

    @Test
    fun nouzovyTiskSeNeztratiAniNezapocita() = testVm {
        val s = StanekTisku(this)
        val prvni = s.vm()
        s.priprav(Akce.TISK_NOUZOVY)
        prvni.vytiskni()
        advanceUntilIdle()
        val nouzove = PrubehUctenky.Hotovo(kopie = true, nouzove = true)
        assertEquals(nouzove, prvni.prubeh)
        s.priprav(Akce.TISK)
        // nová obrazovka: DISPLEJ se už zaznamená, varování o nezapsaném výtisku přesto zůstane
        val novy = s.vm()
        assertEquals(nouzove, novy.prubeh)
        assertTrue(novy.stav.nouzove && !novy.stav.dalsiVydaniJeKopie)
        novy.vytiskni()
        advanceUntilIdle()
        assertFalse(novy.stav.nouzove)
        assertTrue(novy.stav.dalsiVydaniJeKopie)
        assertEquals(listOf(true, false), s.kopieNaPapire(), "nouzový výtisk originál nespotřebuje")
    }

    /** Výsledek nouzového tisku je na nové obrazovce dřív než její účtenka: zápis DISPLEJE varování nesmaže. */
    @Test
    fun nouzovyTiskPrezijePozdniNacteniUctenky() = testVm {
        val s = StanekTisku(this)
        val prvni = s.vm()
        s.priprav(Akce.TISK_NOUZOVY)
        prvni.vytiskni()
        advanceUntilIdle()
        s.priprav(Akce.TISK)
        val cteni = CompletableDeferred<Unit>()
        s.evidence.poCteni = { cteni.await() }
        val novy = s.vm()
        assertEquals(PrubehUctenky.Hotovo(kopie = true, nouzove = true), novy.prubeh)
        cteni.complete(Unit)
        advanceUntilIdle()
        assertEquals(FazeUctenky.HOTOVO, novy.stav.faze)
        assertTrue(novy.stav.nouzove)
    }

    /** DISPLEJ se nezapsal, prvním zapsaným vydáním je tisk: popis sortimentu musí dostat on. */
    @Test
    fun popisSortimentuSePredaTiskuJakoPrvnimuVydani() = testVm {
        val s = StanekTisku(this, EvidenceVPameti(polozky = emptyList()))
        val vm = s.vm()
        assertEquals(FazeUctenky.POPIS, vm.stav.faze)
        vm.vytiskni() // bez účtenky není co tisknout
        s.evidence.zapisSelze = true
        vm.zmenPopis("Trdelník")
        vm.zobraz()
        assertEquals(FazeUctenky.HOTOVO, vm.stav.faze)
        s.evidence.zapisSelze = false
        vm.vytiskni()
        advanceUntilIdle()
        assertEquals(hotovo, vm.prubeh)
        assertEquals(listOf(KanalUctenky.TISK), s.evidence.zaznamy())
        val papir = textNaPapire(s.vytisky.single(), s.profil)
        assertTrue(papir.any { "Trdelnik" in it }, "$papir")
    }

    // --- log

    @Test
    fun logBezVyjimekAdresyAObsahu() = testVm {
        val scenare = listOf<Pair<String, StanekTisku.() -> Unit>>(
            "v pořádku" to {},
            "čtení profilu" to { uloziste.vyjimkaNacti = IllegalStateException(TAJNE) },
            "uložení profilu" to { uloziste.vyjimkaUloz = Odpojeno() },
            "zámek" to { zamek.vyjimka = IllegalStateException(TAJNE) },
            "podmínky" to { podminky.vyjimka = IllegalStateException(TAJNE) },
            "připojení" to { priPripojeni = { throw IllegalStateException(TAJNE) } },
            "ESC @" to { priZapisu = { _, _ -> throw Odpojeno() } },
            "data" to { priZapisu = { i, _ -> if (i == 4) throw IllegalStateException(TAJNE) } },
            "vydání" to { evidence.poZapisu = { error(TAJNE) } },
            "nouzové vydání" to { evidence.zapisSelze = true },
            "PDF" to { pdf.vyjimka = IllegalStateException(TAJNE) },
            "sdílení" to { sdilej = { error(TAJNE) } },
        )
        for ((popis, nastav) in scenare) {
            val s = StanekTisku(this)
            val vm = s.vm()
            s.nastav()
            val stavy = mutableListOf<String>()
            vm.vytiskni()
            advanceUntilIdle()
            stavy += "${vm.stav} ${s.sluzba.stav.value}"
            vm.poslatPdf()
            advanceUntilIdle()
            stavy += "${vm.stav} ${s.sluzba.stav.value}"
            s.vm() // čte profil znovu
            val vse = (s.log.zpravy + stavy).joinToString("\n")
            for (t in ZAKAZANE) assertFalse(t in vse, "$popis: '$t' v:\n$vse")
            assertTrue(s.log.vyjimky.isEmpty(), popis)
            assertTrue("trzba=1" in vse, "$popis: podle logu má jít tržba dohledat:\n$vse")
        }
        // kontrola samotného testu: obsah, který se hledá, na výtisku opravdu je
        val s = StanekTisku(this)
        s.vm().vytiskni()
        advanceUntilIdle()
        val papir = textNaPapire(s.vytisky.single(), s.profil).joinToString("\n")
        for (t in listOf("89,50", "2710000001", "7a91c3d2")) assertTrue(t in papir && t in ZAKAZANE, papir)
        assertTrue(testTextyUctenky().celkem in papir)
    }

    private companion object {
        val PDF = setOf(Akce.PDF, Akce.PDF_CHYBA)
        const val TAJNE = "tajná chyba 00:11:22:33:44:55 Testovací tiskárna Langoš"
        val ZAKAZANE = listOf(
            "tajná", "00:11:22", "Testovací", "Lango", "Včel", "Vcel", "Medová", "89,50", "2710000001", "7a91c3d2",
            EvidenceVPameti.EIC, "MOBIL-K7M3",
        )
    }
}
