package cz.ok3nko.pokladna.qr

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.qrRezervace
import cz.ok3nko.pokladna.jadro.testQr
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.error_paid_before_restart
import cz.ok3nko.pokladna.resources.qr_cancel_failed
import cz.ok3nko.pokladna.resources.qr_cancel_failed_storage_full
import cz.ok3nko.pokladna.resources.qr_msg_title
import cz.ok3nko.pokladna.resources.qr_res_storage_full
import cz.ok3nko.pokladna.resources.qr_res_title
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrPlatbaViewModelTest {
    private class S(
        val vm: QrPlatbaViewModel,
        val relace: ProdejRelace,
        val jadro: FakeJadro,
        val udalosti: MutableList<UdalostQr>,
    )

    private fun TestScope.sestav(j: FakeJadro = FakeJadro(), otevrena: Boolean = true, ladici: Boolean = true): S {
        if (otevrena) j.prodej.rezervace = qrRezervace()
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = QrPlatbaViewModel("2710000002", zdroj, relace, SestaveniInfo(overeneProTest(ladici)))
        val udalosti = mutableListOf<UdalostQr>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        return S(vm, relace, j, udalosti)
    }

    @Test
    fun nactePripravenyQrSCastkouVsAUctem() = testVm {
        val s = sestav()
        val st = s.vm.uiState.value
        assertFalse(st.nacitam)
        val qr = assertNotNull(st.qr)
        assertEquals("2710000002", qr.vs)
        assertEquals("19-2000145399/0800", qr.ucet)
        assertTrue(st.lzeJednat)
        assertTrue(st.test)
    }

    /** V PRODUKCI se na QR obrazovce neukazuje pruh „TESTOVACÍ PROSTŘEDÍ – NEPLAŤTE“ (v playgroundu ano). */
    @Test
    fun vProdukciBezPruhuTestovacihoProstredi() = testVm {
        val s = sestav(ladici = false)
        val st = s.vm.uiState.value
        assertNotNull(st.qr)
        assertTrue(st.lzeJednat)
        assertFalse(st.test)
    }

    @Test
    fun rezervaceUzNeniOtevrenaJeChyba() = testVm {
        val s = sestav(otevrena = false)
        assertEquals(ChybaQr.NENI_OTEVRENA, s.vm.uiState.value.chyba)
        assertNull(s.vm.uiState.value.qr)
    }

    @Test
    fun bezUctuJeChybaSOdkazem() = testVm {
        val j = FakeJadro()
        j.prodej.sestav = ProdejVysledek.Ok(VysledekQrPlatby.UcetNenastaven)
        val s = sestav(j)
        assertEquals(ChybaQr.UCET_NENASTAVEN, s.vm.uiState.value.chyba)
        // Zrušit zůstává dostupné (rezervace existuje), Zaplaceno ne
        assertFalse(s.vm.uiState.value.lzeJednat)
        assertNotNull(s.vm.uiState.value.rezervace)
    }

    @Test
    fun zpetUkazeDialogANezahodiRezervaci() = testVm {
        val s = sestav()
        s.vm.zpet()
        assertEquals(DialogQr.ZPET, s.vm.uiState.value.dialog)
        assertEquals(0, s.jadro.prodej.zrusena.size)
        s.vm.zavriDialog() // Zůstat
        assertNull(s.vm.uiState.value.dialog)
        assertNotNull(s.jadro.prodej.rezervace)
    }

    @Test
    fun zaplacenoVyzadujePotvrzeniAPakOtevrePotvrzeni() = testVm {
        val s = sestav()
        s.vm.zaplaceno()
        assertEquals(DialogQr.ZAPLACENO, s.vm.uiState.value.dialog)
        assertEquals(0, s.jadro.prodej.pocetZaplaceno)
        s.vm.potvrdZaplaceno()
        assertEquals(1, s.jadro.prodej.pocetZaplaceno)
        assertEquals(listOf(Triple("2710000002", Halere(10_000), Halere(0))), s.jadro.prodej.zaplacenoVolani)
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(5)), s.udalosti)
        val h = assertIs<StavProdeje.Hotovo>(s.relace.stav.value)
        assertEquals(TypOperace.QR_ZAPLACENO, h.typ)
    }

    @Test
    fun zrusitVraciDoProdejeAZrusiRezervaci() = testVm {
        val s = sestav()
        s.vm.zeptejSeNaZruseni()
        assertEquals(DialogQr.ZRUSIT, s.vm.uiState.value.dialog)
        s.vm.zrus()
        assertEquals(listOf("2710000002"), s.jadro.prodej.zrusena)
        assertEquals(listOf<UdalostQr>(UdalostQr.ZpetDoProdeje), s.udalosti)
    }

    @Test
    fun neverohodnyCasHlasiPozdniEvidenciARezervaceZustava() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_CASEM_FS, null)
        s.vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, s.vm.uiState.value.hlaska)
        assertNotNull(s.jadro.prodej.rezervace)
        assertFalse(s.vm.uiState.value.zrusitSkryto)
        assertTrue(s.udalosti.isEmpty())
        // po zavření hlášky lze Zaplaceno zopakovat
        s.vm.zavriHlasku()
        s.jadro.prodej.zaplaceno = ProdejVysledek.Ok(hotova(5, "2710000002"))
        s.vm.potvrdZaplaceno()
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(5)), s.udalosti)
    }

    @Test
    fun restartRadySkryjeZrusit() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.vm.potvrdZaplaceno()
        val st = s.vm.uiState.value
        assertEquals(HlaskaZaplaceno.RESTART_RADY, st.hlaska)
        assertTrue(st.zrusitSkryto)
    }

    @Test
    fun zaplacenoPredRestartemPriZruseniSkryjeZrusitANabidneZaplaceno() = testVm {
        val s = sestav()
        s.jadro.prodej.zrus = ProdejVysledek.ZaplacenoPredRestartem
        s.vm.zeptejSeNaZruseni()
        s.vm.zrus()
        val st = s.vm.uiState.value
        assertEquals(HlaskaZaplaceno.ZAPLACENO_PRED_RESTARTEM, st.hlaska)
        assertTrue(st.zrusitSkryto)
        assertTrue(s.udalosti.isEmpty())
        assertNotNull(s.jadro.prodej.rezervace) // rezervace zůstala, Zaplaceno zůstává dostupné
    }

    @Test
    fun prostrediNepovolenoMaVlastniHlasku() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.ProstrediNepovoleno
        s.vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.PROSTREDI_NEPOVOLENO, s.vm.uiState.value.hlaska)
        assertFalse(s.vm.uiState.value.zrusitSkryto)
    }

    @Test
    fun ostatniVysledkyMajiSvouHlasku() = testVm {
        val ocekavane = listOf(
            ProdejVysledek.UzVyrizeno("2710000009") to HlaskaZaplaceno.UZ_VYRIZENO,
            ProdejVysledek.NesouladCastky to HlaskaZaplaceno.NESOULAD_CASTKY,
            ProdejVysledek.RezervaceNeplatna to HlaskaZaplaceno.REZERVACE_NEPLATNA,
            ProdejVysledek.JenOvereni to HlaskaZaplaceno.JEN_OVERENI,
            ProdejVysledek.Nenakonfigurovano to HlaskaZaplaceno.NENAKONFIGUROVANO,
            ProdejVysledek.NeplatnaData to HlaskaZaplaceno.NELZE_DOKONCIT,
        )
        for ((vysledek, hlaska) in ocekavane) {
            val s = sestav()
            s.jadro.prodej.zaplaceno = vysledek
            s.vm.potvrdZaplaceno()
            assertEquals(hlaska, s.vm.uiState.value.hlaska)
        }
    }

    @Test
    fun dbNedostupnaPoZaplacenoBezNoveTrzbyJeHlaska() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        s.vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.DB_NEDOSTUPNA, s.vm.uiState.value.hlaska)
        assertNotNull(s.jadro.prodej.rezervace)
    }

    /** Plné úložiště: hláška o místě, rezervace zůstane a „Zaplaceno“ jde zopakovat; ověření tržby běží dál. */
    @Test
    fun plneUlozistePriZaplacenoNechaRezervaciAJdeZopakovat() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.Chyba("x", plneUloziste = true)
        s.vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.PLNE_ULOZISTE, s.vm.uiState.value.hlaska)
        assertEquals(Res.string.qr_res_storage_full, textHlasky(HlaskaZaplaceno.PLNE_ULOZISTE, zkusebni = false))
        assertEquals(Res.string.qr_res_title, titulekHlasky(s.vm.uiState.value.hlaskaZruseni))
        assertNotNull(s.jadro.prodej.rezervace)
        assertTrue(s.vm.uiState.value.lzeJednat)
        // tržba přesto vznikla → Potvrzení, ne hláška
        s.jadro.prodej.posledniPoZaplaceno = ProdejVysledek.Ok(hotova(8, "2710000002"))
        s.vm.potvrdZaplaceno()
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(8)), s.udalosti)
    }

    /** Posun ke kartě (`QrObsah`) řídí `maVysledek`: platí pro hlášku i nejasný výsledek a zavřením hlášky končí. */
    @Test
    fun kartaSVysledkemVyvolaPosun() = testVm {
        val s = sestav()
        assertFalse(s.vm.uiState.value.maVysledek)
        s.jadro.prodej.zaplaceno = ProdejVysledek.Chyba("x", plneUloziste = true)
        s.vm.potvrdZaplaceno()
        assertTrue(s.vm.uiState.value.maVysledek)
        assertFalse(s.vm.uiState.value.probiha) // posouvá se až po doběhnutí operace
        s.vm.zavriHlasku()
        assertFalse(s.vm.uiState.value.maVysledek)
        s.jadro.prodej.vyjimkaPriZaplaceno = IllegalStateException("x")
        s.vm.potvrdZaplaceno()
        assertTrue(s.vm.uiState.value.nejasny && s.vm.uiState.value.maVysledek)
    }

    /** Neúspěšné zrušení: vlastní text podle příčiny a nikdy titulek „Zaplaceno se nepodařilo“. */
    @Test
    fun neuspesneZruseniMaVlastniTextATitulek() = testVm {
        val ocekavano = listOf(
            ProdejVysledek.Chyba("x", plneUloziste = true) to Res.string.qr_cancel_failed_storage_full,
            ProdejVysledek.Chyba("x") to Res.string.qr_cancel_failed,
            ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) to Res.string.qr_cancel_failed,
            ProdejVysledek.ZaplacenoPredRestartem to Res.string.error_paid_before_restart, // význam zůstává
        )
        for ((v, text) in ocekavano) {
            val s = sestav()
            s.jadro.prodej.zrus = v
            s.vm.zrus()
            val st = s.vm.uiState.value
            assertEquals(text, textHlasky(assertNotNull(st.hlaska), zkusebni = false), "$v")
            assertEquals(Res.string.qr_msg_title, titulekHlasky(st.hlaskaZruseni), "$v")
            assertNotNull(st.rezervace)
            assertTrue(s.udalosti.isEmpty())
            // další neúspěšné „Zaplaceno“ má zase svůj titulek
            s.jadro.prodej.zaplaceno = ProdejVysledek.Chyba("x")
            s.vm.potvrdZaplaceno()
            assertEquals(HlaskaZaplaceno.CHYBA, s.vm.uiState.value.hlaska)
            assertFalse(s.vm.uiState.value.hlaskaZruseni)
        }
    }

    @Test
    fun chybaPoZaplacenoSNovouTrzbouOtevrePotvrzeni() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.Chyba("x")
        s.jadro.prodej.posledniPoZaplaceno = ProdejVysledek.Ok(hotova(8, "2710000002"))
        s.vm.potvrdZaplaceno()
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(8)), s.udalosti)
    }

    @Test
    fun nejasnyVysledekBlokujeAkceANabidneOveritZnovu() = testVm {
        val s = sestav()
        s.jadro.prodej.vyjimkaPriZaplaceno = IllegalStateException("x")
        s.vm.potvrdZaplaceno()
        val st = s.vm.uiState.value
        assertTrue(st.nejasny)
        assertFalse(st.lzeJednat)
        // commit proběhl: po ověření se otevře Potvrzení
        s.jadro.prodej.vyjimkaPriZaplaceno = null
        s.jadro.prodej.posledni = ProdejVysledek.Ok(hotova(9, "2710000002"))
        s.vm.overZnovu()
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(9)), s.udalosti)
    }

    @Test
    fun poNejasnemZruseniAOverZnovuSeQrZnovuNacteASkryje() = testVm {
        val s = sestav()
        // zrušení skončilo nejasně: nejde ověřit, zda rezervace ještě je
        s.jadro.prodej.zrus = ProdejVysledek.Chyba("x")
        s.jadro.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        s.vm.zrus()
        assertTrue(s.vm.uiState.value.nejasny)
        assertFalse(s.vm.uiState.value.lzeJednat)
        // zrušení se ve skutečnosti provedlo
        s.jadro.prodej.otevrenaVynucena = null
        s.jadro.prodej.rezervace = null
        s.vm.overZnovu()
        val st = s.vm.uiState.value
        assertEquals(ChybaQr.NENI_OTEVRENA, st.chyba)
        assertNull(st.qr) // propadlé číslo se už neukazuje
        assertFalse(st.lzeJednat)
        assertTrue(st.lzeOdejit)
    }

    @Test
    fun rezervaceNeplatnaPriZaplacenoSkryjeQr() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.RezervaceNeplatna
        s.jadro.prodej.rezervace = null // mezitím zanikla
        s.vm.potvrdZaplaceno()
        val st = s.vm.uiState.value
        assertEquals(HlaskaZaplaceno.REZERVACE_NEPLATNA, st.hlaska)
        assertEquals(ChybaQr.NENI_OTEVRENA, st.chyba)
        assertNull(st.qr)
    }

    @Test
    fun uzVyrizenoPriZaplacenoSkryjeQr() = testVm {
        val s = sestav()
        s.jadro.prodej.zaplaceno = ProdejVysledek.UzVyrizeno("2710000009")
        s.jadro.prodej.rezervace = null
        s.vm.potvrdZaplaceno()
        assertEquals(ChybaQr.NENI_OTEVRENA, s.vm.uiState.value.chyba)
        assertNull(s.vm.uiState.value.qr)
    }

    @Test
    fun poOpraveUctuSeChybaObnoviPriNavratu() = testVm {
        val j = FakeJadro()
        j.prodej.sestav = ProdejVysledek.Ok(VysledekQrPlatby.UcetNenastaven)
        val s = sestav(j)
        assertEquals(ChybaQr.UCET_NENASTAVEN, s.vm.uiState.value.chyba)
        s.vm.priNavratu() // první ON_START se přeskočí
        assertEquals(ChybaQr.UCET_NENASTAVEN, s.vm.uiState.value.chyba)
        // účet opraven v Prodejci → návrat (ON_START) QR obnoví
        j.prodej.sestav = ProdejVysledek.Ok(testQr())
        s.vm.priNavratu()
        assertNull(s.vm.uiState.value.chyba)
        assertNotNull(s.vm.uiState.value.qr)
        assertTrue(s.vm.uiState.value.lzeJednat)
    }

    @Test
    fun chybaCteniProdejceJeCteniNeChybiUcet() = testVm {
        val j = FakeJadro()
        j.nastaveni.cteni = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        val s = sestav(j)
        assertEquals(ChybaQr.CTENI, s.vm.uiState.value.chyba)
        assertNull(s.vm.uiState.value.qr)
    }

    @Test
    fun bezNactenehoQrNabidneZpetDoProdejeZpetDialog() = testVm {
        val j = FakeJadro()
        j.nastaveni.cteni = ProdejVysledek.Chyba("x")
        val s = sestav(j)
        s.vm.zpet()
        assertEquals(DialogQr.ZPET, s.vm.uiState.value.dialog)
        assertTrue(s.vm.uiState.value.lzeOdejit)
        s.vm.zpetDoProdeje()
        assertEquals(listOf<UdalostQr>(UdalostQr.ZpetDoProdeje), s.udalosti)
        // rezervace se nezahazuje (převezme ji karta v Prodeji)
        assertNotNull(j.prodej.rezervace)
        assertTrue(j.prodej.zrusena.isEmpty())
    }

    @Test
    fun sNactenymQrNeniVychodMimoZaplacenoZrusitZustat() = testVm {
        val s = sestav()
        assertFalse(s.vm.uiState.value.lzeOdejit)
    }

    @Test
    fun trvalaChybaOtevreniJeChybaCteniNeVecneNacitani() = testVm {
        val zdroj = FakeZdroj(StavJadra.Chyba(OtevreniVysledek.ChybaIo(1)))
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = QrPlatbaViewModel("2710000002", zdroj, relace, SestaveniInfo(overeneProTest(true)))
        assertEquals(ChybaQr.CTENI, vm.uiState.value.chyba)
        assertFalse(vm.uiState.value.nacitam)
        assertTrue(vm.uiState.value.lzeOdejit)
    }

    /** Po zabití procesu vznikne VM před otevřením DB: načítání, po otevření se QR načte samo. */
    @Test
    fun jadroSeOtevreAzPoVznikuVmNacitaPoOtevreni() = testVm {
        val zdroj = FakeZdroj()
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = QrPlatbaViewModel("2710000002", zdroj, relace, SestaveniInfo(overeneProTest(true)))
        assertTrue(vm.uiState.value.nacitam)
        assertNull(vm.uiState.value.chyba)
        assertTrue(vm.uiState.value.lzeOdejit)
        zdroj.stavFlow.value = StavJadra.Otevira
        assertTrue(vm.uiState.value.nacitam)
        assertNull(vm.uiState.value.chyba)
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace()
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertFalse(vm.uiState.value.nacitam)
        assertNull(vm.uiState.value.chyba)
        assertNotNull(vm.uiState.value.qr)
        assertTrue(vm.uiState.value.lzeJednat)
    }

    @Test
    fun neprevzatyHotovoSePriStartuOtevreBezStisku() = testVm {
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace()
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        relace.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
        assertIs<StavProdeje.Hotovo>(relace.stav.value)
        // QR obrazovka se obnovila (nový VM), Hotovo nikdo nepřevzal
        val vm = QrPlatbaViewModel("2710000002", zdroj, relace, SestaveniInfo(overeneProTest(true)))
        val udalosti = mutableListOf<UdalostQr>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        assertEquals(listOf<UdalostQr>(UdalostQr.Potvrzeni(5)), udalosti)
    }

    @Test
    fun hotovoCizihoCislaSeNenavigujeNaTutoObrazovku() = testVm {
        val j = FakeJadro()
        j.prodej.rezervace = qrRezervace("2710000002")
        j.prodej.zaplaceno = ProdejVysledek.Ok(hotova(5, "2710000099"))
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        relace.zaplacenoQr("2710000099", Halere(10_000), Halere(0))
        val vm = QrPlatbaViewModel("2710000002", zdroj, relace, SestaveniInfo(overeneProTest(true)))
        val udalosti = mutableListOf<UdalostQr>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        assertTrue(udalosti.isEmpty())
    }

    @Test
    fun zaplacenoKdyzBeziJinaOperaceHlasiObsazeno() = testVm {
        val s = sestav()
        // jiná operace s tržbou čeká na ověření (Nejasny prodeje)
        s.jadro.prodej.vyjimkaPriProdeji = IllegalStateException("x")
        s.relace.prodejHotove(listOf(cz.ok3nko.pokladna.jadro.polozka()), Halere(10_000))
        assertIs<StavProdeje.Nejasny>(s.relace.stav.value)
        s.vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.OBSAZENO, s.vm.uiState.value.hlaska)
        assertEquals(0, s.jadro.prodej.pocetZaplaceno)
    }
}
