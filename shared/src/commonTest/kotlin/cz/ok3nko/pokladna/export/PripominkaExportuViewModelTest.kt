@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.cas.KartaCasuUi
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.certifikat.PruhKlice
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RocniExport
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.NapovedaCasu
import cz.ok3nko.pokladna.jadro.PripominkaHotovosti
import cz.ok3nko.pokladna.jadro.Pripravenost
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prodej.ProdejUiState
import cz.ok3nko.pokladna.prodej.RadekKosiku
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PripominkaExportuViewModelTest {
    private val bezici = BeziciExporty()

    private fun roky(vararg r: RocniExport) = ExportVysledek.Ok(r.toList())

    private fun rok(rok: Int, nepotvrzene: Int = 0) = TestovaciTovarny.rocniExport(rok, nepotvrzene)

    private fun jadro(vararg r: RocniExport) = FakeJadro().apply { export.pripominkyVysledek = roky(*r) }

    private fun vm(j: FakeJadro) = PripominkaExportuViewModel(FakeZdroj(j), bezici)

    private fun FakeJadro.nacteni() = export.volani.count { it == "pripominky" }

    private fun FakeJadro.odlozeni() = export.volani.filter { it.startsWith("odloz") }

    private fun FakeJadro.cekajicich(n: Int) {
        fronta.stavFlow.value = fronta.stavFlow.value.copy(cekajici = n)
    }

    @Test
    fun ukazeNejstarsiRokINepotvrzene() = testVm {
        val vm = vm(jadro(rok(2028), rok(2027, nepotvrzene = 3)))
        assertEquals(PripominkaExportu(2027, 3), vm.pripominka.value)
    }

    /** `core` vrací prázdný seznam v PLAYGROUNDu i v `JEN_OVERENI`. */
    @Test
    fun prazdnySeznamNicNeukaze() = testVm {
        assertNull(vm(jadro()).pripominka.value)
    }

    @Test
    fun poOvereniNeboPotvrzeniPruhZmizi() = testVm {
        val j = jadro(rok(2027))
        val vm = vm(j)
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
        // zápis doběhl po návratu na Prodej: stačí oznámení z `BeziciExporty`
        j.export.pripominkyVysledek = roky()
        bezici.oznamZmenu()
        assertNull(vm.pripominka.value)
    }

    @Test
    fun zmenaFrontyNacteZnovuJenKdyzSeMeniPocty() = testVm {
        val j = jadro(rok(2027, nepotvrzene = 3))
        val vm = vm(j)
        val pred = j.nacteni()
        j.fronta.stavFlow.value = j.fronta.stavFlow.value.copy(backoffDoMs = 5_000)
        assertEquals(pred, j.nacteni())
        j.export.pripominkyVysledek = roky(rok(2027))
        j.cekajicich(1)
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
    }

    @Test
    fun poOdlozeniSeDalsiRokUkazeAzPoNavratu() = testVm {
        val j = jadro(rok(2027), rok(2028))
        val vm = vm(j)
        vm.odloz(2027)
        assertNull(vm.pripominka.value)
        j.cekajicich(2)
        bezici.oznamZmenu()
        assertNull(vm.pripominka.value)
        vm.priNavratu()
        assertEquals(PripominkaExportu(2028, 0), vm.pripominka.value)
        assertEquals(listOf("odloz:2027"), j.odlozeni())
    }

    @Test
    fun behemZapisuJsouAkceVypnuteADruhyTukSeZahodi() = testVm {
        val j = jadro(rok(2027), rok(2028))
        val brana = CompletableDeferred<Unit>()
        j.export.branaOdloz = brana
        val vm = vm(j)
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2027, 0, odklada = true), vm.pripominka.value)
        // souběžné načtení během zápisu ho nezruší a akce nepovolí
        vm.priNavratu()
        assertEquals(PripominkaExportu(2027, 0, odklada = true), vm.pripominka.value)
        vm.odloz(2027)
        brana.complete(Unit)
        assertNull(vm.pripominka.value)
        assertEquals(listOf("odloz:2027"), j.odlozeni())
    }

    @Test
    fun pomaleStarsiCteniNeprepiseNovejsi() = testVm {
        val j = jadro(rok(2027))
        val brana = CompletableDeferred<Unit>()
        j.export.branaPripominky = brana
        val vm = vm(j)
        j.export.branaPripominky = null
        j.export.pripominkyVysledek = roky(rok(2028))
        vm.priNavratu()
        assertEquals(PripominkaExportu(2028, 0), vm.pripominka.value)
        brana.complete(Unit)
        assertEquals(PripominkaExportu(2028, 0), vm.pripominka.value)
    }

    @Test
    fun pomaleCteniZPredOdlozeniRokNevrati() = testVm {
        val j = jadro(rok(2027))
        val vm = vm(j)
        val brana = CompletableDeferred<Unit>()
        j.export.branaPripominky = brana
        vm.priNavratu()
        vm.odloz(2027)
        brana.complete(Unit)
        assertNull(vm.pripominka.value)
    }

    @Test
    fun neuspesneOdlozeniRekneProc() = testVm {
        val j = jadro(rok(2027))
        j.export.odlozVysledek = ExportVysledek.Chyba("X")
        val vm = vm(j)
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2027, 0, chybaOdlozeni = true), vm.pripominka.value)
        j.cekajicich(1)
        assertEquals(PripominkaExportu(2027, 0, chybaOdlozeni = true), vm.pripominka.value)
        vm.priNavratu()
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
    }

    @Test
    fun odlozeniNaZavrenemJadru() = testVm {
        val j = jadro(rok(2027))
        val zdroj = FakeZdroj(j)
        val vm = PripominkaExportuViewModel(zdroj, bezici)
        j.export.odlozVysledek = ExportVysledek.Chyba("DbNedostupna")
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2027, 0, chybaOdlozeni = true), vm.pripominka.value)
        zdroj.stavFlow.value = StavJadra.Neotevreno
        assertNull(vm.pripominka.value)
        vm.odloz(2027)
        assertEquals(listOf("odloz:2027"), j.odlozeni())
    }

    /** Obnova ze zálohy vymění jádro: starý stav se zahodí a výsledek zápisu do staré databáze se nepoužije. */
    @Test
    fun vymenaJadra() = testVm {
        val j1 = jadro(rok(2027))
        val j2 = jadro(rok(2029))
        val zdroj = FakeZdroj(j1)
        val vm = PripominkaExportuViewModel(zdroj, bezici)
        val brana = CompletableDeferred<Unit>()
        j1.export.branaOdloz = brana
        vm.odloz(2027)
        zdroj.stavFlow.value = StavJadra.Neotevreno
        assertNull(vm.pripominka.value)
        zdroj.stavFlow.value = StavJadra.Otevreno(j2)
        assertEquals(PripominkaExportu(2029, 0, odklada = true), vm.pripominka.value)
        brana.complete(Unit)
        assertEquals(PripominkaExportu(2029, 0), vm.pripominka.value)
        // fronta starého jádra už nic nespouští
        val pred = j1.nacteni()
        j1.cekajicich(4)
        assertEquals(pred, j1.nacteni())
    }

    @Test
    fun chybaNacteniSkryjePruhALogNemaTextVyjimky() = testVm {
        val log = mutableListOf<String>()
        val j = jadro(rok(2027))
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val vm = PripominkaExportuViewModel(FakeZdroj(j), bezici, logger)
        j.export.vyjimka = IllegalStateException("content://secret 12345")
        vm.priNavratu()
        assertNull(vm.pripominka.value)
        val vsechno = log.joinToString("\n")
        assertTrue("IllegalStateException" in vsechno, vsechno)
        assertFalse("secret" in vsechno, vsechno)
        assertFalse("12345" in vsechno, vsechno)

        j.export.vyjimka = null
        j.export.pripominkyVysledek = ExportVysledek.JenOvereni
        vm.priNavratu()
        assertNull(vm.pripominka.value)
    }

    /** Obnova procesu: ViewModel vznikne dřív než jádro a načte se sám po jeho otevření. */
    @Test
    fun poObnoveProcesuSeNacteAzSeOtevreDb() = testVm {
        val zdroj = FakeZdroj()
        val vm = PripominkaExportuViewModel(zdroj, bezici)
        vm.priNavratu()
        vm.odloz(2027)
        assertNull(vm.pripominka.value)
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro(rok(2027)))
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
    }

    /** Změna fronty během odkládání spustí čtení; to po úspěšném odložení nesmí odložený ani další rok vrátit. */
    @Test
    fun cteniSpusteneZmenouFrontyBehemOdkladaniSeZahodi() = testVm {
        val j = jadro(rok(2027), rok(2028))
        val vm = vm(j)
        val odlozeni = CompletableDeferred<Unit>()
        val cteni = CompletableDeferred<Unit>()
        j.export.branaOdloz = odlozeni
        vm.odloz(2027)
        j.export.branaPripominky = cteni
        val pred = j.nacteni()
        j.cekajicich(1)
        assertEquals(pred + 1, j.nacteni())
        odlozeni.complete(Unit)
        assertNull(vm.pripominka.value)
        cteni.complete(Unit)
        assertNull(vm.pripominka.value)
        // po odložení změny nic ani nečtou
        j.export.branaPripominky = null
        j.cekajicich(2)
        bezici.oznamZmenu()
        assertEquals(pred + 1, j.nacteni())
        assertNull(vm.pripominka.value)
    }

    @Test
    fun zmenaPoctuTrzebBehemOdkladaniAkceNepovoli() = testVm {
        val j = jadro(rok(2027, nepotvrzene = 2))
        val brana = CompletableDeferred<Unit>()
        j.export.branaOdloz = brana
        val vm = vm(j)
        vm.odloz(2027)
        j.export.pripominkyVysledek = roky(rok(2027, nepotvrzene = 1))
        j.cekajicich(1)
        assertEquals(PripominkaExportu(2027, 1, odklada = true), vm.pripominka.value)
        brana.complete(Unit)
        assertNull(vm.pripominka.value)
    }

    @Test
    fun opakovaneOdlozeniPoNeuspechuSmazeChybuAProjde() = testVm {
        val j = jadro(rok(2027))
        j.export.odlozVysledek = ExportVysledek.Chyba("X")
        val vm = vm(j)
        vm.odloz(2027)
        val brana = CompletableDeferred<Unit>()
        j.export.branaOdloz = brana
        j.export.odlozVysledek = ExportVysledek.Ok(Unit)
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2027, 0, odklada = true), vm.pripominka.value)
        brana.complete(Unit)
        assertNull(vm.pripominka.value)
        assertEquals(listOf("odloz:2027", "odloz:2027"), j.odlozeni())
    }

    @Test
    fun vyjimkaZOdlozeniPovoliAkceALogNemaJejiText() = testVm {
        val log = mutableListOf<String>()
        val j = jadro(rok(2027))
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val vm = PripominkaExportuViewModel(FakeZdroj(j), bezici, logger)
        j.export.vyjimkaOdloz = IllegalStateException("content://secret 12345")
        vm.odloz(2027)
        assertEquals(PripominkaExportu(2027, 0, chybaOdlozeni = true), vm.pripominka.value)
        val vsechno = log.joinToString("\n")
        assertTrue("IllegalStateException" in vsechno, vsechno)
        assertFalse("secret" in vsechno, vsechno)
        assertFalse("12345" in vsechno, vsechno)
        j.export.vyjimkaOdloz = null
        vm.odloz(2027)
        assertNull(vm.pripominka.value)
    }

    /** Neúspěšný zápis do staré databáze se v nové (se stejným rokem) neukáže jako chyba. */
    @Test
    fun neuspechZapisuStarehoJadraSeVNovemNeukaze() = testVm {
        val j1 = jadro(rok(2027))
        val j2 = jadro(rok(2027, nepotvrzene = 5))
        val brana = CompletableDeferred<Unit>()
        j1.export.branaOdloz = brana
        j1.export.odlozVysledek = ExportVysledek.Chyba("X")
        val zdroj = FakeZdroj(j1)
        val vm = PripominkaExportuViewModel(zdroj, bezici)
        vm.odloz(2027)
        zdroj.stavFlow.value = StavJadra.Otevreno(j2)
        brana.complete(Unit)
        assertEquals(PripominkaExportu(2027, 5), vm.pripominka.value)
        assertEquals(emptyList(), j2.odlozeni())
    }

    @Test
    fun vymenaJadraPoOdlozeniUkazeStavNoveDatabaze() = testVm {
        val zdroj = FakeZdroj(jadro(rok(2027)))
        val vm = PripominkaExportuViewModel(zdroj, bezici)
        vm.odloz(2027)
        assertNull(vm.pripominka.value)
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro(rok(2027)))
        assertEquals(PripominkaExportu(2027, 0), vm.pripominka.value)
    }

    /** Každý druh pruhu fronty, času a upozornění: kritické připomenutí skryjí, ostatní ne. */
    @Test
    fun vsechnyDruhyPruhu() {
        val kriticke = listOf(
            fronta(blokace = Blokace.EIC),
            fronta(po48h = 1),
            fronta(opakovana8 = 1),
            fronta(blokace = Blokace.CERT_NEPOUZITELNY),
            certifikat(PasmoCertifikatu.VELMI_BRZY),
            certifikat(PasmoCertifikatu.NEPOUZITELNY),
            PruhProdeje.CasVarovani(null, NapovedaCasu.Zadna),
            PruhProdeje.CasPosledniMereni(900, NapovedaCasu.Zadna),
            PruhProdeje.CasKriticke(900, NapovedaCasu.Zadna),
            PruhProdeje.CasPotvrzen,
        ) + listOf(
            UpozorneniPriOtevreni.PoskozeniNepotvrzeno(true),
            UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false),
            UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu,
            UpozorneniPriOtevreni.DbVZalozeTelefonu,
            UpozorneniPriOtevreni.TrezorNedostupny(1, dlouhodobe = true, blokuje = false),
        ).map { PruhProdeje.Upozorneni(it) }
        val ostatni = listOf(
            fronta(),
            fronta(odmitnute = 1),
            fronta(po24h = 1),
            certifikat(PasmoCertifikatu.BRZY),
        ) + listOf(
            UpozorneniPriOtevreni.OdlozeneDb(listOf("x.db")),
            UpozorneniPriOtevreni.PrerusenePokusy(1),
            UpozorneniPriOtevreni.Migrace(1, 2, "snimek"),
            UpozorneniPriOtevreni.NedokoncenaQr("2710000001", 1_800_000_000, 100, 100),
            UpozorneniPriOtevreni.PropadlaQrPoRestartu("2710000001", 1_800_000_000, 100, 100),
            UpozorneniPriOtevreni.ZaplacenaQrPoObnove("2710000001", 100, 1_800_000_000),
            UpozorneniPriOtevreni.TrezorNedostupny(1, dlouhodobe = false, blokuje = false),
            UpozorneniPriOtevreni.ZnackaNezapsana(false),
        ).map { PruhProdeje.Upozorneni(it) }
        kriticke.forEach { assertFalse(pripominkaNerusi(ui(it), PruhKlice.SKRYTO), it.toString()) }
        ostatni.forEach { assertTrue(pripominkaNerusi(ui(it), PruhKlice.SKRYTO), it.toString()) }
        // jeden kritický mezi nekritickými stačí
        assertFalse(pripominkaNerusi(ui(ostatni.first(), kriticke.last()), PruhKlice.SKRYTO))
    }

    @Test
    fun volnaAProbihajiciRelaceAKazdaKartaPripravenosti() {
        listOf(StavProdeje.Volny, StavProdeje.Probiha()).forEach {
            assertTrue(pripominkaNerusi(ui().copy(stavProdeje = it), PruhKlice.SKRYTO), it.toString())
        }
        KartaProdeje.entries.forEach {
            assertFalse(pripominkaNerusi(ui(karta = it), PruhKlice.SKRYTO), it.name)
        }
    }

    @Test
    fun zkousceAPlatformeBezExportuSeNenabizi() {
        assertTrue(pripominkaNabizena(zkusebni = false, exportDostupny = true))
        assertFalse(pripominkaNabizena(zkusebni = true, exportDostupny = true))
        assertFalse(pripominkaNabizena(zkusebni = false, exportDostupny = false))
    }

    private fun ui(vararg pruhy: PruhProdeje, karta: KartaProdeje? = null) =
        ProdejUiState(pripravenost = Pripravenost(karta, pruhy.toList()))

    private fun fronta(
        blokace: Blokace? = null,
        odmitnute: Int = 0,
        po24h: Int = 0,
        po48h: Int = 0,
        opakovana8: Int = 0,
    ) = PruhProdeje.Fronta(blokace, odmitnute, po24h, po48h, opakovana8)

    private fun certifikat(pasmo: PasmoCertifikatu) = PruhProdeje.Certifikat(KonecCertifikatu(pasmo, 1_800_000_000))

    private fun upozorneni(u: UpozorneniPriOtevreni) = ui(PruhProdeje.Upozorneni(u))

    @Test
    fun neskryvajiPripominku() {
        val ok = PruhKlice.SKRYTO
        assertTrue(pripominkaNerusi(ui(), ok))
        // odmítnuté tržby a odložená databáze trvají: pruh by zmizel navždy
        assertTrue(pripominkaNerusi(ui(fronta(odmitnute = 2)), ok))
        assertTrue(pripominkaNerusi(upozorneni(UpozorneniPriOtevreni.OdlozeneDb(listOf("x.db"))), ok))
        assertTrue(pripominkaNerusi(ui(fronta(po24h = 2)), ok))
        assertTrue(pripominkaNerusi(upozorneni(UpozorneniPriOtevreni.PrerusenePokusy(1)), ok))
        assertTrue(pripominkaNerusi(ui(), PruhKlice.NEZJISTENO))
    }

    @Test
    fun kritickaKartaNeboPruhMaPrednost() {
        val ok = PruhKlice.SKRYTO
        assertFalse(pripominkaNerusi(ProdejUiState(), ok), "během načítání nic")
        assertFalse(pripominkaNerusi(ui(karta = KartaProdeje.ZARIZENI_CEKA), ok))
        assertFalse(pripominkaNerusi(ui(fronta(blokace = Blokace.EIC)), ok))
        assertFalse(pripominkaNerusi(ui(fronta(po48h = 1)), ok))
        assertFalse(pripominkaNerusi(ui(fronta(opakovana8 = 1)), ok))
        assertFalse(pripominkaNerusi(ui(PruhProdeje.Aktualizace), ok))
        assertFalse(pripominkaNerusi(ui(PruhProdeje.CasKriticke(600, NapovedaCasu.Zadna)), ok))
        assertFalse(pripominkaNerusi(ui(PruhProdeje.CasVarovani(600, NapovedaCasu.Zadna)), ok))
        assertFalse(pripominkaNerusi(upozorneni(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false)), ok))
        assertFalse(pripominkaNerusi(ui(), PruhKlice.KLIC_CHYBI))
        assertFalse(pripominkaNerusi(ui(), PruhKlice.BEZ_CERTIFIKATU))

        val karta = KartaCasuUi(DuvodNeverohodnehoCasu.entries.first(), lzePotvrdit = true)
        assertFalse(pripominkaNerusi(ui().copy(cas = PotvrzeniCasuUi(karta = karta)), ok))
        val hotovost = PripominkaHotovosti(Halere(10_000), Halere(36_000))
        assertFalse(pripominkaNerusi(ui().copy(pripominkaHotovosti = hotovost), ok))

        val stavy = listOf(
            StavProdeje.Selhal(ProdejVysledek.JenOvereni),
            StavProdeje.Nejasny(),
            StavProdeje.Hotovo(HotovaTrzba(TrzbaId(1), "2710000001", 1_800_000_000), dohledana = false),
        )
        stavy.forEach { assertFalse(pripominkaNerusi(ui().copy(stavProdeje = it), ok), it.toString()) }
    }

    @Test
    fun sNeprazdnymKosikemSeNeukaze() {
        val radek = RadekKosiku("Med", 1, Halere(100))
        assertFalse(pripominkaNerusi(ui().copy(kosik = listOf(radek)), PruhKlice.SKRYTO))
        assertFalse(pripominkaNerusi(ui().copy(celkem = Halere(100)), PruhKlice.SKRYTO))
    }

    @Test
    fun uzaverkySkryjeJenNedostupnaDatabazeAOverovaciRezim() {
        assertTrue(uzaverkyVidet(ExportUiState(nacita = false)))
        assertTrue(uzaverkyVidet(ExportUiState(nacita = false, chyba = ChybaNacteniExportu.CHYBA)))
        assertFalse(uzaverkyVidet(ExportUiState(nacita = false, chyba = ChybaNacteniExportu.CEKA_NA_DB)))
        assertFalse(uzaverkyVidet(ExportUiState(nacita = false, chyba = ChybaNacteniExportu.JEN_OVERENI)))
        assertFalse(uzaverkyVidet(ExportUiState()))
    }
}
