package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ParametryQr
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.jadro.qrRezervace
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.pozadi.StavPozadi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/45 kap. 3.5: kdy zkouška smí začít a co je o ostré evidenci nutné říct předem. */
@OptIn(ExperimentalCoroutinesApi::class, JenProTesty::class)
class VstupZkouskyTest {
    private class FakePrepinac : PrepinacZkousky {
        override val dostupny = true
        override val znacka = MutableStateFlow(StavZnacky.NENI)
        override val nezacala = MutableStateFlow(false)
        val otevreni = mutableListOf<Pair<Boolean, Any?>>()
        var vysledek = VysledekOtevreni.OTEVRENA
        var brana: CompletableDeferred<Unit>? = null

        override suspend fun otevri(nova: Boolean, kontext: Any?): VysledekOtevreni {
            otevreni += nova to kontext
            brana?.await()
            return vysledek
        }

        override suspend fun potvrdNavrat() = Unit
    }

    private class Sestava(
        val jadro: FakeJadro,
        val zdroj: FakeZdroj,
        val relace: ProdejRelace,
        val prepinac: FakePrepinac,
        val vm: VstupZkouskyViewModel,
    ) {
        val posudek: PosudekVstupu get() = vm.ui.value.posudek
        val zakaz: ZakazVstupu get() = assertIs<PosudekVstupu.Zakazano>(posudek).duvod

        /** Obsluha zaškrtne souhlas a ťukne na spuštění. */
        fun zkusSpustit() {
            vm.souhlas(true)
            vm.spust(null)
        }
    }

    /** Produkční soubory v ostrém úložišti; mimo iPhone bez ostrého provozu se na ně nikdo neptá. */
    private var soubory: SouboryProdukce = SouboryProdukce { error("dotaz na soubory") }

    private fun TestScope.sestava(stav: StavJadra? = null, priprav: FakeJadro.() -> Unit = {}): Sestava {
        val jadro = FakeJadro().apply(priprav)
        val zdroj = FakeZdroj(stav ?: StavJadra.Otevreno(jadro))
        val relace = ProdejRelace(zdroj, backgroundScope)
        val prepinac = FakePrepinac()
        return Sestava(jadro, zdroj, relace, prepinac, VstupZkouskyViewModel(zdroj, relace, prepinac, soubory))
    }

    private fun FakeJadro.fronta(zmen: StavFronty.() -> StavFronty) {
        fronta.stavFlow.value = fronta.stavFlow.value.zmen()
    }

    private fun Sestava.overNepusti(duvod: ZakazVstupu) {
        assertEquals(duvod, zakaz)
        zkusSpustit()
        assertFalse(vm.ui.value.lzeSpustit)
        assertEquals(emptyList(), prepinac.otevreni)
    }

    // --- QR ---

    @Test
    fun otevrenaQrNepustiAUkazeJejiCislo() = testVm {
        sestava { prodej.rezervace = qrRezervace("2710000042") }.overNepusti(ZakazVstupu.OtevrenaQr("2710000042"))
    }

    @Test
    fun nedoresenaQrNepusti() = testVm {
        val propadla = UpozorneniPriOtevreni.PropadlaQrPoRestartu("2710000002", 1, 10_000, 10_000)
        val poObnove = UpozorneniPriOtevreni.ZaplacenaQrPoObnove("2810000001", 10_000, 1)
        for (u in listOf(propadla, poObnove)) {
            sestava { upozorneniFlow.value = listOf(UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu, u) }
                .overNepusti(ZakazVstupu.NedoresenaQr)
        }
    }

    @Test
    fun necitelnaQrNepusti() = testVm {
        val chyby = listOf(ProdejVysledek.Chyba("X"), ProdejVysledek.DbNedostupna(ZdraviDb.OK))
        chyby.forEach { ch -> sestava { prodej.otevrenaVynucena = ch }.overNepusti(ZakazVstupu.QrNezjistena) }
    }

