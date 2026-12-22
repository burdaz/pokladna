package cz.ok3nko.pokladna.storno

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.historie.ChybaHistorie
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ParametryQr
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.hotovoStorno
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniUiState
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.storno_err_storage_full
import cz.ok3nko.pokladna.resources.storno_err_storage_full_transfer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Storno z Detailu (U4, docs/36 kap. 4.2, 7). */
class StornoViewModelTest {
    private class S(
        val vm: StornoViewModel,
        val jadro: FakeJadro,
        val relace: ProdejRelace,
        val udalosti: MutableList<UdalostStorna>,
        val log: MutableList<String>,
    )

    private fun TestScope.sestav(
        j: FakeJadro = FakeJadro(),
        id: Long = 5,
        relace: ProdejRelace = ProdejRelace(FakeZdroj(j), backgroundScope),
    ): S {
        val log = mutableListOf<String>()
        val vm = StornoViewModel(
            trzbaId = id,
            zdroj = FakeZdroj(j),
            relace = relace,
            sestaveni = SestaveniInfo(overeneProTest(true)),
            logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test"),
        )
        val udalosti = mutableListOf<UdalostStorna>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        return S(vm, j, relace, udalosti, log)
    }

    /** Prodej 100 Kč hotově, potvrzený FS; `zbytek` v haléřích. */
    private fun FakeJadro.prodejHotove(id: Long = 5, celkem: Long = 10_000, zbytek: Long = celkem): FakeJadro {
        historie.detaily[id] = detail(radek(id, celkem = celkem), StavEetTrzby.Potvrzena("POK", 1, emptyList()))
            .copy(zbytekKStornu = Halere(zbytek))
        return this
    }

    /** QR platba (bezhotovostně) na 24,50 Kč. */
    private fun FakeJadro.prodejQr(id: Long = 5, celkem: Long = 2_450): FakeJadro {
        val r = radek(id, celkem = celkem).copy(
            hotove = Halere(0),
            bezhotovostne = Halere(celkem),
            zpusob = ZpusobPlatby.BEZHOTOVOSTNE,
        )
        historie.detaily[id] = detail(r, StavEetTrzby.Potvrzena("POK", 1, emptyList()))
            .copy(zbytekKStornu = Halere(celkem))
        return this
    }

    private fun kombinovana(
        id: Long = 5,
        hotove: Long = 10_000,
        qr: Long = 15_000,
        storna: List<DetailTrzby> = emptyList(),
    ): DetailTrzby {
        val r = radek(id, celkem = hotove + qr).copy(
            hotove = Halere(hotove),
            bezhotovostne = Halere(qr),
            zpusob = ZpusobPlatby.KOMBINOVANA,
        )
        // storno v `core` má `castka_hotove` a `castka_qr` záporné (CHECK `typ = STORNO`)
        val vracenoHotove = -storna.sumOf { it.radek.hotove.hodnota }
        val vracenoQr = -storna.sumOf { it.radek.bezhotovostne.hodnota }
        return detail(r, StavEetTrzby.Potvrzena("POK", 1, emptyList()))
            .copy(
                zbytekKStornu = Halere(hotove + qr - vracenoHotove - vracenoQr),
                storna = storna.map { it.radek },
            )
    }

    // --- načtení a výchozí hodnoty ---

