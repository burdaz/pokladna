@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.storno

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.hotovoStorno
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.qrRezervace
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Storno – doplněk k [StornoViewModelTest] (docs/36 kap. 2.7, 4.2, 7 U4): validace v poli, všechny výsledky `core`,
 * `Obsazeno`, dohledání po `Chyba`/`DbNedostupna`, karta času, oddělení výsledků Storna a Prodeje, log bez částek.
 */
class StornoViewModelDoplnekTest {
    private class S(
        val vm: StornoViewModel,
        val jadro: FakeJadro,
        val relace: ProdejRelace,
        val udalosti: MutableList<UdalostStorna>,
        val log: MutableList<String>,
    )

    private fun TestScope.sestav(j: FakeJadro, relace: ProdejRelace = ProdejRelace(FakeZdroj(j), backgroundScope)): S {
        val log = mutableListOf<String>()
        val vm = StornoViewModel(
            trzbaId = 5,
            zdroj = FakeZdroj(j),
            relace = relace,
            sestaveni = SestaveniInfo(overeneProTest(true)),
            logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test"),
        )
        val udalosti = mutableListOf<UdalostStorna>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        return S(vm, j, relace, udalosti, log)
    }

    /** Potvrzený prodej č. 5: hotová a QR část v haléřích (obě > 0 = kombinovaná). */
    private fun FakeJadro.sProdejem(hotove: Long = 10_000, qr: Long = 0, zbytek: Long = hotove + qr): FakeJadro {
        val zpusob = when {
            hotove > 0 && qr > 0 -> ZpusobPlatby.KOMBINOVANA
            qr > 0 -> ZpusobPlatby.BEZHOTOVOSTNE
            else -> ZpusobPlatby.HOTOVE
        }
        val r = radek(5, celkem = hotove + qr)
            .copy(hotove = Halere(hotove), bezhotovostne = Halere(qr), zpusob = zpusob)
        historie.detaily[5] = detail(r, StavEetTrzby.Potvrzena("POK", 1, emptyList()), zbytek = Halere(zbytek))
        return this
    }

    private fun S.vratAPotvrd() {
        vm.vratit()
        vm.potvrd()
    }

    // --- Prodej na stejné relaci (automat operací) ---

    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    private fun prodejVm(j: FakeJadro, relace: ProdejRelace) =
        ProdejViewModel(FakeZdroj(j), relace, Predvolby(med), object : NastaveniProdeje {})

    private fun TestScope.potvrzeniProdeje(p: ProdejViewModel): MutableList<Long> {
        val l = mutableListOf<Long>()
        backgroundScope.launch { p.otevreniPotvrzeni.collect { l += it } }
        return l
    }

    // --- validace v poli ---

