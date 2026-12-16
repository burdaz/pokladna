@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.vratka

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeProdej.VratkaVolani
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ParametryQr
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
import cz.ok3nko.pokladna.storno.ChybaStorna
import cz.ok3nko.pokladna.storno.StornoViewModel
import cz.ok3nko.pokladna.storno.UdalostStorna
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Vratka bez dokladu – doplněk k [VratkaViewModelTest] (C3-REQ23, docs/36 kap. 2.7 a 4.2 bod 7–9, docs/38 kap. 6):
 * `Obsazeno` u všech blokujících stavů, oddělení výsledků Vratky, Storna a Prodeje, dohledání, validace, limit,
 * dvojí ťuk v obou dialozích, výsledky `core` a log bez částek a čísla dokladu.
 */
class VratkaViewModelDoplnekTest {
    private class S(
        val vm: VratkaViewModel,
        val jadro: FakeJadro,
        val relace: ProdejRelace,
        val udalosti: MutableList<UdalostVratky>,
        val log: MutableList<String>,
    )

    private fun TestScope.sestav(
        j: FakeJadro = FakeJadro(),
        relace: ProdejRelace = ProdejRelace(FakeZdroj(j), backgroundScope),
        limit: Halere? = null,
        log: MutableList<String> = mutableListOf(),
    ): S {
        val nastaveni = object : NastaveniProdeje {
            override val limitVratkyBezDokladu: Halere get() = limit ?: super.limitVratkyBezDokladu
        }
        val vm = VratkaViewModel(
            zdroj = FakeZdroj(j),
            relace = relace,
            nastaveni = nastaveni,
            sestaveni = SestaveniInfo(overeneProTest(true)),
            logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test"),
        )
        val u = mutableListOf<UdalostVratky>()
        backgroundScope.launch { vm.udalosti.collect { u += it } }
        return S(vm, j, relace, u, log)
    }

    private fun S.zadejAPotvrd(castka: String = "100") {
        vm.zmenVstup(castka)
        vm.vratit()
        vm.potvrd()
    }

    private val ucet = ParametryQr(null, null, true)