    @Test
    fun poVyrizeniQrSeVstupSamUvolni() = testVm {
        val s = sestava { prodej.rezervace = qrRezervace("2710000042") }
        s.relace.zrusQr("2710000042")
        assertEquals(PosudekVstupu.Povoleno(zalozena = true), s.posudek)

        val poObnove = UpozorneniPriOtevreni.ZaplacenaQrPoObnove("2810000001", 10_000, 1)
        s.jadro.upozorneniFlow.value = listOf(poObnove)
        assertEquals(ZakazVstupu.NedoresenaQr, s.zakaz)
        s.jadro.upozorneniFlow.value = emptyList()
        assertEquals(PosudekVstupu.Povoleno(zalozena = true), s.posudek)
    }

    /** Upozornění, která o penězích zákazníka nic neříkají, zkoušku nebrzdí. */
    @Test
    fun jinaUpozorneniNevadi() = testVm {
        val s = sestava {
            upozorneniFlow.value =
                listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("x")), UpozorneniPriOtevreni.PrerusenePokusy(2))
        }
        assertEquals(PosudekVstupu.Povoleno(zalozena = true), s.posudek)
    }

    // --- rozdělaný prodej ---

    @Test
    fun ukladanyProdejNepustiAPoUlozeniAno() = testVm {
        val s = sestava { prodej.brana = CompletableDeferred() }
        s.relace.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertIs<StavProdeje.Probiha>(s.relace.stav.value)
        // posudek se nesmí zaseknout na zámku, který prodej drží
        s.overNepusti(ZakazVstupu.ProdejNejasny)

        s.jadro.prodej.brana!!.complete(Unit)
        runCurrent()
        assertEquals(PosudekVstupu.Povoleno(zalozena = true), s.posudek)
    }

    @Test
    fun neovereneUlozeniProdejeNepusti() = testVm {
        val s = sestava { prodej.vyjimkaPriProdeji = IllegalStateException("x") }
        s.relace.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertIs<StavProdeje.Nejasny>(s.relace.stav.value)
        s.overNepusti(ZakazVstupu.ProdejNejasny)
    }

    @Test
    fun vznikajiciQrNepustiBehemIPoRezervaci() = testVm {
        val s = sestava { prodej.branaQr = CompletableDeferred() }
        launch { s.relace.rezervujQr(listOf(polozka()), Halere(10_000), ParametryQr("CZ1", null, false)) }
        runCurrent()
        assertEquals(ZakazVstupu.ProdejNejasny, s.zakaz)
        s.jadro.prodej.branaQr!!.complete(Unit)
        runCurrent()
        s.overNepusti(ZakazVstupu.OtevrenaQr("2710000002"))
    }

    // --- evidence ---

    @Test
    fun nefunkcniEvidenceNepusti() = testVm {
        val neotevrena = StavJadra.Chyba(OtevreniVysledek.Poskozena("x", true))
        val priprava = listOf<FakeJadro.() -> Unit>(
            { zdraviFlow.value = ZdraviDb.POSKOZENA },
            { zdraviFlow.value = ZdraviDb.ZAVRENA },
            { cteniPokladny = CtenaPokladna.Nedostupna },
            // fronta se zavřela dřív, než se spočítala: „nic nečeká“ by byla nepravda
            {
                fronta {
                    copy(prepocteno = false, aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.CHYBA))
                }
            },
        )
        sestava(neotevrena).overNepusti(ZakazVstupu.EvidenceNebezi)
        priprava.forEach { sestava(priprav = it).overNepusti(ZakazVstupu.EvidenceNebezi) }
    }

    @Test
    fun poskozeniBehemPobytuNaObrazovceVstupZavre() = testVm {
        val s = sestava()
        s.vm.souhlas(true)
        assertTrue(s.vm.ui.value.lzeSpustit)
        s.jadro.zdraviFlow.value = ZdraviDb.POSKOZENA
        s.overNepusti(ZakazVstupu.EvidenceNebezi)
    }

    @Test
    fun neotevrenaNeboNespocitanaEvidenceCeka() = testVm {
        for (stav in listOf(StavJadra.Neotevreno, StavJadra.Otevira)) {
            val s = sestava(stav)
            s.zkusSpustit()
            assertEquals(PosudekVstupu.Zjistuji, s.posudek, "$stav")
            assertEquals(emptyList(), s.prepinac.otevreni)
        }

        val s = sestava { fronta { StavFronty.POCATECNI } }
        s.zkusSpustit()
        assertEquals(PosudekVstupu.Zjistuji, s.posudek)
        assertEquals(emptyList(), s.prepinac.otevreni)
        // po prvním přepočtu se ukáže skutečný počet
        s.jadro.fronta { StavFronty.POCATECNI.copy(prepocteno = true, cekajici = 4) }
        assertEquals(PosudekVstupu.Povoleno(zalozena = true, ceka = 4), s.posudek)
    }

    @Test
    fun bezOstrePokladnySeZkusitSmi() = testVm {
        assertEquals(PosudekVstupu.Povoleno(zalozena = false), sestava(StavJadra.ZadnaDb()).posudek)
        // databáze už vznikla, pokladna v ní ještě není; fronta bez pokladny nic neznamená
        val s = sestava {
            cteniPokladny = CtenaPokladna.Zadna
            fronta { StavFronty.POCATECNI }
        }
        assertEquals(PosudekVstupu.Povoleno(zalozena = false), s.posudek)
        s.zkusSpustit()
        assertEquals(1, s.prepinac.otevreni.size)
    }

    /** docs/56 kap. 6.1: verze bez ostrého provozu; po něm zbylé soubory a nejistota zkoušku nepustí. */
    @Test
    fun verzeBezOstrehoProvozuPustiJenBezProdukcnichSouboru() = testVm {
        val nepovolena = StavJadra.Chyba(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"))
        soubory = SouboryProdukce { false }
        val s = sestava(nepovolena)
        assertEquals(PosudekVstupu.Povoleno(zalozena = false), s.posudek)
        s.zkusSpustit()
        assertEquals(1, s.prepinac.otevreni.size)
        // jiná chyba evidence se na soubory neptá
        sestava(StavJadra.Chyba(OtevreniVysledek.NeocekavanaChyba("Jina"))).overNepusti(ZakazVstupu.EvidenceNebezi)
        for (jsou in listOf(true, null)) {
            soubory = SouboryProdukce { jsou }
            sestava(nepovolena).overNepusti(ZakazVstupu.EvidenceNebezi)
        }
    }

    @Test
    fun omezenePozadiSeSleduje() = testVm {
        val pozadi = object : StavPozadiPlatformy {
            override val stav = MutableStateFlow(StavPozadi.OMEZENE)
        }
        val zdroj = FakeZdroj(StavJadra.Otevreno(FakeJadro()))
        val relace = ProdejRelace(zdroj, backgroundScope)
        val vm = VstupZkouskyViewModel(zdroj, relace, FakePrepinac(), soubory, pozadi, vProcesu = true)
        assertTrue(vm.ui.value.pozadiOmezene && vm.ui.value.vProcesu)
        pozadi.stav.value = StavPozadi.DOSTUPNE
        assertFalse(vm.ui.value.pozadiOmezene)
    }

    // --- čekající a neodesílané tržby ---

    @Test
    fun cekajiciTrzbyNebrani() = testVm {
        for (aktivita in listOf(AktivitaFronty.Necinna, AktivitaFronty.Bezi)) {
            val s = sestava { fronta { copy(aktivni = aktivita, cekajici = 3) } }
            assertEquals(PosudekVstupu.Povoleno(zalozena = true, ceka = 3, neodesila = 0), s.posudek)
            s.zkusSpustit()
            assertEquals(1, s.prepinac.otevreni.size)
        }
    }

    @Test
    fun odmitnuteVarujiACekajiciSePocitajiZvlast() = testVm {
        val s = sestava { fronta { copy(cekajici = 3, odmitnute = 2) } }
        assertEquals(PosudekVstupu.Povoleno(zalozena = true, ceka = 3, neodesila = 2), s.posudek)
    }

    /** Na co upozorňuje pruh ostrého Prodeje, na to musí upozornit i vstup (ne „odesílají se dál“). */
    @Test
    fun dlouhoCekajiciVaruji() = testVm {
        val pripady = listOf<StavFronty.() -> StavFronty>(
            { copy(cekajici = 3, po24h = 2) },
            { copy(cekajici = 3, opakovana8 = 2) },
            { copy(cekajici = 3, vBudoucnosti = 2, po24h = 2) },
        )
        pripady.forEachIndexed { i, zmen ->
            val s = sestava { fronta { zmen() } }
            assertEquals(PosudekVstupu.Povoleno(zalozena = true, ceka = 3, neodesila = 2), s.posudek, "$i")
        }
    }

    @Test
    fun odlozenaDbVarujeJenVProdukci() = testVm {
        val odlozena = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("x")))
        val s = sestava {
            prostredi = EetEnvironment.PRODUKCE
            upozorneniFlow.value = odlozena
        }
        val p = assertIs<PosudekVstupu.Povoleno>(s.posudek)
        assertTrue(p.odlozeneDb && p.varovat)
    }

    @Test
    fun odlozenaDbBezPokladnyVarujeJenVProdukci() = testVm {
        // PRODUKČNÍ DB odložená, nová ještě není založená
        val bezDb = sestava(StavJadra.ZadnaDb(odlozene = true)).posudek
        assertEquals(PosudekVstupu.Povoleno(zalozena = false, odlozeneDb = true), bezDb)
        assertTrue(assertIs<PosudekVstupu.Povoleno>(bezDb).varovat)

        // DB otevřená v onboardingu, pokladna ještě není
        val odlozena = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("x")))
        for ((env, varuje) in listOf(EetEnvironment.PRODUKCE to true, EetEnvironment.PLAYGROUND to false)) {
            val s = sestava {
                prostredi = env
                cteniPokladny = CtenaPokladna.Zadna
                fronta { StavFronty.POCATECNI }
                upozorneniFlow.value = odlozena
            }
            assertEquals(PosudekVstupu.Povoleno(zalozena = false, odlozeneDb = varuje), s.posudek, "$env")
        }
    }

    /** Co v ostré části zastaví prodej, to zakáže i zkoušku (zkouška nesmí nahradit nefunkční pokladnu). */
    @Test
    fun zastavenyProdejNepusti() = testVm {
        val priprava = listOf<FakeJadro.() -> Unit>(
            { rozhodnutiFlow.value = TestovaciTovarny.rozhodnutiZarizeni() },
            { upozorneniFlow.value = listOf(UpozorneniPriOtevreni.TrezorNedostupny(1, blokuje = true)) },
            { upozorneniFlow.value = listOf(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = true)) },
            { fronta { copy(blokace = setOf(Blokace.PROSTREDI_NEPOVOLENO)) } },
        ) + DuvodNeaktivity.entries.map { d -> { fronta { copy(aktivni = AktivitaFronty.Neaktivni(d)) } } }
        priprava.forEach { sestava(priprav = it).overNepusti(ZakazVstupu.EvidenceNebezi) }
    }

    @Test
    fun zastaveneOdesilaniVarujeNaVsechnyNeodeslane() = testVm {
        val zastavene = (Blokace.entries - Blokace.PROSTREDI_NEPOVOLENO)
            .map<_, StavFronty.() -> StavFronty> { b -> { copy(blokace = setOf(b)) } }
        zastavene.forEachIndexed { i, zastav ->
            val s = sestava { fronta { copy(cekajici = 3, odmitnute = 2).zastav() } }
            assertEquals(PosudekVstupu.Povoleno(zalozena = true, ceka = 0, neodesila = 5), s.posudek, "$i")
            // varování nezakazuje: [Přesto vyzkoušet]
            s.zkusSpustit()
            assertEquals(1, s.prepinac.otevreni.size, "$i")
        }
    }

    // --- spuštění ---

    @Test
    fun bezSouhlasuSeNicNespusti() = testVm {
        val s = sestava()
        s.vm.spust(null)
        s.vm.souhlas(true)
        s.vm.souhlas(false)
        s.vm.spust(null)
        assertEquals(emptyList(), s.prepinac.otevreni)
    }

    @Test
    fun vstupVzdyZacinaNovouZkouskou() = testVm {
        val s = sestava()
        val kontext = Any()
        s.vm.souhlas(true)
        s.vm.spust(kontext)
        assertEquals(listOf<Pair<Boolean, Any?>>(true to kontext), s.prepinac.otevreni)
        assertNull(s.vm.ui.value.chyba)
        assertFalse(s.vm.ui.value.prace)
    }

    /** Obrazovka ještě ukazuje „smí se“, skutečnost je už jiná a žádný tok to neohlásil. */
    @Test
    fun zmenaTesnePredSpustenimOtevreniZabrani() = testVm {
        val zmeny = listOf<Pair<ZakazVstupu, FakeJadro.() -> Unit>>(
            ZakazVstupu.OtevrenaQr("2710000042") to { prodej.rezervace = qrRezervace("2710000042") },
            ZakazVstupu.QrNezjistena to { prodej.otevrenaVynucena = ProdejVysledek.Chyba("X") },
            ZakazVstupu.EvidenceNebezi to { cteniPokladny = CtenaPokladna.Nedostupna },
        )
        for ((duvod, zmen) in zmeny) {
            val s = sestava()
            s.vm.souhlas(true)
            s.jadro.zmen()
            assertTrue(s.vm.ui.value.lzeSpustit, "$duvod")

            s.vm.spust(null)

            assertEquals(emptyList(), s.prepinac.otevreni, "$duvod")
            assertEquals(duvod, s.zakaz)
            assertFalse(s.vm.ui.value.prace)
        }
    }

    @Test
    fun dvojiTuknutiOtevreJednou() = testVm {
        val s = sestava()
        s.prepinac.brana = CompletableDeferred()
        s.zkusSpustit()
        assertTrue(s.vm.ui.value.prace)
        s.vm.spust(null)
        s.prepinac.brana!!.complete(Unit)
        assertEquals(1, s.prepinac.otevreni.size)
        assertFalse(s.vm.ui.value.prace)
    }

    @Test
    fun neuspechSeUkazeAJdeZopakovat() = testVm {
        for (v in VysledekOtevreni.entries - VysledekOtevreni.OTEVRENA) {
            val s = sestava()
            s.prepinac.vysledek = v
            s.zkusSpustit()
            assertEquals(v, s.vm.ui.value.chyba)
            assertTrue(s.vm.ui.value.lzeSpustit, "$v")

            s.prepinac.vysledek = VysledekOtevreni.OTEVRENA
            s.vm.spust(null)
            assertNull(s.vm.ui.value.chyba)
            assertEquals(2, s.prepinac.otevreni.size)
        }
    }

    @Test
    fun navratNaObrazovkuPosoudiZnovuAZahodiChybu() = testVm {
        val s = sestava()
        s.prepinac.vysledek = VysledekOtevreni.NESPUSTENO
        s.zkusSpustit()
        s.jadro.prodej.rezervace = qrRezervace("2710000042")

        s.vm.obnov()

        assertNull(s.vm.ui.value.chyba)
        assertEquals(ZakazVstupu.OtevrenaQr("2710000042"), s.zakaz)
    }
}
