@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.cas

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.Odpoved
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.chipFronty
import cz.ok3nko.pokladna.jadro.hotova
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.qrRezervace
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import cz.ok3nko.pokladna.qr.HlaskaZaplaceno
import cz.ok3nko.pokladna.qr.QrPlatbaViewModel
import cz.ok3nko.pokladna.qr.UdalostQr
import cz.ok3nko.pokladna.ui.formaty.formatDatumDdMmRrrr
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Karta času a potvrzení bez PINu (docs/36 kap. 2.1, 3.1, 3.2; docs/29 kap. 4.2, 4.3, 11). */
class PotvrzeniCasuTest {
    private class Predvolby(vararg p: Predvolba) : PredvolbyZdroj {
        override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(p.toList(), true))
    }

    private val med = Predvolba(1, "Med", Halere(18_000))

    private fun TestScope.prodej(j: FakeJadro): ProdejViewModel {
        val zdroj = FakeZdroj(j)
        return ProdejViewModel(
            zdroj,
            ProdejRelace(zdroj, backgroundScope),
            Predvolby(med),
            object : NastaveniProdeje {},
            qrZapnuto = true,
            vychoziPopisZdroj = { "Zboží" },
            hodiny = { CAS_APLIKACE },
        )
    }

    private fun blokace(
        duvod: DuvodNeverohodnehoCasu = DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        potvrditLze: Boolean = true,
    ) = TestovaciTovarny.neverohodnyCas(
        duvod = duvod,
        potvrditLze = potvrditLze,
        casPoslednihoZaznamu = CAS_TELEFONU + 900,
        casFs = CAS_TELEFONU + 900,
        aktualniCas = CAS_TELEFONU,
        ocekavanyCas = CAS_TELEFONU - 900,
        rok = 2027,
    )

    private val datumTelefonu = formatDatumDdMmRrrr(CAS_TELEFONU)

    // --- scénář kap. 2.1 ---

    @Test
    fun posunOpravaHodinPotvrzeniOpsanimDataAProdejProjde() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val vm = prodej(j)
        vm.pridejPredvolbu(med)

        // karta je vidět PŘED převzetím hotovosti; Hotově i QR zakázané, košík zůstává
        var st = vm.uiState.value
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, st.cas.karta?.duvod)
        assertTrue(st.cas.lzePotvrdit)
        assertFalse(st.lzeHotove)
        assertFalse(st.lzeQr)
        vm.potvrditHotove()
        assertEquals(0, j.prodej.pocetProdeju)

        // dialog: špatné datum nelze potvrdit
        vm.hodinySpravne()
        assertEquals(datumTelefonu, vm.uiState.value.cas.dialog?.datum)
        vm.zmenVstupCasu("01.01.2020")
        assertFalse(assertNotNull(vm.uiState.value.cas.dialog).lzePotvrdit)
        vm.potvrdCas()
        assertEquals(0, j.prodej.pocetPotvrdCas)

        // správné datum: jedno volání, karta zmizí, prodej povolen, košík beze změny
        vm.zmenVstupCasu(datumTelefonu)
        vm.potvrdCas()
        assertEquals(1, j.prodej.pocetPotvrdCas)
        st = vm.uiState.value
        assertNull(st.cas.karta)
        assertNull(st.cas.dialog)
        assertEquals(1, st.kosik.size)
        assertTrue(st.lzeHotove)
        vm.potvrditHotove()
        assertEquals(1, j.prodej.pocetProdeju)
    }

    @Test
    fun datumSeBereZAktualnihoCasuVerdiktuNeZHodinAplikace() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val vm = prodej(j)
        vm.hodinySpravne()
        // hodiny aplikace ukazují jiné datum než telefon ve verdiktu
        assertTrue(formatDatumDdMmRrrr(CAS_APLIKACE) != datumTelefonu)
        assertEquals(datumTelefonu, vm.uiState.value.cas.dialog?.datum)
    }

    @Test
    fun datumSouhlasiJenPresne() {
        assertTrue(datumSouhlasi("15.01.2027", "15.01.2027"))
        assertTrue(datumSouhlasi(" 5.1.2027 ", "05.01.2027"))
        assertTrue(datumSouhlasi("15,01,2027", "15.01.2027"))
        assertFalse(datumSouhlasi("15.01.27", "15.01.2027"))
        assertFalse(datumSouhlasi("16.01.2027", "15.01.2027"))
        assertFalse(datumSouhlasi("15.01.2027.", "15.01.2027"))
        assertFalse(datumSouhlasi("", "15.01.2027"))
        assertFalse(datumSouhlasi("patnact", "15.01.2027"))
    }

    // --- bez tokenu, zakázané Hotově a QR ---

    @Test
    fun bezTokenuJenNastavitCasAHotoveAQrZakazane() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.PRED_CASEM_FS, potvrditLze = false)
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        val st = vm.uiState.value
        assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, st.cas.karta?.duvod)
        assertFalse(st.cas.lzePotvrdit)
        assertFalse(st.lzeHotove)
        assertFalse(st.lzeQr)
        vm.hodinySpravne()
        assertNull(vm.uiState.value.cas.dialog)
        vm.potvrdCas()
        assertEquals(0, j.prodej.pocetPotvrdCas)
    }

    @Test
    fun navratZNastaveniCasuKartuZnovuOveri() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.PRED_CASEM_FS, potvrditLze = false)
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        assertFalse(vm.uiState.value.lzeHotove)
        // obsluha opravila hodiny a vrátila se (ON_START)
        j.prodej.blokaceCasu = null
        vm.priNavratuDoPopredi()
        assertNull(vm.uiState.value.cas.karta)
        assertTrue(vm.uiState.value.lzeHotove)
    }

    @Test
    fun nevehodnyCasZProdejeHotoveVezmeKartuAKosikZustane() = testVm {
        val j = FakeJadro()
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        assertTrue(vm.uiState.value.lzeHotove)
        // hodiny se změnily mezi otevřením obrazovky a ťuknutím
        j.prodej.blokaceCasu = blokace()
        vm.potvrditHotove()
        val st = vm.uiState.value
        assertNotNull(st.cas.karta)
        assertEquals(1, st.kosik.size)
        assertNull(st.chyba)
        assertEquals(StavProdeje.Volny, st.stavProdeje)
        assertFalse(st.lzeHotove)
    }

    @Test
    fun varovaniFsPetNeniChybaHodin() = testVm {
        val j = FakeJadro()
        j.prodej.prodej = ProdejVysledek.Ok(hotova(1).copy(varovani = listOf(VarovaniProdeje.PredMinimalnimDatem)))
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        vm.potvrditHotove()
        assertNull(vm.uiState.value.cas.karta)
        assertFalse(vm.uiState.value.cas.blokuje)
    }

    // --- dvojí ťuk a výsledky potvrzení ---

    @Test
    fun jednoPotvrzeniJeJednoVolaniPriDvojimTuku() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        j.prodej.branaPotvrdCas = CompletableDeferred()
        val vm = prodej(j)
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        vm.potvrdCas()
        vm.potvrdCas()
        assertEquals(1, j.prodej.pocetPotvrdCas)
        assertTrue(assertNotNull(vm.uiState.value.cas.dialog).bezi)
        j.prodej.branaPotvrdCas!!.complete(Unit)
        assertEquals(1, j.prodej.pocetPotvrdCas)
        assertNull(vm.uiState.value.cas.karta)
    }

    @Test
    fun potvrzeniPouzijeZmrazenyTokenZDialogu() = testVm {
        val j = FakeJadro()
        val puvodni = blokace()
        j.prodej.blokaceCasu = puvodni
        val vm = prodej(j)
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        vm.potvrdCas()
        assertEquals(listOf(puvodni.potvrzeni), j.prodej.potvrzeneTokeny)
    }

    @Test
    fun novyVerdiktPriPotvrzeniZavreDialogAUkazeNovouKartu() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val vm = prodej(j)
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        // token už neplatí (jiný stav hodin)
        val novy = blokace(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
        j.prodej.potvrdCasVynuceny = novy
        vm.potvrdCas()
        val c = vm.uiState.value.cas
        assertNull(c.dialog)
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, c.karta?.duvod)
        assertEquals(HlaskaCasu.STAV_ZMENEN, c.poznamka)
    }

    @Test
    fun dbNedostupnaAChybaMajiVlastniHlaskyADialogZustane() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val vm = prodej(j)
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        j.prodej.potvrdCasVynuceny = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        vm.potvrdCas()
        assertEquals(HlaskaCasu.DB, vm.uiState.value.cas.dialog?.hlaska)
        assertFalse(assertNotNull(vm.uiState.value.cas.dialog).bezi)
        j.prodej.potvrdCasVynuceny = ProdejVysledek.Chyba("X")
        vm.potvrdCas()
        assertEquals(HlaskaCasu.CHYBA, vm.uiState.value.cas.dialog?.hlaska)
        // po opravě se potvrdí
        j.prodej.potvrdCasVynuceny = null
        vm.potvrdCas()
        assertNull(vm.uiState.value.cas.karta)
        assertEquals(3, j.prodej.pocetPotvrdCas)
    }

    @Test
    fun jinaOperaceBeziDialogUkazeObsazeno() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = ProdejViewModel(
            zdroj,
            relace,
            Predvolby(med),
            object : NastaveniProdeje {},
            hodiny = { CAS_APLIKACE },
        )
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        // běží prodej (stav Probiha), potvrzení času musí počkat
        j.prodej.blokaceCasu = null
        j.prodej.brana = CompletableDeferred()
        relace.prodejHotove(listOf(polozka(100)), Halere(10_000))
        assertIs<StavProdeje.Probiha>(relace.stav.value)
        vm.potvrdCas()
        assertEquals(0, j.prodej.pocetPotvrdCas)
        assertEquals(HlaskaCasu.OBSAZENO, vm.uiState.value.cas.dialog?.hlaska)
        j.prodej.brana!!.complete(Unit)
    }

    // --- QR obrazovka ---

    private fun TestScope.qr(j: FakeJadro): Pair<QrPlatbaViewModel, MutableList<UdalostQr>> {
        j.prodej.rezervace = qrRezervace()
        val zdroj = FakeZdroj(j)
        val vm = QrPlatbaViewModel(
            "2710000002",
            zdroj,
            ProdejRelace(zdroj, backgroundScope),
            SestaveniInfo(overeneProTest(true)),
            hodiny = { CAS_APLIKACE },
        )
        val udalosti = mutableListOf<UdalostQr>()
        backgroundScope.launch { vm.udalosti.collect { udalosti += it } }
        return vm to udalosti
    }

    @Test
    fun qrZaplacenoSNeverohodnymCasemDialogAZopakovaniZaplaceno() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val (vm, udalosti) = qr(j)
        vm.potvrdZaplaceno()
        var st = vm.uiState.value
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, st.hlaska)
        assertNotNull(st.cas.karta)
        assertEquals(1, j.prodej.pocetZaplaceno)
        // rezervace zůstává otevřená
        assertNotNull(j.prodej.rezervace)

        vm.hodinySpravne()
        vm.zmenVstupCasu("1.1.2020")
        vm.potvrdCas()
        assertEquals(0, j.prodej.pocetPotvrdCas)
        vm.zmenVstupCasu(datumTelefonu)
        vm.potvrdCas()

        assertEquals(1, j.prodej.pocetPotvrdCas)
        assertEquals(2, j.prodej.pocetZaplaceno) // zopakováno
        st = vm.uiState.value
        assertNull(st.hlaska)
        assertNull(st.cas.karta)
        assertTrue(udalosti.single() is UdalostQr.Potvrzeni)
    }

    @Test
    fun qrBezTokenuNeumoziPotvrditAZaplacenoSeNezopakuje() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.PRED_CASEM_FS, potvrditLze = false)
        val (vm, _) = qr(j)
        vm.potvrdZaplaceno()
        assertFalse(vm.uiState.value.cas.lzePotvrdit)
        vm.hodinySpravne()
        assertNull(vm.uiState.value.cas.dialog)
        assertEquals(1, j.prodej.pocetZaplaceno)
    }

    @Test
    fun qrNavratPoOpravePocasiHlaskuSmaze() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.PRED_CASEM_FS, potvrditLze = false)
        val (vm, _) = qr(j)
        vm.priNavratu() // první ON_START se přeskakuje
        vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, vm.uiState.value.hlaska)
        j.prodej.blokaceCasu = null
        vm.priNavratu()
        assertNull(vm.uiState.value.hlaska)
        assertNull(vm.uiState.value.cas.karta)
    }

    // --- Stav EET ---

    @Test
    fun stavEetUkazeKartuSTokenemAPotvrdiStejnymDialogem() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        val zdroj = FakeZdroj(j)
        val vm = cz.ok3nko.pokladna.staveet.StavEetViewModel(
            zdroj,
            SestaveniInfo(overeneProTest(true)),
            cz.ok3nko.pokladna.staveet.RucniOdeslani(zdroj, backgroundScope),
            relace = ProdejRelace(zdroj, backgroundScope),
            hodiny = { CAS_APLIKACE },
        )
        assertNull(vm.uiState.value.potvrzeniCasu.karta)
        vm.priNavratuDoPopredi()
        assertNotNull(vm.uiState.value.potvrzeniCasu.karta)
        assertTrue(vm.uiState.value.potvrzeniCasu.lzePotvrdit)
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        vm.potvrdCas()
        assertEquals(1, j.prodej.pocetPotvrdCas)
        assertNull(vm.uiState.value.potvrzeniCasu.karta)
    }

    // --- chip (REQ 14) ---

    @Test
    fun chipPocatecniPodlePrepocteno() = testVm {
        val j = FakeJadro(fronta = cz.ok3nko.pokladna.jadro.FakeFronta(StavFronty.POCATECNI))
        val vm = prodej(j)
        assertEquals(ChipFronty.Zjistuji, vm.uiState.value.chip)
        j.fronta.stavFlow.value = TestovaciTovarny.stavFronty()
        assertEquals(ChipFronty.NicNeceka, vm.uiState.value.chip)
    }

    // --- opravy po review ---

    @Test
    fun dialogPravidla5UkazeRokTelefonuARokUzZapsany() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(
            duvod = DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM,
            aktualniCas = CAS_TELEFONU,
            rok = 2030,
        )
        val vm = prodej(j)
        vm.hodinySpravne()
        val d = assertNotNull(vm.uiState.value.cas.dialog)
        assertEquals(2030, d.rok) // rok, který pokladna už zapsala
        assertEquals(2027, d.aktualniRok) // rok podle hodin telefonu
        val k = assertNotNull(vm.uiState.value.cas.karta)
        assertEquals(2027, k.aktualniRok)
    }

    @Test
    fun nesouhlasiSeUkazeUPlnemKratsimDatu() {
        val d = DialogCasu(null, DuvodNeverohodnehoCasu.OVERIT_DATUM, null, null, 2027, "15.01.2027", "5.1.2026")
        assertTrue(d.nesouhlasi)
        assertFalse(d.copy(vstup = "5.1.").nesouhlasi)
        assertFalse(d.copy(vstup = "15.01.2027").nesouhlasi)
    }

    @Test
    fun zmenaHodinNaOtevreneObrazovceObnoviKartu() = testVm {
        val j = FakeJadro()
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        assertNull(vm.uiState.value.cas.karta)
        // core změnil stav hodin (nová blokace) bez přepnutí obrazovky
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        j.casFlow.value = j.casFlow.value.copy(blokujeProdej = true)
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, vm.uiState.value.cas.karta?.duvod)
        assertFalse(vm.uiState.value.lzeHotove)
    }

    @Test
    fun hotovePredPrevzetimOverCasAKartaMistoGenerickeChyby() = testVm {
        val j = FakeJadro()
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        // hodiny se změnily bez události z core
        j.prodej.blokaceCasu = blokace()
        vm.hotove()
        assertNotNull(vm.uiState.value.cas.karta)
        assertEquals(0, j.prodej.pocetProdeju)
        vm.otevriHotove()
        assertFalse(vm.uiState.value.sheetOtevren)
    }

    @Test
    fun rezervujQrSNeverohodnymCasemUkazeKartu() = testVm {
        val j = FakeJadro()
        val vm = prodej(j)
        vm.pridejPredvolbu(med)
        // `overCas` ještě nic nevidí, až `rezervujQr` (hodiny se změnily mezi voláními)
        j.prodej.overCasVynuceny = ProdejVysledek.Ok(Unit)
        j.prodej.blokaceCasu = blokace()
        vm.qr()
        assertEquals(1, j.prodej.pocetRezervaci)
        assertNotNull(vm.uiState.value.cas.karta)
        assertNull(vm.uiState.value.qrHlaska)
    }

    @Test
    fun overCasOkZavreOtevrenyDialog() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val vm = prodej(j)
        vm.hodinySpravne()
        assertNotNull(vm.uiState.value.cas.dialog)
        // hodiny se mezitím opravily
        j.prodej.blokaceCasu = null
        vm.priNavratuDoPopredi()
        assertNull(vm.uiState.value.cas.dialog)
        assertNull(vm.uiState.value.cas.karta)
    }

    @Test
    fun dialogSeStaviZCerstvehoVerdiktuPresPulnoc() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        val vm = prodej(j)
        // o půlnoci: nový verdikt s novým datem a novým tokenem, karta v UI je ještě stará
        val dalsiDen = TestovaciTovarny.neverohodnyCas(
            duvod = DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
            aktualniCas = CAS_TELEFONU + 86_400L,
            casPoslednihoZaznamu = CAS_TELEFONU + 86_400L + 900,
        )
        j.prodej.blokaceCasu = dalsiDen
        vm.hodinySpravne()
        val d = assertNotNull(vm.uiState.value.cas.dialog)
        assertEquals(formatDatumDdMmRrrr(CAS_TELEFONU + 86_400L), d.datum)
        vm.zmenVstupCasu(d.datum)
        vm.potvrdCas()
        assertEquals(listOf(dalsiDen.potvrzeni), j.prodej.potvrzeneTokeny)
    }

    @Test
    fun potvrzeniCasuNesmazeCiziChybovouKartu() = testVm {
        val j = FakeJadro()
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        relace.prodejHotove(listOf(polozka(100)), Halere(10_000))
        val selhal = relace.stav.value
        assertIs<StavProdeje.Selhal>(selhal)
        j.prodej.branaPotvrdCas = CompletableDeferred()
        val token = TestovaciTovarny.tokenPotvrzeni()
        backgroundScope.launch { relace.potvrdCas(token) }
        assertEquals(TypOperace.POTVRZENI_CASU, (relace.stav.value as StavProdeje.Probiha).typ)
        j.prodej.branaPotvrdCas!!.complete(Unit)
        assertEquals(selhal, relace.stav.value)
    }

    @Test
    fun probihaPotvrzeniCasuNeniUkladamVProdejiANaQr() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace()
        j.prodej.branaPotvrdCas = CompletableDeferred()
        val vm = prodej(j)
        vm.hodinySpravne()
        vm.zmenVstupCasu(datumTelefonu)
        vm.potvrdCas()
        assertFalse(vm.uiState.value.probiha)
        j.prodej.branaPotvrdCas!!.complete(Unit)

        val j2 = FakeJadro()
        j2.prodej.blokaceCasu = blokace()
        j2.prodej.branaPotvrdCas = CompletableDeferred()
        val (qr, _) = qr(j2)
        qr.potvrdZaplaceno()
        qr.hodinySpravne()
        qr.zmenVstupCasu(datumTelefonu)
        qr.potvrdCas()
        assertTrue(qr.uiState.value.probiha)
        assertFalse(qr.uiState.value.ukladam)
        j2.prodej.branaPotvrdCas!!.complete(Unit)
    }

    @Test
    fun vyjimkaVPotvrzeniCasuJeChybaAStavVolny() = testVm {
        val j = FakeJadro()
        val zdroj = FakeZdroj(j)
        val relace = ProdejRelace(zdroj, backgroundScope)
        j.prodej.vyjimkaPotvrdCas = IllegalStateException("x")
        val o = relace.potvrdCas(TestovaciTovarny.tokenPotvrzeni())
        val v = assertIs<Odpoved.Hotova<ProdejVysledek<Unit>>>(o).hodnota
        assertIs<ProdejVysledek.Chyba>(v)
        assertEquals(StavProdeje.Volny, relace.stav.value)
    }

    @Test
    fun overCasDbNedostupnaKartuNezmeni() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        val zdroj = FakeZdroj(j)
        val vm = cz.ok3nko.pokladna.staveet.StavEetViewModel(
            zdroj,
            SestaveniInfo(overeneProTest(true)),
            cz.ok3nko.pokladna.staveet.RucniOdeslani(zdroj, backgroundScope),
            relace = ProdejRelace(zdroj, backgroundScope),
        )
        vm.priNavratuDoPopredi()
        assertNotNull(vm.uiState.value.potvrzeniCasu.karta)
        j.prodej.overCasVynuceny = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        vm.priNavratuDoPopredi()
        assertNotNull(vm.uiState.value.potvrzeniCasu.karta)
        // Stav EET sleduje i změnu hodin v core
        j.prodej.overCasVynuceny = null
        j.prodej.blokaceCasu = null
        j.casFlow.value = j.casFlow.value.copy(potvrzeno = true)
        assertNull(vm.uiState.value.potvrzeniCasu.karta)
    }

    @Test
    fun qrZmenaHodinSmazeHlaskuOPozdniEvidenci() = testVm {
        val j = FakeJadro()
        j.prodej.blokaceCasu = blokace(DuvodNeverohodnehoCasu.PRED_CASEM_FS, potvrditLze = false)
        val (vm, _) = qr(j)
        vm.potvrdZaplaceno()
        assertEquals(HlaskaZaplaceno.NEVEROHODNY_CAS, vm.uiState.value.hlaska)
        j.prodej.blokaceCasu = null
        j.casFlow.value = j.casFlow.value.copy(blokujeProdej = true)
        assertNull(vm.uiState.value.hlaska)
    }

    @Test
    fun chipNepripocteneSNezdravouDbNeniZjistuji() {
        assertEquals(ChipFronty.ZasahNutny, chipFronty(StavFronty.POCATECNI, ZdraviDb.POSKOZENA))
        assertEquals(ChipFronty.Zjistuji, chipFronty(StavFronty.POCATECNI, ZdraviDb.OK))
    }

    private companion object {
        /** Čas telefonu ve verdiktu (15. 1. 2027 08:00 UTC). */
        const val CAS_TELEFONU = 1_800_000_000L

        /** Hodiny aplikace o dva dny později: ověření, že se datum bere z verdiktu. */
        const val CAS_APLIKACE = CAS_TELEFONU + 2 * 86_400L
    }
}