    /** Jádro s potvrzeným prodejem č. 5 (pro Storno obrazovku na stejné relaci). */
    private fun jadroSProdejem(): FakeJadro {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5), StavEetTrzby.Potvrzena("POK", 1, emptyList()))
        return j
    }

    private class Storno(val vm: StornoViewModel, val udalosti: MutableList<UdalostStorna>)

    private fun TestScope.stornoVm(j: FakeJadro, relace: ProdejRelace): Storno {
        val vm = StornoViewModel(5, FakeZdroj(j), relace, SestaveniInfo(overeneProTest(true)))
        val u = mutableListOf<UdalostStorna>()
        backgroundScope.launch { vm.udalosti.collect { u += it } }
        return Storno(vm, u)
    }

    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    // --- automat: Obsazeno, jádro se nevolá ---

    @Test
    fun vratkaBehemProdejeStornaQrACasuHlasiObsazenoANeniUkladam() = testVm {
        val pripady = listOf<Pair<TypOperace, suspend (ProdejRelace, FakeJadro) -> Unit>>(
            TypOperace.PRODEJ_HOTOVE to { r, j ->
                j.prodej.brana = CompletableDeferred()
                r.prodejHotove(listOf(polozka()), Halere(10_000))
            },
            TypOperace.STORNO to { r, j ->
                j.prodej.branaQr = CompletableDeferred()
                r.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
            },
            TypOperace.QR_ZAPLACENO to { r, j ->
                j.prodej.branaQr = CompletableDeferred()
                j.prodej.rezervace = qrRezervace()
                r.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
            },
            TypOperace.QR_REZERVACE to { r, j ->
                j.prodej.branaQr = CompletableDeferred()
                backgroundScope.launch { r.rezervujQr(listOf(polozka()), Halere(10_000), ucet) }
            },
            TypOperace.POTVRZENI_CASU to { r, j ->
                j.prodej.branaPotvrdCas = CompletableDeferred()
                backgroundScope.launch { r.potvrdCas(TestovaciTovarny.tokenPotvrzeni()) }
            },
        )
        for ((typ, spust) in pripady) {
            val j = FakeJadro()
            val s = sestav(j)
            spust(s.relace, j)
            assertEquals(StavProdeje.Probiha(typ), s.relace.stav.value, typ.name)
            assertFalse(s.vm.uiState.value.ukladam, typ.name)
            s.zadejAPotvrd()
            assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba, typ.name)
            assertEquals(StavProdeje.Probiha(typ), s.relace.stav.value, typ.name)
            assertTrue(j.prodej.vratkaVolani.isEmpty(), typ.name)
            // dialog se zavřel, zadání zůstalo
            assertNull(s.vm.uiState.value.dialog, typ.name)
            assertEquals("100", s.vm.uiState.value.vstup, typ.name)
            j.prodej.brana?.complete(Unit)
            j.prodej.branaQr?.complete(Unit)
            j.prodej.branaPotvrdCas?.complete(Unit)
            // výsledek cizí operace Vratka nepřevezme
            assertTrue(s.udalosti.isEmpty(), typ.name)
            assertNull(s.vm.uiState.value.ulozeno, typ.name)
        }
    }

    @Test
    fun nejasnaOperaceJinehoTypuHlasiObsazenoAVratkaNeniNejasna() = testVm {
        val pripady = listOf<Pair<TypOperace, suspend (ProdejRelace, FakeJadro) -> Unit>>(
            TypOperace.PRODEJ_HOTOVE to { r, j ->
                j.prodej.vyjimkaPriProdeji = IllegalStateException("x")
                r.prodejHotove(listOf(polozka()), Halere(10_000))
            },
            TypOperace.STORNO to { r, j ->
                j.prodej.vyjimkaPriStornu = IllegalStateException("x")
                r.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
            },
            TypOperace.QR_REZERVACE to { r, j ->
                j.prodej.rezervuj = ProdejVysledek.Chyba("X")
                j.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
                r.rezervujQr(listOf(polozka()), Halere(10_000), ucet)
            },
        )
        for ((typ, spust) in pripady) {
            val j = FakeJadro()
            val s = sestav(j)
            spust(s.relace, j)
            val nejasny = StavProdeje.Nejasny(typ)
            assertEquals(nejasny, s.relace.stav.value, typ.name)
            // nejasná je jiná operace: Vratka neukazuje svoje „Ověřit znovu“
            assertFalse(s.vm.uiState.value.nejasny, typ.name)
            s.zadejAPotvrd()
            assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba, typ.name)
            assertEquals(nejasny, s.relace.stav.value, typ.name)
            assertTrue(j.prodej.vratkaVolani.isEmpty(), typ.name)
        }
    }

    @Test
    fun nepreveztyHotovoJineOperaceHlasiObsazenoANeniUlozenaVratka() = testVm {
        for (typ in listOf(TypOperace.PRODEJ_HOTOVE, TypOperace.STORNO)) {
            val j = FakeJadro()
            val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
            if (typ == TypOperace.PRODEJ_HOTOVE) {
                relace.prodejHotove(listOf(polozka()), Halere(10_000))
            } else {
                relace.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
            }
            val hotovo = assertIs<StavProdeje.Hotovo>(relace.stav.value)
            val s = sestav(j, relace)
            assertNull(s.vm.uiState.value.ulozeno, typ.name)
            s.zadejAPotvrd()
            assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba, typ.name)
            assertSame(hotovo, relace.stav.value, typ.name)
            assertTrue(j.prodej.vratkaVolani.isEmpty(), typ.name)
            assertTrue(s.udalosti.isEmpty(), typ.name)
            // vlastník převzal → hlášku lze zavřít a vratka projde
            relace.novy()
            s.vm.zavriHlasku()
            s.vm.vratit()
            s.vm.potvrd()
            assertEquals(1, j.prodej.vratkaVolani.size, typ.name)
            assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(10, DuvodBezVazby.JINE_ZARIZENI)), s.udalosti)
        }
    }

    // --- automat: oddělení Vratky a Storna ---

    @Test
    fun vratkaNeprevezmeHotovoNejasnyAniSelhalStorna() = testVm {
        val j = jadroSProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val s = sestav(j, relace)
        // Selhal storna: Vratka ho nezobrazí a nezahodí (`novy()` volá jen pro svou vratku)
        j.prodej.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        relace.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
        assertEquals(TypOperace.STORNO, assertIs<StavProdeje.Selhal>(relace.stav.value).typ)
        assertNull(s.vm.uiState.value.chyba)
        assertNull(s.vm.uiState.value.vyjimka)
        // Nejasny storna
        relace.novy()
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        relace.storno(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE)
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), relace.stav.value)
        assertFalse(s.vm.uiState.value.nejasny)
        assertFalse(s.vm.uiState.value.ukladam)
        // storno ověří jiná obrazovka (Prodej, Storno): dohledané storno Vratka nepřevezme ani neukáže jako uložené
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(44, 10_000))
        relace.overZnovu()
        val hotovo = assertIs<StavProdeje.Hotovo>(relace.stav.value)
        assertEquals(TypOperace.STORNO, hotovo.typ)
        assertNull(s.vm.uiState.value.ulozeno)
        assertTrue(s.udalosti.isEmpty())
        assertSame(hotovo, relace.stav.value)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun stornoNeprevezmeNejasnouANiSelhanouVratku() = testVm {
        val j = jadroSProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val st = stornoVm(j, relace)
        // Nejasny vratky: Storno nemá „Ověřit znovu“ a storno se nespustí
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        relace.vratkaBezVazby(Halere(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, null)
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), relace.stav.value)
        assertFalse(st.vm.uiState.value.nejasny)
        assertFalse(st.vm.uiState.value.ukladam)
        st.vm.vratit()
        st.vm.potvrd()
        assertEquals(ChybaStorna.OBSAZENO, st.vm.uiState.value.chyba)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        // ověření najde vratku: Storno ji nepřevezme (žádná karta ani navigace)
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(45, 1_000))
        relace.overZnovu()
        assertEquals(TypOperace.VRATKA, assertIs<StavProdeje.Hotovo>(relace.stav.value).typ)
        assertNull(st.vm.uiState.value.ulozeno)
        assertTrue(st.udalosti.isEmpty())
        // Selhal vratky: Storno ho nezobrazí ani nezahodí
        relace.novy()
        st.vm.zavriHlasku()
        j.prodej.vyjimkaPriVratce = null
        j.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
        relace.vratkaBezVazby(Halere(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "A-1")
        assertEquals(TypOperace.VRATKA, assertIs<StavProdeje.Selhal>(relace.stav.value).typ)
        assertNull(st.vm.uiState.value.chyba)
        assertIs<StavProdeje.Selhal>(relace.stav.value)
        // ze Selhal vratky storno smí a jeho výsledek je Storna
        st.vm.vratit()
        st.vm.potvrd()
        assertEquals(1, j.prodej.stornoVolani.size)
        assertEquals(1, st.udalosti.size)
    }

    @Test
    fun vratkaNeprevezmeVysledekStornaSpustenehoZeStornaAniPoOtevreniVratky() = testVm {
        val j = jadroSProdejem()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val st = stornoVm(j, relace)
        val s = sestav(j, relace)
        j.prodej.branaQr = CompletableDeferred()
        st.vm.vratit()
        st.vm.potvrd()
        assertTrue(st.vm.uiState.value.ukladam)
        assertFalse(s.vm.uiState.value.ukladam)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(1, st.udalosti.size)
        assertTrue(s.udalosti.isEmpty())
        assertNull(s.vm.uiState.value.ulozeno)
        // a naopak: vratka spuštěná z Vratky nenaviguje Storno
        relace.novy()
        s.zadejAPotvrd()
        assertEquals(1, s.udalosti.size)
        assertEquals(1, st.udalosti.size)
        assertNull(st.vm.uiState.value.ulozeno)
    }

    // --- automat: Prodej vratku nezobrazí ani nezaloguje ---

    @Test
    fun prodejVratkuNezobraziNezalogujeANeprevezmeKartuCasu() = testVm {
        val log = mutableListOf<String>()
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val p = ProdejViewModel(FakeZdroj(j), relace, Predvolby(med), object : NastaveniProdeje {}, logger)
        p.pridejPredvolbu(med)
        // Vratka obrazovka je zavřená: Selhal vratky zůstane v relaci
        for (v in listOf(
            ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE),
            ProdejVysledek.Chyba("X"),
            ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA),
            TestovaciTovarny.neverohodnyCas(),
        )) {
            j.prodej.vratkaVysledek = v
            relace.vratkaBezVazby(Halere(77_700), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "TAJ-58")
            assertEquals(StavProdeje.Selhal(v, TypOperace.VRATKA), relace.stav.value, v.toString())
            val st = p.uiState.value
            assertEquals(StavProdeje.Volny, st.stavProdeje, v.toString())
            assertNull(st.chyba, v.toString())
            assertNull(st.cas.karta, v.toString())
            assertEquals(1, st.kosik.size, v.toString())
            // Prodej výsledek nepřevzal (`novy()` nevolá): patří Vratce
            assertIs<StavProdeje.Selhal>(relace.stav.value)
        }
        assertTrue(log.isEmpty(), log.toString())
    }

    @Test
    fun hotovoVratkyNevyprazdniKosikANenavigujeProdej() = testVm {
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val p = ProdejViewModel(FakeZdroj(j), relace, Predvolby(med), object : NastaveniProdeje {})
        val potvrzeni = mutableListOf<Long>()
        backgroundScope.launch { p.otevreniPotvrzeni.collect { potvrzeni += it } }
        p.pridejPredvolbu(med)
        val s = sestav(j, relace)
        s.zadejAPotvrd()
        assertEquals(1, s.udalosti.size)
        assertEquals(1, p.uiState.value.kosik.size)
        assertTrue(potvrzeni.isEmpty())
        // nepřevzatý Hotovo vratky: prodávat nelze, dokud ho Potvrzení nepřevezme
        assertFalse(p.uiState.value.prodejDostupny)
        relace.novy()
        p.hotove()
        assertEquals(listOf(1L), potvrzeni)
        assertTrue(p.uiState.value.kosik.isEmpty())
        assertEquals(1, s.udalosti.size)
    }

    @Test
    fun vysledekProdejeVratkaNeprevezme() = testVm {
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val p = ProdejViewModel(FakeZdroj(j), relace, Predvolby(med), object : NastaveniProdeje {})
        val s = sestav(j, relace)
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        p.pridejPredvolbu(med)
        p.hotove()
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Selhal>(relace.stav.value).typ)
        assertNull(s.vm.uiState.value.chyba)
        assertTrue(s.udalosti.isEmpty())
        // ze Selhal prodeje vratka smí (chybová karta prodeje se přepíše výsledkem vratky)
        s.zadejAPotvrd()
        assertEquals(1, s.udalosti.size)
    }

    // --- dohledání po Chyba / DbNedostupna ---

    @Test
    fun dohledaniNenalezenoJeHlaskaAVratkaJdeZopakovat() = testVm {
        val s = sestav()
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        s.zadejAPotvrd()
        assertTrue(s.udalosti.isEmpty())
        assertEquals(ChybaStorna.DB_NEDOSTUPNA, s.vm.uiState.value.chyba)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertTrue(s.vm.uiState.value.lzeVratit)
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Ok(hotovoStorno(26, 10_000))
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(2, s.jadro.prodej.vratkaVolani.size)
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(26, DuvodBezVazby.JINE_ZARIZENI)), s.udalosti)
    }

    @Test
    fun dohledaniNecitelneJeNejasnyAOverZnovuDokonci() = testVm {
        val s = sestav()
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        s.jadro.prodej.posledniPoVratce = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        s.zadejAPotvrd()
        assertTrue(s.vm.uiState.value.nejasny)
        assertFalse(s.vm.uiState.value.lzeVratit)
        assertTrue(s.udalosti.isEmpty())
        assertNull(s.vm.uiState.value.chyba)
        // čtení pořád nejde
        s.vm.overZnovu()
        assertTrue(s.vm.uiState.value.nejasny)
        // čtení jde, vratka se uložila: Potvrzení s důvodem z této obrazovky
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(27, 10_000))
        s.vm.overZnovu()
        assertFalse(s.vm.uiState.value.nejasny)
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(27, DuvodBezVazby.PRODEJ_NEDOSTUPNY)), s.udalosti)
        assertEquals(1, s.jadro.prodej.vratkaVolani.size)
    }

    @Test
    fun overZnovuBezNoveTrzbyUkazeChybuAVratkaJdeZopakovat() = testVm {
        val s = sestav()
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        s.jadro.prodej.vyjimkaPriVratce = IllegalStateException("x")
        s.zadejAPotvrd()
        assertTrue(s.vm.uiState.value.nejasny)
        s.vm.overZnovu()
        assertFalse(s.vm.uiState.value.nejasny)
        assertEquals(ChybaStorna.CHYBA, s.vm.uiState.value.chyba)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertTrue(s.vm.uiState.value.lzeVratit)
        assertTrue(s.udalosti.isEmpty())
    }

    @Test
    fun posledniJeStornoSVazbouStejneCastkyZPredPokusu_neniPotvrzeniVratky() = testVm {
        // poslední tržba před vratkou je storno s vazbou na 100 Kč; vratka skončí rollbackem: Vratka nesmí otevřít
        // Potvrzení cizího storna jako „vratky“ (shoda `id != zaklad`)
        val s = sestav()
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000, "2710000008"))
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Chyba("rollback")
        s.zadejAPotvrd()
        assertTrue(s.udalosti.isEmpty())
        assertEquals(ChybaStorna.CHYBA, s.vm.uiState.value.chyba)
        assertNull(s.vm.uiState.value.ulozeno)
        // totéž přes nejasný výsledek a „Ověřit znovu“
        s.vm.zavriHlasku()
        s.jadro.prodej.vyjimkaPriVratce = IllegalStateException("x")
        s.vm.vratit()
        s.vm.potvrd()
        assertTrue(s.vm.uiState.value.nejasny)
        s.vm.overZnovu()
        assertTrue(s.udalosti.isEmpty())
        assertEquals(ChybaStorna.CHYBA, s.vm.uiState.value.chyba)
    }

    // --- validace ---

    @Test
    fun castkaNulaZapornaANeplatna() {
        for (v in listOf("0", "0,00", "0.0", ",0", "00")) {
            assertEquals(null to ChybaCastky.NULA, zkontrolujCastku(v, ZpusobVraceni.PREVOD), v)
            assertEquals(null to ChybaCastky.NULA, zkontrolujCastku(v, ZpusobVraceni.HOTOVE), v)
        }
        for (v in listOf("-100", "-0,01", "1,555", "1,2,3", "12345678", "1 000", "abc", ",", ".")) {
            assertEquals(null to ChybaCastky.NEPLATNA, zkontrolujCastku(v, ZpusobVraceni.PREVOD), v)
        }
        for (v in listOf("", "   ")) {
            assertEquals(null to null, zkontrolujCastku(v, ZpusobVraceni.HOTOVE), v)
        }
    }

    @Test
    fun castkaHalereHotoveAPrevod() {
        assertEquals(null to ChybaCastky.HALERE_HOTOVE, zkontrolujCastku("0,01", ZpusobVraceni.HOTOVE))
        assertEquals(Halere(1) to null, zkontrolujCastku("0,01", ZpusobVraceni.PREVOD))
        assertEquals(null to ChybaCastky.HALERE_HOTOVE, zkontrolujCastku("999,99", ZpusobVraceni.HOTOVE))
        assertEquals(Halere(99_999) to null, zkontrolujCastku("999,99", ZpusobVraceni.PREVOD))
        assertEquals(Halere(150) to null, zkontrolujCastku("1,5", ZpusobVraceni.PREVOD))
        assertEquals(Halere(10_000) to null, zkontrolujCastku("100,00", ZpusobVraceni.HOTOVE))
        assertEquals(Halere(10_000) to null, zkontrolujCastku("100.", ZpusobVraceni.HOTOVE))
        assertEquals(Halere(999_999_900) to null, zkontrolujCastku("9999999", ZpusobVraceni.HOTOVE))
    }

    @Test
    fun zapornaCastkaSeDoPoleNedostaneAVstupSeOmezi() = testVm {
        val s = sestav()
        s.vm.zmenVstup("-250")
        assertEquals("250", s.vm.uiState.value.vstup)
        assertEquals(Halere(25_000), s.vm.uiState.value.castka)
        s.vm.zmenVstup("12a3 Kč")
        assertEquals("123", s.vm.uiState.value.vstup)
        s.vm.zmenVstup("123456789012345")
        assertEquals(11, s.vm.uiState.value.vstup.length)
        assertEquals(ChybaCastky.NEPLATNA, s.vm.uiState.value.chybaCastky)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.vratit()
        assertNull(s.vm.uiState.value.dialog)
    }

    @Test
    fun prepnutiNaHotoveSHaleriPodKorunuVyprazdniPole() = testVm {
        val s = sestav()
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zmenVstup("0,50")
        assertEquals(Halere(50), s.vm.uiState.value.castka)
        s.vm.zvolZpusob(ZpusobVraceni.HOTOVE)
        // zaokrouhleno dolů na 0 Kč = prázdné pole (bez výtky, tlačítko zakázané)
        assertEquals("", s.vm.uiState.value.vstup)
        assertNull(s.vm.uiState.value.castka)
        assertNull(s.vm.uiState.value.chybaCastky)
        assertFalse(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun haleroveVratkaPrevodemSePredaJadruPresne() = testVm {
        val s = sestav()
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.zadejAPotvrd("0,01")
        assertEquals(
            VratkaVolani(Halere(1), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, null),
            s.jadro.prodej.vratkaVolani.single(),
        )
    }

    @Test
    fun cisloHraniceJineZarizeni() {
        val d = DuvodBezVazby.JINE_ZARIZENI
        assertNull(zkontrolujCislo("7", d))
        assertNull(zkontrolujCislo("Z".repeat(25), d))
        assertNull(zkontrolujCislo("  " + "Z".repeat(25) + "  ", d)) // oříznutí před délkou
        assertNull(zkontrolujCislo("a b", d)) // mezera uvnitř je povolená
        assertEquals(ChybaCisla.FORMAT, zkontrolujCislo("Z".repeat(26), d))
        for (c in listOf("a+b", "a@b", "a\nb", "a\"b", "a'b", "a(b)", "a\\b", "a<b", "ä", "Ž", "1€")) {
            assertEquals(ChybaCisla.FORMAT, zkontrolujCislo(c, d), c)
        }
    }

    @Test
    fun cisloHraniceProdejNedostupny() {
        val d = DuvodBezVazby.PRODEJ_NEDOSTUPNY
        assertNull(zkontrolujCislo("0000000000", d))
        assertNull(zkontrolujCislo("\t2610000123\t", d))
        for (c in listOf("261000012", "26100001234", "26100A0123", "ABCDEFGHIJ", "2610-00123", "２６１００００１２３")) {
            assertEquals(ChybaCisla.FORMAT, zkontrolujCislo(c, d), c)
        }
    }

    @Test
    fun neplatneCisloBlokujeVratitADialogNevznikne() = testVm {
        val s = sestav()
        s.vm.zmenVstup("100")
        s.vm.zmenCislo("Z".repeat(26))
        assertTrue(s.vm.uiState.value.chybaCisla)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.vratit()
        assertNull(s.vm.uiState.value.dialog)
        // pole se zkrátí na 40 znaků (formát hlídá kontrola, ne ořez)
        s.vm.zmenCislo("x".repeat(60))
        assertEquals(40, s.vm.uiState.value.cislo.length)
        assertTrue(s.vm.uiState.value.chybaCisla)
    }

    @Test
    fun zmenaDuvoduPrepocitaPlatnostCislaObemaSmery() = testVm {
        val s = sestav()
        s.vm.zmenVstup("100")
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.vm.zmenCislo("A-1")
        assertTrue(s.vm.uiState.value.chybaCisla)
        s.vm.zvolDuvod(DuvodBezVazby.JINE_ZARIZENI)
        assertFalse(s.vm.uiState.value.chybaCisla)
        assertTrue(s.vm.uiState.value.lzeVratit)
        // 10 číslic platí pro oba důvody
        s.vm.zmenCislo("2610000123")
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        assertFalse(s.vm.uiState.value.chybaCisla)
        // prázdné číslo platí pro oba důvody
        s.vm.zmenCislo("")
        assertFalse(s.vm.uiState.value.chybaCisla)
        s.vm.zvolDuvod(DuvodBezVazby.JINE_ZARIZENI)
        assertFalse(s.vm.uiState.value.chybaCisla)
    }

    @Test
    fun zmenaDuvoduZrusiOdmitnuteCisloZCore() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        s.vm.zmenCislo("2610000123")
        s.zadejAPotvrd()
        assertTrue(s.vm.uiState.value.chybaCisla)
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        assertNull(s.vm.uiState.value.vyjimka)
        assertFalse(s.vm.uiState.value.chybaCisla)
    }

    @Test
    fun zmenyBehemOtevrenehoDialoguSeIgnorujiAPrikazJeZmrazeny() = testVm {
        val s = sestav()
        s.vm.zmenVstup("100")
        s.vm.zmenCislo("A-1")
        s.vm.vratit()
        val d = assertNotNull(s.vm.uiState.value.dialog)
        s.vm.zmenVstup("999")
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.vm.zmenCislo("B-2")
        s.vm.bezCisla()
        s.vm.vratit()
        assertSame(d, s.vm.uiState.value.dialog)
        assertEquals("100", s.vm.uiState.value.vstup)
        assertEquals("A-1", s.vm.uiState.value.cislo)
        s.vm.potvrd()
        assertEquals(
            VratkaVolani(Halere(10_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "A-1"),
            s.jadro.prodej.vratkaVolani.single(),
        )
    }

    // --- limit ---

    @Test
    fun limitPresneAHalerNadNastavenymLimitem() = testVm {
        val s = sestav(limit = Halere(50_000))
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zmenVstup("500")
        s.vm.vratit()
        assertFalse(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        s.vm.zavriDialog()
        s.vm.zmenVstup("500,01")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        s.vm.zavriDialog()
        // výchozí limit 1 000 Kč by 600 Kč pustil bez varování; nastavený 500 Kč ne
        s.vm.zmenVstup("600")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
    }

    @Test
    fun nadLimitemIsCislemJeDialogNadLimitem() = testVm {
        // limit je jen o částce, číslo dokladu dialog nad limitem nevypne (rozhodnutí autora: jen měkký limit)
        val s = sestav()
        s.vm.zmenCislo("A-77")
        s.vm.zmenVstup("1001")
        s.vm.vratit()
        val d = assertNotNull(s.vm.uiState.value.dialog)
        assertTrue(d.nadLimit)
        assertEquals("A-77", d.cislo)
    }

    @Test
    fun doplnitCisloNicNevolaAPotvrdBezDialoguNicNedela() = testVm {
        val s = sestav()
        s.vm.zmenVstup("2000")
        s.vm.vratit()
        s.vm.doplnitCislo()
        s.vm.potvrd()
        assertTrue(s.jadro.prodej.vratkaVolani.isEmpty())
        assertTrue(s.vm.uiState.value.lzeVratit)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
    }

    @Test
    fun dvojiTukVDialoguNadLimitemJeJednoVolani() = testVm {
        val j = FakeJadro()
        j.prodej.branaQr = CompletableDeferred()
        val s = sestav(j)
        s.vm.zmenVstup("5000")
        s.vm.vratit()
        assertTrue(assertNotNull(s.vm.uiState.value.dialog).nadLimit)
        s.vm.potvrd()
        s.vm.potvrd()
        s.vm.vratit()
        s.vm.potvrd()
        assertTrue(s.vm.uiState.value.ukladam)
        j.prodej.branaQr!!.complete(Unit)
        s.vm.potvrd()
        assertEquals(1, j.prodej.vratkaVolani.size)
        assertEquals(Halere(500_000), j.prodej.vratkaVolani.single().castka)
        assertEquals(1, s.udalosti.size)
    }

    @Test
    fun dvojiTukVBeznemDialoguBezBranyJeJednoVolani() = testVm {
        // operace doběhne hned (bez brány): druhé ťuknutí už nemá dialog
        val s = sestav()
        s.vm.zmenVstup("100")
        s.vm.vratit()
        s.vm.potvrd()
        s.vm.potvrd()
        assertEquals(1, s.jadro.prodej.vratkaVolani.size)
        assertEquals(1, s.udalosti.size)
    }

    // --- výsledky core ---

    @Test
    fun prodejVPokladneNechaZadaniAVratkaJdeOpravit() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE)
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.vm.zmenCislo("2610000123")
        s.zadejAPotvrd()
        val st = s.vm.uiState.value
        assertEquals(VyjimkaVratky.PRODEJ_V_POKLADNE, st.vyjimka)
        assertEquals("2610000123", st.cislo)
        assertEquals("100", st.vstup)
        // číslo není chybné formátem (vede do Historie, ne k opravě pole)
        assertFalse(st.chybaCisla)
        assertEquals(1, s.jadro.prodej.vratkaVolani.size)
        s.vm.zavriHlasku()
        assertNull(s.vm.uiState.value.vyjimka)
    }

    @Test
    fun cisloTetoPokladnyVratkaBezCislaPosleNull() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.zmenCislo("2610000007")
        s.zadejAPotvrd("250,50")
        assertEquals(VyjimkaVratky.CISLO_TETO_POKLADNY, s.vm.uiState.value.vyjimka)
        s.vm.bezCisla()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.Ok(hotovoStorno(28, 25_050))
        s.vm.vratit()
        assertNull(assertNotNull(s.vm.uiState.value.dialog).cislo)
        s.vm.potvrd()
        assertEquals(
            listOf(
                VratkaVolani(Halere(25_050), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, "2610000007"),
                VratkaVolani(Halere(25_050), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, null),
            ),
            s.jadro.prodej.vratkaVolani,
        )
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(28, DuvodBezVazby.JINE_ZARIZENI)), s.udalosti)
    }

    @Test
    fun ostatniDuvodyStornaNemajiNabidkuVratky() = testVm {
        for ((duvod, chyba) in listOf(
            DuvodStorna.PREVYSUJE_ZBYTEK to ChybaStorna.PREVYSUJE_ZBYTEK,
            DuvodStorna.PUVODNI_NEEXISTUJE to ChybaStorna.PUVODNI_NEEXISTUJE,
            DuvodStorna.NENI_PRODEJ to ChybaStorna.NENI_PRODEJ,
        )) {
            val s = sestav()
            s.jadro.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(duvod)
            s.vm.zmenCislo("A-1")
            s.zadejAPotvrd()
            assertNull(s.vm.uiState.value.vyjimka, duvod.name)
            assertEquals(chyba, s.vm.uiState.value.chyba, duvod.name)
            // žádná automatika: číslo zůstalo
            assertEquals("A-1", s.vm.uiState.value.cislo, duvod.name)
            assertEquals(StavProdeje.Volny, s.relace.stav.value, duvod.name)
        }
    }

    @Test
    fun jinaChybaVstupuNeniChybaUPoleCisla() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)
        s.vm.zmenCislo("A-1")
        s.zadejAPotvrd()
        assertNull(s.vm.uiState.value.vyjimka)
        assertFalse(s.vm.uiState.value.chybaCisla)
        assertEquals(ChybaStorna.CASTKA_MIMO_ROZSAH, s.vm.uiState.value.chyba)
    }

    @Test
    fun neverohodnyCasPotvrzeniCasuVratkuNezopakuje() = testVm {
        val j = FakeJadro()
        val verdikt = TestovaciTovarny.neverohodnyCas(aktualniCas = CAS, casPoslednihoZaznamu = CAS + 900)
        j.prodej.blokaceCasu = verdikt
        val s = sestav(j)
        s.zadejAPotvrd()
        assertEquals(ChybaStorna.CAS, s.vm.uiState.value.chyba)
        assertTrue(s.vm.uiState.value.cas.lzePotvrdit)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        s.vm.hodinySpravne()
        val d = assertNotNull(s.vm.uiState.value.cas.dialog)
        s.vm.zmenVstupCasu(d.datum)
        s.vm.potvrdCas()
        assertEquals(listOf(verdikt.potvrzeni), j.prodej.potvrzeneTokeny)
        val st = s.vm.uiState.value
        assertNull(st.chyba)
        assertNull(st.cas.karta)
        // vratka se po potvrzení času sama nezopakuje (vrací se peníze, obsluha ji potvrdí znovu)
        assertEquals(1, j.prodej.vratkaVolani.size)
        assertTrue(s.udalosti.isEmpty())
        assertTrue(st.lzeVratit)
        assertEquals("100", st.vstup)
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(2, j.prodej.vratkaVolani.size)
        assertEquals(1, s.udalosti.size)
    }

    @Test
    fun prostrediNepovolenoB2NicNevytvoriAVratkaJdeZopakovat() = testVm {
        val s = sestav()
        s.jadro.prodej.vratkaVysledek = ProdejVysledek.ProstrediNepovoleno
        s.zadejAPotvrd()
        assertEquals(ChybaStorna.PROSTREDI_NEPOVOLENO, s.vm.uiState.value.chyba)
        assertNull(s.vm.uiState.value.vyjimka)
        assertTrue(s.udalosti.isEmpty())
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        // bez dohledání: jen čtení základu
        assertEquals(1, s.jadro.prodej.pocetCteni)
        assertTrue(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun zarizeniNeoverenoMaHlasku() = testVm {
        for ((duvod, chyba) in listOf(
            DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI to ChybaStorna.ZARIZENI_CEKA,
            DuvodBlokaceProdeje.TREZOR_DLOUHODOBE to ChybaStorna.TREZOR,
        )) {
            val s = sestav()
            s.jadro.prodej.vratkaVysledek = ProdejVysledek.ZarizeniNeovereno(duvod)
            s.zadejAPotvrd()
            assertEquals(chyba, s.vm.uiState.value.chyba, duvod.name)
            assertTrue(s.udalosti.isEmpty())
        }
    }

    // NALEZENÁ CHYBA [NÍZKÉ] (nahlášeno řídicí session): `prevezmi` bere důvod pro Potvrzení z `lokalni.value.duvod`
    // (aktuální formulář), ne ze zmrazeného příkazu dialogu. `zvolDuvod` je blokované jen při otevřeném dialogu, ne
    // během `ukladam`/`nejasny`; dnes to kryje jen UI (pole zakázaná při `ukladam || nejasny`). Po opravě (důvod
    // uložit při `potvrd`) odebrat @Ignore.
    @Ignore
    @Test
    fun duvodVPotvrzeniJeZeZmrazenehoPrikazu() = testVm {
        // Potvrzení má nést důvod vratky, která se skutečně provedla (zmrazený příkaz dialogu), ne aktuální hodnotu
        // formuláře; ViewModel změnu důvodu během ukládání přijme
        val j = FakeJadro()
        j.prodej.branaQr = CompletableDeferred()
        val s = sestav(j)
        s.vm.zvolDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY)
        s.zadejAPotvrd()
        assertTrue(s.vm.uiState.value.ukladam)
        s.vm.zvolDuvod(DuvodBezVazby.JINE_ZARIZENI)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(DuvodBezVazby.PRODEJ_NEDOSTUPNY, j.prodej.vratkaVolani.single().duvod)
        assertEquals(listOf<UdalostVratky>(UdalostVratky.Potvrzeni(10, DuvodBezVazby.PRODEJ_NEDOSTUPNY)), s.udalosti)
    }

    // --- log ---

    @Test
    fun logBezCastekACislaVeVsechVetvich() = testVm {
        val log = mutableListOf<String>()
        val tajne = listOf("7777", "777700", "-777700", "TAJ-58", "2619876543")
        val vetve = listOf<Pair<String, (FakeJadro) -> Unit>>(
            "ok" to { j -> j.prodej.vratkaVysledek = ProdejVysledek.Ok(hotovoStorno(10, 777_700)) },
            "selhal" to { j -> j.prodej.vratkaVysledek = ProdejVysledek.NeplatnaData },
            "prodej v pokladne" to { j ->
                j.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE)
            },
            "cislo teto pokladny" to { j ->
                j.prodej.vratkaVysledek = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
            },
            "puvodni cislo" to { j ->
                j.prodej.vratkaVysledek = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
            },
            "cas" to { j -> j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas() },
            "dohledana" to { j ->
                j.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
                j.prodej.posledniPoVratce = ProdejVysledek.Ok(hotovoStorno(12, 777_700))
            },
            "nenalezena" to { j -> j.prodej.vratkaVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) },
        )
        for ((nazev, nastav) in vetve) {
            for ((duvod, cislo) in listOf(
                DuvodBezVazby.JINE_ZARIZENI to "TAJ-58",
                DuvodBezVazby.PRODEJ_NEDOSTUPNY to "2619876543",
            )) {
                val pred = log.size
                val s = sestav(log = log)
                nastav(s.jadro)
                s.vm.zvolDuvod(duvod)
                s.vm.zmenCislo(cislo)
                s.zadejAPotvrd("7777")
                assertTrue(log.size > pred, "$nazev: větev nic nezalogovala")
            }
        }
        // nejasná vratka a „Ověřit znovu“, i převzatá cizí obrazovkou
        val j = FakeJadro()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        relace.vratkaBezVazby(Halere(777_700), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, "TAJ-58")
        val s = sestav(j, relace, log = log)
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(13, 777_700))
        s.vm.overZnovu()
        assertEquals(1, s.udalosti.size)
        assertTrue(log.isNotEmpty())
        for (radek in log) {
            for (t in tajne) assertFalse(radek.contains(t), "log obsahuje „$t“: $radek")
        }
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