    @Test
    fun hotovostniProdejVychoziJeHotoveCelyZbytek() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        val st = s.vm.uiState.value
        assertEquals("100", st.vstup)
        assertEquals(ZpusobVraceni.HOTOVE, st.zpusob)
        assertEquals(Halere(10_000), st.zadani.castka)
        assertTrue(st.lzeVratit)
        assertFalse(st.odmitnuta)
    }

    @Test
    fun qrProdejVychoziJePrevodSHaleri() = testVm {
        val s = sestav(FakeJadro().prodejQr())
        val st = s.vm.uiState.value
        assertEquals(ZpusobVraceni.PREVOD, st.zpusob)
        assertEquals("24,50", st.vstup)
        assertEquals(Halere(2_450), st.zadani.castka)
    }

    @Test
    fun halerovaHranice_qr2450StornoHotoveJeOdmitnutoVedeNaPrevod() = testVm {
        val s = sestav(FakeJadro().prodejQr())
        // přepnutí na hotově: výchozí jen celé Kč (24), ne 24,50
        s.vm.zvolZpusob(ZpusobVraceni.HOTOVE)
        assertEquals("24", s.vm.uiState.value.vstup)
        // obsluha přesto zadá 24,50 hotově: UI odmítne, tlačítko je zakázané a dialog se neotevře
        s.vm.zmenVstup("24,50")
        var st = s.vm.uiState.value
        assertEquals(ChybaZadani.HALERE_HOTOVE, st.zadani.chyba)
        assertNull(st.zadani.castka)
        assertFalse(st.lzeVratit)
        s.vm.vratit()
        assertNull(s.vm.uiState.value.dialog)
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
        // převodem to jde i s haléři
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        st = s.vm.uiState.value
        assertEquals("24,50", st.vstup)
        assertTrue(st.lzeVratit)
    }

    @Test
    fun castkaNadZbytekANulaAPrazdnaJsouOdmitnuty() = testVm {
        val s = sestav(FakeJadro().prodejHotove(zbytek = 5_000))
        s.vm.zmenVstup("51")
        assertEquals(ChybaZadani.PREVYSUJE, s.vm.uiState.value.zadani.chyba)
        s.vm.zmenVstup("0")
        assertEquals(ChybaZadani.NULA, s.vm.uiState.value.zadani.chyba)
        s.vm.zmenVstup("abc1")
        assertEquals("1", s.vm.uiState.value.vstup)
        s.vm.zmenVstup("1,2,3")
        assertEquals(ChybaZadani.NEPLATNA, s.vm.uiState.value.zadani.chyba)
        s.vm.zmenVstup("")
        assertNull(s.vm.uiState.value.zadani.chyba)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.vm.zmenVstup("50")
        assertTrue(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun castecneStornoAHotoveJenCeleKc() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.vm.zmenVstup("30")
        s.vm.vratit()
        assertEquals(DialogStorna(Halere(3_000), ZpusobVraceni.HOTOVE), s.vm.uiState.value.dialog)
        s.vm.potvrd()
        assertEquals(Triple(TrzbaId(5), Halere(3_000), ZpusobVraceni.HOTOVE), s.jadro.prodej.stornoVolani.single())
    }

    @Test
    fun uzCelePlneVracenoNebyloStorno() = testVm {
        val s = sestav(FakeJadro().prodejHotove(zbytek = 0))
        assertEquals(Stornovatelnost.PLNE_VRACENO, s.vm.uiState.value.stornovatelnost)
        assertFalse(s.vm.uiState.value.lzeVratit)
    }

    @Test
    fun stornoNeniStornovatelne() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5, typ = TypTrzby.STORNO), StavEetTrzby.Potvrzena("P", 1, emptyList()))
        assertEquals(Stornovatelnost.NENI_PRODEJ, sestav(j).vm.uiState.value.stornovatelnost)
    }

    @Test
    fun odmitnutaTrzbaMaVarovaniAStornoJdeSPresto() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = detail(radek(5, stav = StavEet.ODMITNUTA), StavEetTrzby.Odmitnuta(7, null, Lhuta.OK))
        val s = sestav(j)
        assertTrue(s.vm.uiState.value.odmitnuta)
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun chybaNacteniDetailu() = testVm {
        val j = FakeJadro()
        j.historie.vynucenyDetail = HistorieVysledek.Chyba("X")
        val st = sestav(j).vm.uiState.value
        assertEquals(ChybaHistorie.CHYBA, st.chybaNacteni)
        assertFalse(st.lzeVratit)
    }

    // --- kombinovaná platba = dvě storna ---

    @Test
    fun kombinovanaPlatbaJsouDveStorna() = testVm {
        val j = FakeJadro()
        j.historie.detaily[5] = kombinovana()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        val prvni = sestav(j, relace = relace)
        // 1. krok: hotová část 100 Kč; UI vysvětlí, co zbývá po částech
        assertEquals(ZpusobVraceni.HOTOVE, prvni.vm.uiState.value.zpusob)
        assertEquals("100", prvni.vm.uiState.value.vstup)
        assertEquals(KombinovaneStorno(Halere(10_000), Halere(15_000)), prvni.vm.uiState.value.kombinovana)
        prvni.vm.vratit()
        prvni.vm.potvrd()
        assertIs<StavProdeje.Hotovo>(relace.stav.value)
        relace.novy()
        // 2. krok po prvním stornu: zbývá QR část, výchozí způsob převod
        val stornoHotove = radek(9, celkem = 10_000, typ = TypTrzby.STORNO).copy(hotove = Halere(-10_000))
        j.historie.detaily[5] = kombinovana(storna = listOf(detail(stornoHotove)))
        val druhy = sestav(j, relace = relace)
        assertEquals(ZpusobVraceni.PREVOD, druhy.vm.uiState.value.zpusob)
        assertEquals("150", druhy.vm.uiState.value.vstup)
        druhy.vm.vratit()
        druhy.vm.potvrd()
        assertEquals(
            listOf(
                Triple(TrzbaId(5), Halere(10_000), ZpusobVraceni.HOTOVE),
                Triple(TrzbaId(5), Halere(15_000), ZpusobVraceni.PREVOD),
            ),
            j.prodej.stornoVolani,
        )
    }

    // --- potvrzení a dvojí ťuk ---

    @Test
    fun vratitNejdrivOtevreDialogAZadneVolaniNeprobehne() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.vm.vratit()
        assertNotNull(s.vm.uiState.value.dialog)
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
        s.vm.zavriDialog()
        assertNull(s.vm.uiState.value.dialog)
        assertTrue(s.jadro.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun dvojiTukPotvrditJeJednoVolani() = testVm {
        val j = FakeJadro().prodejHotove()
        j.prodej.branaQr = CompletableDeferred()
        val s = sestav(j)
        s.vm.vratit()
        s.vm.potvrd()
        s.vm.potvrd()
        assertTrue(s.vm.uiState.value.ukladam)
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(1, j.prodej.stornoVolani.size)
        // bez nového dialogu žádné další volání
        s.vm.potvrd()
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun potvrzenyDialogJeZmrazenyPrikaz() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.vm.zmenVstup("40")
        s.vm.vratit()
        // změna pole po otevření dialogu nic nemění
        s.vm.zmenVstup("90")
        s.vm.potvrd()
        assertEquals(Halere(4_000), s.jadro.prodej.stornoVolani.single().second)
    }

    // --- výsledky ---

    @Test
    fun uspechPosleUdalostPotvrzeniSIdNovehoAPuvodniho() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(77, 10_000))
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(77, 5)), s.udalosti)
        assertTrue(s.log.any { it.contains("storno ok") })
    }

    @Test
    fun logObsahujeJenIdAVysledekBezCastek() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(77, 12_345))
        s.vm.zmenVstup("123")
        s.vm.vratit()
        s.vm.potvrd()
        s.jadro.prodej.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        s.relace.novy()
        s.vm.zmenVstup("5")
        s.vm.vratit()
        s.vm.potvrd()
        assertTrue(s.log.isNotEmpty())
        assertTrue(s.log.none { it.contains("12345") || it.contains("123") || it.contains("10000") })
    }

    @Test
    fun vsechnyDuvodyStornoNelzeMajiHlasku() = testVm {
        val ocekavano = mapOf(
            DuvodStorna.PUVODNI_NEEXISTUJE to ChybaStorna.PUVODNI_NEEXISTUJE,
            DuvodStorna.NENI_PRODEJ to ChybaStorna.NENI_PRODEJ,
            DuvodStorna.PREVYSUJE_ZBYTEK to ChybaStorna.PREVYSUJE_ZBYTEK,
            // důvody vratky bez vazby: storno podle id je nikdy nevrací
            DuvodStorna.PRODEJ_V_POKLADNE to ChybaStorna.CHYBA_PROGRAMU,
            DuvodStorna.CISLO_TETO_POKLADNY to ChybaStorna.CHYBA_PROGRAMU,
        )
        for ((duvod, chyba) in ocekavano) {
            val s = sestav(FakeJadro().prodejHotove())
            s.jadro.prodej.stornoVysledek = ProdejVysledek.StornoNelze(duvod)
            s.vm.vratit()
            s.vm.potvrd()
            assertEquals(chyba, s.vm.uiState.value.chyba)
            assertTrue(s.udalosti.isEmpty())
            // stav relace se uvolnil: lze to zkusit znovu
            assertEquals(StavProdeje.Volny, s.relace.stav.value)
        }
        assertEquals(DuvodStorna.entries.size, ocekavano.size)
    }

    @Test
    fun neplatnyVstupMaHlaskuProKazdyDuvod() = testVm {
        val ocekavano = listOf(
            ChybaVstupu.CastkaMimoRozsah to ChybaStorna.CASTKA_MIMO_ROZSAH,
            ChybaVstupu.Doplnek to ChybaStorna.DOPLNEK,
            ChybaVstupu.SoucetPolozek to ChybaStorna.SOUCET_POLOZEK,
            ChybaVstupu.PrilisPolozek to ChybaStorna.NEPLATNY_VSTUP,
            ChybaVstupu.Polozka(0) to ChybaStorna.NEPLATNY_VSTUP,
        )
        for ((vstup, chyba) in ocekavano) {
            val s = sestav(FakeJadro().prodejHotove())
            s.jadro.prodej.stornoVysledek = ProdejVysledek.NeplatnyVstup(vstup)
            s.vm.vratit()
            s.vm.potvrd()
            assertEquals(chyba, s.vm.uiState.value.chyba)
        }
    }

    @Test
    fun neplatnaDataJeZkontrolujteUdajePokladny() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.NeplatnaData
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(ChybaStorna.NEPLATNA_DATA, s.vm.uiState.value.chyba)
    }

    @Test
    fun ostatniVysledkyMajiVlastniHlasku() = testVm {
        val ocekavano = listOf(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI) to ChybaStorna.ZARIZENI_CEKA,
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA) to ChybaStorna.TREZOR,
            ProdejVysledek.RestartRady to ChybaStorna.RESTART_RADY,
            ProdejVysledek.RadaVycerpana to ChybaStorna.RADA_VYCERPANA,
            ProdejVysledek.Nenakonfigurovano to ChybaStorna.NENAKONFIGUROVANO,
            ProdejVysledek.JenOvereni to ChybaStorna.JEN_OVERENI,
            ProdejVysledek.ProstrediNepovoleno to ChybaStorna.PROSTREDI_NEPOVOLENO,
            ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) to ChybaStorna.DB_NEDOSTUPNA,
            ProdejVysledek.Chyba("X") to ChybaStorna.CHYBA,
            ProdejVysledek.Chyba("X", plneUloziste = true) to ChybaStorna.PLNE_ULOZISTE,
        )
        for ((v, chyba) in ocekavano) {
            val s = sestav(FakeJadro().prodejHotove())
            s.jadro.prodej.stornoVysledek = v
            s.vm.vratit()
            s.vm.potvrd()
            assertEquals(chyba, s.vm.uiState.value.chyba, v.toString())
        }
    }

    /** Převod se posílá před potvrzením: text varuje před druhým odesláním; hotovost a převzaté storno viz KDoc. */
    @Test
    fun plneUlozisteUPrevoduVarujePredDruhymOdeslanim() = testVm {
        val j = FakeJadro().prodejHotove()
        val s = sestav(j)
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Chyba("X", plneUloziste = true)
        s.vm.zvolZpusob(ZpusobVraceni.PREVOD)
        s.vm.vratit()
        j.prodej.branaQr = CompletableDeferred()
        s.vm.potvrd()
        s.vm.zvolZpusob(ZpusobVraceni.HOTOVE) // rozhoduje potvrzený způsob, ne formulář
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(ChybaStorna.PLNE_ULOZISTE_PREVOD, s.vm.uiState.value.chyba)
        assertEquals(Res.string.storno_err_storage_full_transfer, textChyby(ChybaStorna.PLNE_ULOZISTE_PREVOD))
        assertEquals(Res.string.storno_err_storage_full, textChyby(ChybaStorna.PLNE_ULOZISTE))
        assertEquals(ChybaStorna.PLNE_ULOZISTE_PREVOD, ChybaStorna.PLNE_ULOZISTE.proZpusob(null))
        assertEquals(ChybaStorna.CHYBA, ChybaStorna.CHYBA.proZpusob(ZpusobVraceni.PREVOD))
    }

    @Test
    fun prostrediNepovolenoB2NevytvoriTrzbuAUvolniStav() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.ProstrediNepovoleno
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(ChybaStorna.PROSTREDI_NEPOVOLENO, s.vm.uiState.value.chyba)
        assertEquals(StavProdeje.Volny, s.relace.stav.value)
        assertTrue(s.udalosti.isEmpty())
    }

    @Test
    fun neverohodnyCasUkazeKartuCasuAStornoSeNezopakuje() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.blokaceCasu = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_CASEM_FS, null)
        s.vm.vratit()
        s.vm.potvrd()
        val st = s.vm.uiState.value
        assertEquals(ChybaStorna.CAS, st.chyba)
        assertNotNull(st.cas.karta)
        assertEquals(1, s.jadro.prodej.stornoVolani.size)
        // hodiny opraveny: karta zmizí a s ní i hláška; storno se samo neopakuje
        s.jadro.prodej.blokaceCasu = null
        s.vm.zavriHlasku()
        assertEquals(1, s.jadro.prodej.stornoVolani.size)
    }

    // --- Chyba / DbNedostupna → dohledání, Nejasny ---

    @Test
    fun poChybeSeStornoDohledaAJdeNaPotvrzeni() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        s.jadro.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(88, 10_000))
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(88, 5)), s.udalosti)
        assertNull(s.vm.uiState.value.chyba)
    }

    @Test
    fun nejasnyVysledekNabidneOverZnovuAPoOvereniJdeNaPotvrzeni() = testVm {
        val s = sestav(FakeJadro().prodejHotove())
        s.jadro.prodej.vyjimkaPriStornu = IllegalStateException("x")
        s.vm.vratit()
        s.vm.potvrd()
        assertTrue(s.vm.uiState.value.nejasny)
        assertFalse(s.vm.uiState.value.lzeVratit)
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(90, 10_000))
        s.vm.overZnovu()
        assertFalse(s.vm.uiState.value.nejasny)
        assertEquals(listOf<UdalostStorna>(UdalostStorna.Potvrzeni(90, 5)), s.udalosti)
    }

    // --- automat operací ---

    @Test
    fun jinaOperaceBeziStornoSeNeprovedeAHlasiObsazeno() = testVm {
        val j = FakeJadro().prodejHotove()
        j.prodej.branaQr = CompletableDeferred()
        val s = sestav(j)
        // rezervace QR právě běží pod Mutex
        launch { s.relace.rezervujQr(listOf(polozka()), Halere(10_000), ParametryQr(null, null, true)) }
        assertEquals(StavProdeje.Probiha(TypOperace.QR_REZERVACE), s.relace.stav.value)
        s.vm.vratit()
        s.vm.potvrd()
        assertEquals(ChybaStorna.OBSAZENO, s.vm.uiState.value.chyba)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        j.prodej.branaQr!!.complete(Unit)
    }

    @Test
    fun cizieStornoNeNaviguje() = testVm {
        // Hotovo STORNO, které tato obrazovka nespustila, ji nepřesměruje
        val j = FakeJadro().prodejHotove()
        val relace = ProdejRelace(FakeZdroj(j), backgroundScope)
        relace.storno(TrzbaId(7), Halere(1_000), ZpusobVraceni.HOTOVE)
        val s = sestav(j, relace = relace)
        assertTrue(s.udalosti.isEmpty())
    }

    // --- čisté funkce ---

    @Test
    fun parsujKcAFormatVstup() {
        assertEquals(Halere(15_000), parsujKc("150"))
        assertEquals(Halere(2_450), parsujKc("24,50"))
        assertEquals(Halere(2_450), parsujKc("24.5"))
        assertEquals(Halere(50), parsujKc(",5"))
        assertNull(parsujKc("1,234"))
        assertNull(parsujKc("a"))
        assertNull(parsujKc("1.2.3"))
        assertNull(parsujKc("12345678"))
        assertEquals("24,50", formatVstup(Halere(2_450)))
        assertEquals("100", formatVstup(Halere(10_000)))
        assertEquals("", formatVstup(Halere(0)))
    }

    @Test
    fun potvrzeniRozeznaStornoAProdej() {
        assertTrue(PotvrzeniUiState(trzba = hotovoStorno()).storno)
        assertFalse(PotvrzeniUiState(trzba = hotova()).storno)
        assertFalse(PotvrzeniUiState().storno)
    }

    @Test
    fun naChybuStornaJeVycerpavajici() {
        assertEquals(ChybaStorna.CHYBA_PROGRAMU, ProdejVysledek.RezervaceNeplatna.naChybuStorna())
        assertEquals(ChybaStorna.CHYBA_PROGRAMU, ProdejVysledek.NesouladCastky.naChybuStorna())
        val cas = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.OVERIT_DATUM, null)
        assertEquals(ChybaStorna.CAS, cas.naChybuStorna())
    }
}