    @Test
    fun zapornaCastkaSeDoPoleNedostane() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.vm.zmenVstup("-30")
        assertEquals("30", s.vm.uiState.value.vstup)
        assertEquals(Halere(3_000), s.vm.uiState.value.zadani.castka)
        s.vm.zmenVstup("-")
        assertEquals("", s.vm.uiState.value.vstup)
        assertFalse(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun nulaANadZbytekNeotevrouDialogAJadroSeNevola() = testVm {
        val s = sestav(FakeJadro().sProdejem(zbytek = 5_000))
        for ((vstup, chyba) in listOf("0" to ChybaZadani.NULA, "51" to ChybaZadani.PREVYSUJE)) {
            s.vm.zmenVstup(vstup)
            assertEquals(chyba, s.vm.uiState.value.zadani.chyba, vstup)
            s.vm.vratit()
            assertNull(s.vm.uiState.value.dialog, vstup)
            s.vm.potvrd()
        }
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun haleruPrevodemDojdouDoJadraBezZaokrouhleni() = testVm {
        val s = sestav(FakeJadro().sProdejem(hotove = 0, qr = 2_450))
        s.vratAPotvrd()
        assertEquals(Triple(TrzbaId(5), Halere(2_450), ZpusobVraceni.PREVOD), s.jadro.prodej.stornoVolani.single())
    }

    @Test
    fun plneVracenoNicNespustiAniPoZadaniCastky() = testVm {
        val s = sestav(FakeJadro().sProdejem(zbytek = 0))
        assertEquals("", s.vm.uiState.value.vstup)
        assertEquals(Stornovatelnost.PLNE_VRACENO, s.vm.uiState.value.stornovatelnost)
        s.vm.zmenVstup("10")
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vratAPotvrd()
        assertNull(s.vm.uiState.value.dialog)
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun kombinovanaQrCastSHaleriHotovaJenCeleKc() = testVm {
        val s = sestav(FakeJadro().sProdejem(hotove = 10_000, qr = 2_450))
        assertEquals(ZpusobVraceni.HOTOVE, s.vm.uiState.value.zpusob)
        assertEquals("100", s.vm.uiState.value.vstup)
        assertEquals(KombinovaneStorno(Halere(10_000), Halere(2_450)), s.vm.uiState.value.kombinovana)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        assertEquals("24,50", s.vm.uiState.value.vstup)
        s.vm.zvolZpusob(ZpusobVraceni.HOTOVE)
        assertEquals("100", s.vm.uiState.value.vstup)
        s.vm.zmenVstup("24,50")
        assertEquals(ChybaZadani.HALERE_HOTOVE, s.vm.uiState.value.zadani.chyba)
    }

    @Test
    fun kombinovanaUiHlidaZbytekZvoleneCasti() = testVm {
        // docs/36 kap. 4.2 bod 8: HOTOVE ≤ zbývající hotová část, PREVOD ≤ zbývající QR část, celkem ≤ zbytek
        val s = sestav(FakeJadro().sProdejem(hotove = 10_000, qr = 15_000))
        assertEquals(ZpusobVraceni.HOTOVE, s.vm.uiState.value.zpusob)
        s.vm.zmenVstup("100")
        assertEquals(Zadani(Halere(10_000), null), s.vm.uiState.value.zadani)
        s.vm.zmenVstup("101")
        assertEquals(ChybaZadani.PREVYSUJE_CAST, s.vm.uiState.value.zadani.chyba)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.zmenVstup("251")
        assertEquals(ChybaZadani.PREVYSUJE, s.vm.uiState.value.zadani.chyba)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zmenVstup("150")
        assertEquals(Zadani(Halere(15_000), null), s.vm.uiState.value.zadani)
        s.vm.zmenVstup("150,01")
        assertEquals(ChybaZadani.PREVYSUJE_CAST, s.vm.uiState.value.zadani.chyba)
    }

    @Test
    fun zmenaZpusobuAPoleBehemDialoguSeIgnoruje() = testVm {
        val s = sestav(FakeJadro().sProdejem(hotove = 10_000, qr = 2_450))
        s.vm.vratit()
        val dialog = assertNotNull(s.vm.uiState.value.dialog)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zmenVstup("1")
        assertEquals(ZpusobVraceni.HOTOVE, s.vm.uiState.value.zpusob)
        assertEquals("100", s.vm.uiState.value.vstup)
        assertEquals(dialog, s.vm.uiState.value.dialog)
        s.vm.potvrd()
        assertEquals(Triple(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE), s.jadro.prodej.stornoVolani.single())
    }

    @Test
    fun dvojiVratitJedenDialogAPotvrdBezDialoguNic() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.vm.potvrd()
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
        s.vm.vratit()
        val d = s.vm.uiState.value.dialog
        s.vm.zmenVstup("1")
        s.vm.vratit()
        assertEquals(d, s.vm.uiState.value.dialog)
        s.vm.zavriDialog()
        s.vm.potvrd()
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
    }

    // --- výsledky core → hláška ---

    @Test
    fun zarizeniNeoverenoVsechnyDuvody() = testVm {
        for (duvod in DuvodBlokaceProdeje.entries) {
            val s = sestav(FakeJadro().sProdejem())
            s.jadro.prodej.stornoVysledek = ProdejVysledek.ZarizeniNeovereno(duvod)
            s.vratAPotvrd()
            val ocekavano =
                if (duvod == DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI) ChybaStorna.ZARIZENI_CEKA else ChybaStorna.TREZOR
            assertEquals(ocekavano, s.vm.uiState.value.chyba, duvod.name)
            assertEquals(StavProdeje.Volny, s.relace.stav.value, duvod.name)
        }
    }

    @Test
    fun poSelhaniJdeStornoPotvrditZnovuAProjde() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        s.vratAPotvrd()
        assertEquals(ChybaStorna.PREVYSUJE_ZBYTEK, s.vm.uiState.value.chyba)
        assertTrue(s.vm.uiState.value.lzeVratit)
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(40, 10_000))
        s.vratAPotvrd()
        assertNull(s.vm.uiState.value.chyba)
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(40, 5)), s.udalosti)
        assertEquals(2, s.jadro.prodej.stornoVolani.size)
    }

    @Test
    fun neverohodnyCasPotvrzeniCasuSmazeHlaskuAStornoSeNezopakuje() = testVm {
        val j = FakeJadro().sProdejem()
        val verdikt = TestovaciTovarny.neverohodnyCas(aktualniCas = CAS, casPoslednihoZaznamu = CAS + 900)
        j.prodej.blokaceCasu = verdikt
        val s = sestav(j)
        s.vratAPotvrd()
        assertEquals(ChybaStorna.CAS, s.vm.uiState.value.chyba)
        assertTrue(s.vm.uiState.value.cas.lzePotvrdit)
        // stav se uvolnil (karta času není „běžící operace“)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        s.vm.hodinySpravne()
        val d = assertNotNull(s.vm.uiState.value.cas.dialog)
        s.vm.zmenVstupCasu(d.datum)
        s.vm.potvrdCas()
        assertEquals(listOf(verdikt.potvrzeni), s.jadro.prodej.potvrzeneTokeny)
        val st = s.vm.uiState.value
        assertNull(st.chyba)
        assertNull(st.cas.karta)
        // storno se po potvrzení času samo nezopakuje (docs/36 kap. 4.2 bod 8)
        assertEquals(1, s.jadro.prodej.stornoVolani.size)
        assertTrue(s.udalosti.isEmpty())
        assertTrue(st.lzeVratit)
    }

    // --- Obsazeno: jiná operace běží, je nejasná nebo nepřevzatá ---

    @Test
    fun nejasnyProdejHlasiObsazenoAStornoNeniNejasne() = testVm {
        val j = FakeJadro().sProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        j.prodej.vyjimkaPriProdeji = IllegalStateException("x")
        relace.prodejHotove(listOf(polozka()), Halere(10_000))
        assertEquals(StavProdeje.Nejasny(TypOperace.PRODEJ_HOTOVE), relace.stav.value)
        val s = sestav(j, relace)
        // nejasný je prodej, ne storno: obrazovka Storna neukazuje „Ověřit znovu“ svého storna
        assertFalse(s.vm.uiState.value.nejasny)
        s.vratAPotvrd()
        assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        assertEquals(StavProdeje.Nejasny(TypOperace.PRODEJ_HOTOVE), relace.stav.value)
    }

    @Test
    fun nepreveztyHotovoProdejeHlasiObsazenoAPozdejsiVysledekProdejeStornoNeprevezme() = testVm {
        val j = FakeJadro().sProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        relace.prodejHotove(listOf(polozka()), Halere(10_000))
        val hotovo = assertIs<StavProdeje.Hotovo>(relace.stav.value)
        val s = sestav(j, relace)
        assertTrue(s.udalosti.isEmpty())
        s.vratAPotvrd()
        assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba)
        assertEquals(hotovo, relace.stav.value)
        // Potvrzení prodeje převzalo, další prodej selže: chyba prodeje se na Stornu neukáže
        relace.novy()
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        relace.prodejHotove(listOf(polozka()), Halere(10_000))
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Selhal>(relace.stav.value).typ)
        assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba)
        assertTrue(s.udalosti.isEmpty())
        assertTrue(j.prodej.stornoVolani.isEmpty())
        // Storno chybu prodeje nepřevzalo ani nezahodilo (`novy()` volá jen pro své storno)
        assertIs<StavProdeje.Selhal>(relace.stav.value)
    }

    @Test
    fun probihajiciPotvrzeniCasuHlasiObsazenoANeniUkladam() = testVm {
        val j = FakeJadro().sProdejem()
        j.prodej.branaPotvrdCas = CompletableDeferred()
        val s = sestav(j)
        backgroundScope.launch { s.relace.potvrdCas(TestovaciTovarny.tokenPotvrzeni()) }
        assertEquals(StavProdeje.Probiha(TypOperace.POTVRZENI_CASU), s.relace.stav.value)
        assertFalse(s.vm.uiState.value.ukladam)
        s.vratAPotvrd()
        assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba)
        j.prodej.branaPotvrdCas!!.complete(Unit)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        // hlášku lze zavřít a storno pak projde
        s.vm.zavriHlasku()
        assertNull(s.vm.uiState.value.chyba)
        s.vratAPotvrd()
        assertEquals(1, j.prodej.stornoVolani.size)
        assertEquals(1, s.udalosti.size)
    }

    // --- dohledání po Chyba / DbNedostupna ---

    @Test
    fun poChybeNenalezenoJeHlaskaChybaAStavVolny() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        s.vratAPotvrd()
        assertEquals(ChybaStorna.CHYBA, s.vm.uiState.value.chyba)
        assertFalse(s.vm.uiState.value.nejasny)
        assertTrue(s.udalosti.isEmpty())
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
    }

    @Test
    fun poDbNedostupnaNenalezenoJeHlaskaDb() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        s.vratAPotvrd()
        assertEquals(ChybaStorna.DB_NEDOSTUPNA, s.vm.uiState.value.chyba)
        assertTrue(s.udalosti.isEmpty())
    }

    @Test
    fun poDbNedostupnaNalezenoJdeNaPotvrzeni() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        s.jadro.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(41, 10_000))
        s.vratAPotvrd()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(41, 5)), s.udalosti)
        assertNull(s.vm.uiState.value.chyba)
    }

    @Test
    fun necitelneJeNejasnyAOverZnovuBezStornaUkazeChybu() = testVm {
        val s = sestav(FakeJadro().sProdejem())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        s.jadro.prodej.posledniPoStornu = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        s.vratAPotvrd()
        var st = s.vm.uiState.value
        assertTrue(st.nejasny)
        assertFalse(st.lzeVratit)
        assertNull(st.chyba)
        // čtení stále nejde: zůstává nejasné, nic se nezopakovalo
        s.vm.overZnovu()
        assertTrue(s.vm.uiState.value.nejasny)
        // čtení jde, storno nevzniklo → chyba, stav uvolněn, lze zkusit znovu
        s.jadro.prodej.posledni = ProdejVysledek.Ok(null)
        s.vm.overZnovu()
        st = s.vm.uiState.value
        assertFalse(st.nejasny)
        assertEquals(ChybaStorna.CHYBA, st.chyba)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertTrue(st.lzeVratit)
        assertTrue(s.udalosti.isEmpty())
        assertEquals(1, s.jadro.prodej.stornoVolani.size)
    }

    @Test
    fun noveStornoStejneCastkyKJinePuvodniSeDohledaJakoNase() = testVm {
        // DOKUMENTACE CHOVÁNÍ (viz ProdejRelaceStornoDoplnekTest): bez vazby v HotovaTrzba se nová tržba storna stejné
        // částky přijme jako naše a Potvrzení se otevře s odkazem na tuto původní tržbu
        val s = sestav(FakeJadro().sProdejem())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        s.jadro.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(30, 10_000, "2710000030"))
        s.vratAPotvrd()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(30, 5)), s.udalosti)
    }

    // --- výsledek storna nepřevezme Prodej, výsledek prodeje/QR nepřevezme Storno ---

    @Test
    fun hotovoStornaNevyprazdniKosikANenavigujeProdejAPakProdejProjde() = testVm {
        val j = FakeJadro().sProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val p = prodejVm(j, relace)
        val potvrzeni = potvrzeniProdeje(p)
        p.pridejPredvolbu(med)
        val s = sestav(j, relace)
        s.vratAPotvrd()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(9, 5)), s.udalosti)
        assertEquals(1, p.uiState.value.kosik.size)
        assertTrue(potvrzeni.isEmpty())
        // nepřevzatý Hotovo storna: Prodej ho ukáže jako kartu (ne jako svůj prodej) a prodávat nelze
        assertEquals(TypOperace.STORNO, assertIs<StavProdeje.Hotovo>(p.uiState.value.stavProdeje).typ)
        assertFalse(p.uiState.value.prodejDostupny)
        // Potvrzení storna převzalo (onCleared → novy): prodej projde a patří Prodeji
        relace.novy()
        j.prodej.brana = CompletableDeferred()
        p.hotove()
        assertEquals(StavProdeje.Probiha(TypOperace.PRODEJ_HOTOVE), relace.stav.value)
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        assertEquals(1, j.prodej.pocetProdeju)
        assertEquals(listOf(1L), potvrzeni)
        assertTrue(p.uiState.value.kosik.isEmpty())
        assertEquals(1, s.udalosti.size)
    }

    @Test
    fun selhaniStornaSeVProdejiNeukazeAniNeprevezmeKartuCasu() = testVm {
        val j = FakeJadro().sProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val p = prodejVm(j, relace)
        p.pridejPredvolbu(med)
        // Storno obrazovka už je zavřená: Selhal storna zůstane v relaci
        for (v in listOf(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            TestovaciTovarny.neverohodnyCas(aktualniCas = CAS, casPoslednihoZaznamu = CAS + 900),
        )) {
            j.prodej.stornoVysledek = v
            relace.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
            assertEquals(StavProdeje.Selhal(v, TypOperace.STORNO), relace.stav.value)
            val st = p.uiState.value
            assertEquals(StavProdeje.Volny, st.stavProdeje)
            assertNull(st.chyba)
            assertNull(st.cas.karta)
            assertEquals(1, st.kosik.size)
            assertTrue(st.lzeHotove)
        }
    }

    @Test
    fun vysledekProdejeStornoNeprevezme() = testVm {
        val j = FakeJadro().sProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val p = prodejVm(j, relace)
        val s = sestav(j, relace)
        j.prodej.brana = CompletableDeferred()
        p.pridejPredvolbu(med)
        p.hotove()
        assertEquals(StavProdeje.Probiha(TypOperace.PRODEJ_HOTOVE), relace.stav.value)
        // běžící prodej není „Ukládám“ Storna
        assertFalse(s.vm.uiState.value.ukladam)
        j.prodej.brana!!.complete(Unit)
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Hotovo>(relace.stav.value).typ)
        assertTrue(s.udalosti.isEmpty())
        assertNull(s.vm.uiState.value.chyba)
        relace.novy()
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        p.pridejPredvolbu(med)
        p.hotove()
        assertIs<StavProdeje.Selhal>(relace.stav.value)
        assertNull(s.vm.uiState.value.chyba)
        assertTrue(s.udalosti.isEmpty())
    }

    @Test
    fun hotovoQrZaplacenoNenavigujeStorno() = testVm {
        val j = FakeJadro().sProdejem()
        j.prodej.rezervace = qrRezervace()
        val s = sestav(j)
        assertTrue(s.relace.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        assertEquals(TypOperace.QR_ZAPLACENO, assertIs<StavProdeje.Hotovo>(s.relace.stav.value).typ)
        assertTrue(s.udalosti.isEmpty())
        assertNull(s.vm.uiState.value.chyba)
        assertFalse(s.vm.uiState.value.ukladam)
    }

    // --- log ---

    @Test
    fun logBezCastekVeVsechVetvichStorna() = testVm {
        // 4 321 Kč: číslo, které se v id ani čase nevyskytuje
        val s = sestav(FakeJadro().sProdejem(hotove = CASTKA))
        val p = s.jadro.prodej
        assertEquals("4321", s.vm.uiState.value.vstup)
        // Ok
        p.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(77, CASTKA))
        s.vratAPotvrd()
        s.relace.novy()
        // StornoNelze
        p.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        s.vratAPotvrd()
        // Chyba → dohledáno
        p.stornoVysledek = ProdejVysledek.Chyba("X")
        p.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(78, CASTKA))
        s.vratAPotvrd()
        s.relace.novy()
        // nejasné → Ověřit znovu najde
        p.posledniPoStornu = null
        p.vyjimkaPriStornu = IllegalStateException("x")
        s.vratAPotvrd()
        assertTrue(s.vm.uiState.value.nejasny)
        p.posledni = ProdejVysledek.Ok(hotovoStorno(79, CASTKA))
        s.vm.overZnovu()
        s.relace.novy()
        // NeverohodnyCas
        p.vyjimkaPriStornu = null
        p.blokaceCasu = TestovaciTovarny.neverohodnyCas(aktualniCas = CAS, casPoslednihoZaznamu = CAS + 900)
        s.vratAPotvrd()

        assertEquals(5, p.stornoVolani.size)
        val stornoLog = s.log.filter { it.contains(":Storno:") }
        assertEquals(5, stornoLog.size, s.log.toString())
        assertTrue(stornoLog.all { it.contains("puvodni=5") })
        for (zakazane in listOf("4321", "432100", "4 321", "43,21")) {
            assertTrue(s.log.none { it.contains(zakazane) }, "log obsahuje částku: $zakazane")
        }
        assertNotEquals(0, s.udalosti.size)
    }

    private companion object {
        const val CAS = 1_800_000_000L
        const val CASTKA = 432_100L
    }
}
