package cz.ok3nko.pokladna.uctenka

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.NahledVydani
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePdfUctenky
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UctenkaViewModelTest {
    private class S(
        val vm: UctenkaViewModel,
        val jadro: FakeJadro,
        val pdf: FakePdfUctenky,
        val sdilene: MutableList<String>,
        val log: MutableList<String>,
        val zdroj: FakeZdroj,
    ) {
        val stav get() = vm.uiState.value
    }

    private fun TestScope.sestav(
        jadro: FakeJadro = FakeJadro(),
        pdf: FakePdfUctenky = FakePdfUctenky(),
        sdilej: (String) -> Unit = {},
        poradi: Int = 1,
        pripravJadro: (FakeJadro) -> Unit = {},
    ): S {
        jadro.historie.detaily[1] = detail(radek(1))
        // poradí vydání roste jako v DB (po každém záznamu +1)
        var dalsi = poradi
        // „KOPIE“ určuje core (U3): dřívější vydání v evidenci (náhled) nebo dřívější PDF
        var pdfVydani = 0
        jadro.uctenky.vydani = { k, _ ->
            val drive = (jadro.uctenky.nahled as? VysledekUctenky.Ok)?.hodnota?.jeKopie == true
            val kopie = drive || (k == KanalUctenky.PDF && pdfVydani++ > 0)
            VysledekUctenky.Ok(VydanaUctenka(testUctenka(), dalsi++, zaznamenano = true, jeKopie = kopie))
        }
        pripravJadro(jadro)
        val zdroj = FakeZdroj(jadro)
        val sdilene = mutableListOf<String>()
        val log = mutableListOf<String>()
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val vm = UctenkaViewModel(
            trzbaId = 1,
            zdroj = zdroj,
            pdf = pdf,
            texty = { testTextyUctenky() },
            sdilej = {
                sdilej(it)
                sdilene += it
            },
            logger = logger,
        )
        return S(vm, jadro, pdf, sdilene, log, zdroj)
    }

    @Test
    fun otevreniVydaDisplejPraveJednouAUkazeUctenku() = testVm {
        val s = sestav()
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertNotNull(s.stav.uctenka)
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertFalse(s.stav.nouzove)
    }

    /** Čas po sdílení, po kterém je „Poslat nebo uložit PDF“ zase aktivní (1,5 s + rezerva). */
    private fun TestScope.poProdleve() = testScheduler.advanceTimeBy(1_600)

    @Test
    fun tlacitkoJePoSdileniJesteChvilVypnute() = testVm {
        val s = sestav()
        s.vm.poslatPdf()
        assertEquals(1, s.sdilene.size)
        assertTrue(s.stav.bezi, "těsně po sdílení je tlačítko vypnuté")
        testScheduler.advanceTimeBy(1_000)
        s.vm.poslatPdf() // ťuknutí těsně po návratu ze sdílení nezapíše KOPII
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        poProdleve()
        assertFalse(s.stav.bezi)
        s.vm.poslatPdf()
        assertEquals(2, s.jadro.uctenky.pocet(KanalUctenky.PDF))
    }

    @Test
    fun chybaPdfNeniZdrzenaProdlevou() = testVm {
        val s = sestav(pdf = FakePdfUctenky().also { it.vysledek = VysledekPdf.Chyba("IOException") })
        s.vm.poslatPdf()
        assertFalse(s.stav.bezi, "po chybě se hned zkusit znovu")
    }

    @Test
    fun poVydaniPdfDisplejUkazujePresnoCoOdeslo() = testVm {
        val odeslana = Uctenka(listOf(Radek.Text("EET POK dorazil mezi displejem a PDF")))
        val s = sestav(
            pripravJadro = {
                it.uctenky.vydani = { k, _ ->
                    val u = if (k == KanalUctenky.PDF) odeslana else testUctenka()
                    VysledekUctenky.Ok(VydanaUctenka(u, 1, zaznamenano = true, jeKopie = false))
                }
            },
        )
        assertFalse(s.stav.uctenka === odeslana)
        s.vm.poslatPdf()
        assertTrue(s.stav.uctenka === odeslana)
    }

    @Test
    fun displejNouzovePdfNormalneNouzovePrestane() = testVm {
        val s = sestav(
            pripravJadro = {
                it.uctenky.vydani = { k, _ ->
                    val zapsano = k != KanalUctenky.DISPLEJ
                    VysledekUctenky.Ok(VydanaUctenka(testUctenka(), 1, zaznamenano = zapsano, jeKopie = !zapsano))
                }
            },
        )
        assertTrue(s.stav.nouzove)
        s.vm.poslatPdf()
        assertFalse(s.stav.nouzove)
        assertTrue(s.stav.dalsiVydaniJeKopie)
        assertFalse(s.pdf.volani.single().jeKopie)
    }

    @Test
    fun navratZeSdileniARotaceNevydavajiZnovu() = testVm {
        val s = sestav()
        s.vm.poNavratu() // ON_RESUME po návratu ze sdílení
        s.vm.poNavratu()
        s.vm.poslatPdf()
        s.vm.poNavratu()
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertEquals(1, s.jadro.uctenky.pocetPripravit)
    }

    @Test
    fun pdfNejdriveOriginalPakKopie() = testVm {
        val s = sestav()
        assertFalse(s.stav.dalsiVydaniJeKopie)
        s.vm.poslatPdf()
        assertTrue(s.stav.dalsiVydaniJeKopie, "po prvním PDF se napíše, že další bude KOPIE")
        poProdleve()
        s.vm.poslatPdf()
        poProdleve()
        assertEquals(2, s.pdf.volani.size)
        assertFalse(s.pdf.volani[0].jeKopie)
        assertTrue(s.pdf.volani[1].jeKopie)
        // pořadí vydání: DISPLEJ = 1, PDF = 2 a 3
        assertEquals(listOf(2, 3), s.pdf.volani.map { it.poradi })
        assertEquals("2610000001", s.pdf.volani[0].poradCis)
        assertEquals(EetEnvironment.PLAYGROUND, s.pdf.volani[0].prostredi)
        assertEquals(2, s.sdilene.size)
        assertNull(s.stav.chybaVystupu)
        assertFalse(s.stav.bezi)
    }

    @Test
    fun drivejsiPdfDelaPrvniVydaniKopii() = testVm {
        val s = sestav(pripravJadro = { it.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(true, false, null)) })
        assertTrue(s.stav.dalsiVydaniJeKopie)
        s.vm.poslatPdf()
        assertTrue(s.pdf.volani.single().jeKopie)
    }

    @Test
    fun dvojiTuknutiJeJednoVydani() = testVm {
        val brana = CompletableDeferred<Unit>()
        val s = sestav(pripravJadro = { it.uctenky.branaPdf = brana })
        s.vm.poslatPdf()
        assertTrue(s.stav.bezi)
        s.vm.poslatPdf()
        s.vm.poslatPdf()
        brana.complete(Unit)
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertEquals(1, s.pdf.volani.size)
        assertEquals(1, s.sdilene.size)
        poProdleve()
        assertFalse(s.stav.bezi)
    }

    @Test
    fun chybejiciProdejceAPoNavratuSeUctenkaNacte() = testVm {
        val s = sestav(pripravJadro = { it.uctenky.nahled = VysledekUctenky.ProdejceNenastaven })
        assertEquals(FazeUctenky.PRODEJCE_CHYBI, s.stav.faze)
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
        // během čekání na návrat se nic nemění
        s.vm.poNavratu()
        assertEquals(FazeUctenky.PRODEJCE_CHYBI, s.stav.faze)
        s.jadro.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(false, false, null))
        s.vm.poNavratu()
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
    }

    @Test
    fun trzbaBezPolozekVyzadujePopisSNavrhem() = testVm {
        val s = sestav(
            pripravJadro = { it.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(false, true, "Palačinky")) },
        )
        assertEquals(FazeUctenky.POPIS, s.stav.faze)
        assertEquals("Palačinky", s.stav.popis)
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
        // prázdný popis se do core nepošle
        s.vm.zmenPopis("   ")
        s.vm.zobraz()
        assertTrue(s.stav.neplatnyPopis)
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
        s.vm.zmenPopis("  Langoše  ")
        assertFalse(s.stav.neplatnyPopis)
        s.vm.zobraz()
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        val ocekavane: List<Pair<KanalUctenky, String?>> = listOf(KanalUctenky.DISPLEJ to "Langoše")
        assertEquals(ocekavane, s.jadro.uctenky.vydaniVolani)
        // popis se předává i dalšímu vydání (core ho u něj ignoruje)
        s.vm.poslatPdf()
        assertEquals(KanalUctenky.PDF to "Langoše", s.jadro.uctenky.vydaniVolani.last())
    }

    @Test
    fun popisOdmitnutyCoreSeVraciKUpraveAPopisSeOrezeNaLimit() = testVm {
        val s = sestav(
            pripravJadro = {
                it.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(false, true, null))
                it.uctenky.vydani = { _, _ -> VysledekUctenky.NeplatnyPopis }
            },
        )
        assertEquals("", s.stav.popis)
        s.vm.zmenPopis("x".repeat(150))
        assertEquals(100, s.stav.popis.length)
        s.vm.zobraz()
        assertEquals(FazeUctenky.POPIS, s.stav.faze)
        assertTrue(s.stav.neplatnyPopis)
        assertFalse(s.stav.bezi)
    }

    private val prodejceBezIca = UdajeProdejce("Jan", null, "Praha", null, null, null, null, null)

    @Test
    fun chybejiciIcoUpozorniAUctenkaSeVyda() = testVm {
        val s = sestav(pripravJadro = { it.nastaveni.udaje = prodejceBezIca })
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertTrue(s.stav.chybiIco)
        assertFalse(s.stav.bezi)
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))

        assertFalse(sestav().stav.chybiIco)
    }

    @Test
    fun poDoplneniIcaUpozorneniZmiziABezDalsihoVydani() = testVm {
        val s = sestav(pripravJadro = { it.nastaveni.udaje = prodejceBezIca })
        s.vm.poNavratu()
        assertTrue(s.stav.chybiIco)
        s.jadro.nastaveni.udaje = prodejceBezIca.copy(ico = "12345679")
        s.vm.poNavratu()
        assertFalse(s.stav.chybiIco)
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.DISPLEJ))
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertEquals(1, s.jadro.uctenky.pocetPripravit)
    }

    @Test
    fun chybejiciIcoUpozorniIPoZadaniPopisu() = testVm {
        val s = sestav(
            pripravJadro = {
                it.nastaveni.udaje = prodejceBezIca
                it.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(false, true, null))
            },
        )
        assertEquals(FazeUctenky.POPIS, s.stav.faze)
        s.vm.poNavratu()
        assertFalse(s.stav.chybiIco, "bez vydané účtenky se neupozorňuje")
        s.vm.zmenPopis("Med")
        s.vm.zobraz()
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertTrue(s.stav.chybiIco)
    }

    @Test
    fun poNavratuSeIcoCteZAktualnihoJadra() = testVm {
        val s = sestav(pripravJadro = { it.nastaveni.udaje = prodejceBezIca })
        s.zdroj.stavFlow.value = StavJadra.Neotevreno
        s.vm.poNavratu()
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertTrue(s.stav.chybiIco)

        val nove = FakeJadro() // výchozí prodejce IČO má
        s.zdroj.stavFlow.value = StavJadra.Otevreno(nove)
        s.vm.poNavratu()
        assertFalse(s.stav.chybiIco)
        assertEquals(0, nove.uctenky.pocetPripravit)
        assertTrue(nove.uctenky.vydaniVolani.isEmpty())
    }

    @Test
    fun pomaleCteniIcaNezdrziUctenkuAniPdf() = testVm {
        val brana = CompletableDeferred<Unit>()
        val s = sestav(
            pripravJadro = {
                it.nastaveni.udaje = prodejceBezIca
                it.nastaveni.branaCteniProdejce = brana
            },
        )
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertFalse(s.stav.chybiIco)
        s.vm.poslatPdf()
        assertEquals(1, s.pdf.volani.size)
        brana.complete(Unit)
        assertTrue(s.stav.chybiIco)
    }

    @Test
    fun starsiCteniIcaNeprepiseNovejsi() = testVm {
        val s = sestav()
        val brana = CompletableDeferred<Unit>()
        s.jadro.nastaveni.udaje = prodejceBezIca
        s.jadro.nastaveni.branaCteniProdejce = brana
        s.vm.poNavratu() // drží starou hodnotu bez IČO
        s.jadro.nastaveni.udaje = prodejceBezIca.copy(ico = "12345679")
        s.jadro.nastaveni.branaCteniProdejce = null
        s.vm.poNavratu()
        brana.complete(Unit)
        assertFalse(s.stav.chybiIco)
    }

    @Test
    fun chybaCteniProdejceZnamenaBezUpozorneni() = testVm {
        val pripravy: List<(FakeJadro) -> Unit> = listOf(
            { it.nastaveni.cteni = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA) },
            { it.nastaveni.chybaCteniProdejce = true },
            { it.nastaveni.udaje = null },
        )
        for (priprav in pripravy) {
            val s = sestav(pripravJadro = priprav)
            assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
            assertNotNull(s.stav.uctenka)
            assertFalse(s.stav.chybiIco)
        }
    }

    @Test
    fun nouzoveVydaniUkazeVarovaniAJeKopie() = testVm {
        val s = sestav(
            pripravJadro = {
                it.uctenky.vydani = { _, _ -> VysledekUctenky.Ok(VydanaUctenka(testUctenka(), null, false, true)) }
            },
        )
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)
        assertTrue(s.stav.nouzove)
        s.vm.poslatPdf()
        val v = s.pdf.volani.single()
        assertTrue(v.jeKopie, "nouzové vydání je vždy kopie")
        assertNull(v.poradi)
        // nic nebylo zaznamenáno: další PDF se kvůli tomuhle nezmění na kopii
        assertFalse(s.stav.dalsiVydaniJeKopie)
        assertEquals(1, s.sdilene.size)
    }

    @Test
    fun chybaPdfZapisNevraciAUkazeSrozumitelnouChybu() = testVm {
        val pdf = FakePdfUctenky().also { it.vysledek = VysledekPdf.Chyba("IOException") }
        val s = sestav(pdf = pdf)
        s.vm.poslatPdf()
        assertEquals(ChybaVystupu.PDF, s.stav.chybaVystupu)
        assertTrue(s.sdilene.isEmpty())
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.PDF), "zápis vydání zůstává (U23)")
        assertTrue(s.stav.dalsiVydaniJeKopie)
        assertFalse(s.stav.bezi)
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze, "účtenka zůstává na obrazovce")
        // další pokus smaže chybu a je to kopie
        pdf.vysledek = VysledekPdf.Ok("/c/uctenky/a.pdf")
        s.vm.poslatPdf()
        assertNull(s.stav.chybaVystupu)
        assertTrue(s.pdf.volani.last().jeKopie)
        assertEquals(1, s.sdilene.size)
    }

    @Test
    fun prilisDlouhaVyjimkaPdfASdileniDajiSvojeChyby() = testVm {
        val pdf = FakePdfUctenky()
        val s = sestav(pdf = pdf, sdilej = { error("tajný text výjimky s cestou /data/x") })
        pdf.vysledek = VysledekPdf.PrilisDlouha
        s.vm.poslatPdf()
        assertEquals(ChybaVystupu.PRILIS_DLOUHA, s.stav.chybaVystupu)
        pdf.vysledek = VysledekPdf.Ok("/c/uctenky/a.pdf")
        s.vm.poslatPdf()
        assertEquals(ChybaVystupu.SDILENI, s.stav.chybaVystupu)
        pdf.vyjimka = IllegalStateException("tajný text")
        s.vm.poslatPdf()
        assertEquals(ChybaVystupu.PDF, s.stav.chybaVystupu)
        assertFalse(s.stav.bezi)
        // do logu jen typ chyby a id tržby, nikdy text výjimky
        assertTrue(s.log.none { "tajný" in it || "/data/x" in it }, "${s.log}")
        assertTrue(s.log.all { "trzba=1" in it }, "${s.log}")
    }

    @Test
    fun vydaniPdfSelhaloUkazeChybuZapisu() = testVm {
        val s = sestav()
        s.jadro.uctenky.vydani = { _, _ -> VysledekUctenky.Chyba("DbChyba") }
        s.vm.poslatPdf()
        assertEquals(ChybaVystupu.ZAPIS, s.stav.chybaVystupu)
        assertTrue(s.pdf.volani.isEmpty())
        s.jadro.uctenky.vydani = { _, _ -> VysledekUctenky.LimitVydani }
        s.vm.poslatPdf()
        assertEquals(ChybaVystupu.LIMIT, s.stav.chybaVystupu)
    }

    @Test
    fun chybyNacteniASkusitZnovu() = testVm {
        val s = sestav(
            pripravJadro = { it.historie.vynucenyDetail = HistorieVysledek.DbNedostupna(ZdraviDb.ZAVRENA) },
        )
        assertEquals(FazeUctenky.CHYBA, s.stav.faze)
        assertEquals(0, s.jadro.uctenky.pocetPripravit)
        s.jadro.historie.vynucenyDetail = null
        s.vm.nacti()
        assertEquals(FazeUctenky.HOTOVO, s.stav.faze)

        val b = sestav(pripravJadro = { it.uctenky.nahled = VysledekUctenky.Chyba("X") })
        assertEquals(FazeUctenky.CHYBA, b.stav.faze)
        val c = sestav(pripravJadro = { it.uctenky.nahled = VysledekUctenky.TrzbaNeexistuje })
        assertEquals(FazeUctenky.NENALEZENA, c.stav.faze)
        val d = sestav(pripravJadro = { it.uctenky.vyjimkaPripravit = IllegalStateException("tajné") })
        assertEquals(FazeUctenky.CHYBA, d.stav.faze)
        assertTrue(d.log.none { "tajné" in it })
        val e = sestav(pripravJadro = { it.historie.detaily.clear() })
        assertEquals(FazeUctenky.NENALEZENA, e.stav.faze)
    }

    @Test
    fun zavrenaDbCekaAPoOtevreniSeNacteSama() = testVm {
        val j = FakeJadro()
        j.historie.detaily[1] = detail(radek(1))
        val zdroj = FakeZdroj(StavJadra.Otevira)
        val vm = UctenkaViewModel(1, zdroj, FakePdfUctenky(), { testTextyUctenky() }, {})
        assertEquals(FazeUctenky.CEKA_NA_DB, vm.uiState.value.faze)
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertEquals(FazeUctenky.HOTOVO, vm.uiState.value.faze)
        assertEquals(1, j.uctenky.pocet(KanalUctenky.DISPLEJ))
        // další změna stavu už nic nevydává
        zdroj.stavFlow.value = StavJadra.Otevira
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertEquals(1, j.uctenky.pocet(KanalUctenky.DISPLEJ))
    }

    @Test
    fun limitVydaniPriOtevreni() = testVm {
        val s = sestav(pripravJadro = { it.uctenky.vydani = { _, _ -> VysledekUctenky.LimitVydani } })
        assertEquals(FazeUctenky.LIMIT, s.stav.faze)
    }

    @Test
    fun stavSeNeukladaAniNelogujeCitliveUdaje() = testVm {
        val s = sestav(
            pripravJadro = { it.uctenky.nahled = VysledekUctenky.Ok(NahledVydani(false, true, "Tajný popis 123")) },
        )
        s.vm.zobraz()
        // `toString` stavu je bez popisu, účtenky a částek
        val text = s.stav.toString()
        assertFalse("Tajný" in text)
        assertFalse("Stánek" in text)
        assertTrue(s.log.isEmpty(), "bez chyby se nic nezapisuje: ${s.log}")
    }
}
