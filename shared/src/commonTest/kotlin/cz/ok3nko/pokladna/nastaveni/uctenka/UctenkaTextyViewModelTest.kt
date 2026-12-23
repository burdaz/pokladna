package cz.ok3nko.pokladna.nastaveni.uctenka

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.uctenka.ChybaVzhledu
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testVm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UctenkaTextyViewModelTest {
    private val vzor = TextyVzoru(
        texty = testTextyUctenky().copy(testovaciProstredi = "VZOR – NENÍ DOKLAD", eetCeka = "EET: VZOR"),
        prodejce = "Název prodejce",
        adresa = "Adresa prodejce",
        polozka1 = "Ukázková položka A",
        polozka2 = "Ukázková položka B",
    )

    private fun sestav(j: FakeJadro = FakeJadro(), texty: suspend () -> TextyVzoru = { vzor }) =
        UctenkaTextyViewModel(FakeZdroj(j), texty, hodiny = { CAS }) to j

    private fun UctenkaTextyViewModel.prvni() = stav.value.odstavce.first().id

    private fun UctenkaTextyViewModel.napis(text: String): Int {
        pridej()
        val id = stav.value.odstavce.last().id
        zmenText(id, text)
        return id
    }

    private fun Uctenka.texty(): List<String> = radky.mapNotNull {
        when (it) {
            is Radek.Text -> it.text
            is Radek.Upozorneni -> it.text
            is Radek.Nadpis -> it.text
            else -> null
        }
    }

    // ---------------------------------------------------------------- načtení

    @Test
    fun predvyplniUlozenyTextBezZmeny() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(
            listOf(OdstavecTextu("Zapsán v živnostenském rejstříku", VelikostTextu.S, true, Zarovnani.VLEVO)),
        )
        val (vm, _) = sestav(j)
        val s = vm.stav.value
        assertEquals(FazeEditoru.EDITACE, s.faze)
        assertEquals(1, s.odstavce.size)
        assertEquals("Zapsán v živnostenském rejstříku", s.odstavce[0].text)
        assertEquals(VelikostTextu.S, s.odstavce[0].velikost)
        assertTrue(s.odstavce[0].tucne)
        assertEquals(Zarovnani.VLEVO, s.odstavce[0].zarovnani)
        assertFalse(s.zmeneno)
        assertFalse(s.lzeUlozit)
        assertFalse(s.poskozeno)
    }

    @Test
    fun cekaNaOtevreniEvidence() = testVm {
        val zdroj = FakeZdroj()
        val j = FakeJadro()
        val vm = UctenkaTextyViewModel(zdroj, { vzor }, hodiny = { CAS })
        assertEquals(FazeEditoru.NACITANI, vm.stav.value.faze)
        assertEquals(0, j.vzhledUctenky.pocetCteni)
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertEquals(FazeEditoru.EDITACE, vm.stav.value.faze)
        assertEquals(1, j.vzhledUctenky.pocetCteni)
    }

    @Test
    fun poskozenyTextUkazeUpozorneniAPoUlozeniMizi() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(emptyList(), poskozeno = true)
        val (vm, _) = sestav(j)
        assertTrue(vm.stav.value.poskozeno)
        assertTrue(vm.stav.value.odstavce.isEmpty())
        vm.napis("Nový text")
        vm.uloz()
        assertEquals(VysledekUlozeniTextu.ULOZENO, vm.stav.value.vysledek)
        assertFalse(vm.stav.value.poskozeno)
    }

    @Test
    fun selhaniCteniNabidneZkusitZnovu() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.cteni = VysledekVzhledu.DbNedostupna(ZdraviDb.ZAVRENA)
        val (vm, _) = sestav(j)
        assertEquals(FazeEditoru.NACTENI_SELHALO, vm.stav.value.faze)
        assertFalse(vm.stav.value.lzePridat)
        j.vzhledUctenky.cteni = null
        vm.nacti()
        assertEquals(FazeEditoru.EDITACE, vm.stav.value.faze)
    }

    @Test
    fun vyjimkaPriCteniNeshodiEditor() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.vyjimka = IllegalStateException("čtení")
        val (vm, _) = sestav(j)
        assertEquals(FazeEditoru.NACTENI_SELHALO, vm.stav.value.faze)
        j.vzhledUctenky.vyjimka = null
        vm.nacti()
        assertEquals(FazeEditoru.EDITACE, vm.stav.value.faze)
    }

    // ---------------------------------------------------------------- úpravy a limity

    @Test
    fun novyOdstavecJeMNetucneNaStred() = testVm {
        val (vm, _) = sestav()
        vm.pridej()
        val o = vm.stav.value.odstavce.single()
        assertEquals(VelikostTextu.M, o.velikost)
        assertFalse(o.tucne)
        assertEquals(Zarovnani.STRED, o.zarovnani)
        assertEquals(o.id, vm.stav.value.fokusId)
        vm.fokusPrevzat()
        assertNull(vm.stav.value.fokusId)
    }

    @Test
    fun pridaniJeOmezenoNaOsmOdstavcu() = testVm {
        val (vm, _) = sestav()
        repeat(UctenkaTextyUiState.MAX_ODSTAVCU) { vm.pridej() }
        assertEquals(8, vm.stav.value.odstavce.size)
        assertFalse(vm.stav.value.lzePridat)
        vm.pridej()
        assertEquals(8, vm.stav.value.odstavce.size)
    }

    @Test
    fun upravaVelikostiTucnehoZarovnaniAMazani() = testVm {
        val (vm, _) = sestav()
        val a = vm.napis("A")
        val b = vm.napis("B")
        vm.zmenVelikost(a, VelikostTextu.L)
        vm.zmenTucne(a, true)
        vm.zmenZarovnani(a, Zarovnani.VPRAVO)
        val o = vm.stav.value.odstavce.first { it.id == a }
        assertEquals(VelikostTextu.L, o.velikost)
        assertTrue(o.tucne)
        assertEquals(Zarovnani.VPRAVO, o.zarovnani)
        vm.smaz(b)
        assertEquals(listOf(a), vm.stav.value.odstavce.map { it.id })
    }

    @Test
    fun pocitadloRadkuARadkyPrekrocenyLimit() = testVm {
        val (vm, _) = sestav()
        val a = vm.napis("a".repeat(200))
        vm.zmenVelikost(a, VelikostTextu.L)
        assertEquals(10, vm.stav.value.radku)
        assertTrue(vm.stav.value.lzeUlozit)
        val b = vm.napis("b".repeat(200))
        vm.zmenVelikost(b, VelikostTextu.L)
        val s = vm.stav.value
        assertEquals(20, s.radku)
        assertTrue(s.prekrocenRadku)
        assertFalse(s.prekrocenZnaku)
        assertFalse(s.lzeUlozit)
        vm.smaz(b)
        assertTrue(vm.stav.value.lzeUlozit)
    }

    @Test
    fun prekroceniPoctuZnakuCelkem() = testVm {
        val (vm, _) = sestav()
        repeat(3) { vm.napis("c".repeat(200)) }
        vm.stav.value.odstavce.forEach { vm.zmenVelikost(it.id, VelikostTextu.S) }
        val s = vm.stav.value
        assertEquals(600, s.znaku)
        assertTrue(s.prekrocenZnaku)
        assertFalse(s.prekrocenRadku)
        assertFalse(s.lzeUlozit)
    }

    @Test
    fun prilisDlouhyOdstavecMaChybuUKarty() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("d".repeat(201))
        assertEquals(listOf<ChybaOdstavceUi>(ChybaOdstavceUi.Dlouhy), vm.stav.value.chyby[id])
        assertFalse(vm.stav.value.lzeUlozit)
        vm.zmenText(id, "d".repeat(200))
        assertTrue(vm.stav.value.chyby.isEmpty())
    }

    @Test
    fun obrovskyVstupSeOrizneNaStrop() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("e".repeat(50_000))
        assertEquals(2_000, vm.stav.value.odstavce.first { it.id == id }.text.length)
        assertFalse(vm.stav.value.lzeUlozit)
    }

    // ---------------------------------------------------------------- chyby znaků

    @Test
    fun znakMimoSaduMaPoziciAZnak() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("A\uD83D\uDE00B")
        val chyby = vm.stav.value.chyby[id]
        assertEquals(listOf<ChybaOdstavceUi>(ChybaOdstavceUi.ZnakMimoSadu(2, "\uD83D\uDE00")), chyby)
        assertFalse(vm.stav.value.lzeUlozit)
    }

    @Test
    fun kombinujiciZnakMaVlastniChybu() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("Cafe\u0301")
        assertEquals(listOf<ChybaOdstavceUi>(ChybaOdstavceUi.KombinujiciZnak(5)), vm.stav.value.chyby[id])
        assertFalse(vm.stav.value.lzeUlozit)
    }

    @Test
    fun chybaSeZobrazujeUSpravnehoOdstavceAPoOpraveMizi() = testVm {
        val (vm, _) = sestav()
        val dobry = vm.napis("Dobrý text")
        val spatny = vm.napis("Špatný §\u200B")
        assertNull(vm.stav.value.chyby[dobry])
        assertEquals(1, vm.stav.value.chyby[spatny]?.size)
        vm.zmenText(spatny, "Špatný §")
        assertTrue(vm.stav.value.chyby.isEmpty())
    }

    // ---------------------------------------------------------------- uložení

    @Test
    fun ulozeniPosleNormalizovaneOdstavceAZhasneZmenu() = testVm {
        val (vm, j) = sestav()
        val id = vm.napis("  Děkujeme  \r\n za nákup  ")
        vm.zmenVelikost(id, VelikostTextu.L)
        vm.zmenTucne(id, true)
        vm.napis("   ")
        assertTrue(vm.stav.value.lzeUlozit)
        vm.uloz()
        assertEquals(
            listOf(listOf(OdstavecTextu("Děkujeme\n za nákup", VelikostTextu.L, true, Zarovnani.STRED))),
            j.vzhledUctenky.ulozene,
        )
        val s = vm.stav.value
        assertEquals(VysledekUlozeniTextu.ULOZENO, s.vysledek)
        assertFalse(s.zmeneno)
        assertFalse(s.uklada)
        assertEquals(1, s.odstavce.size, "prázdný odstavec se při uložení vypustí")
        assertEquals("Děkujeme\n za nákup", s.odstavce[0].text)
    }

    @Test
    fun bezZmenyNeboSChybouSeNeulozi() = testVm {
        val (vm, j) = sestav()
        vm.uloz()
        assertTrue(j.vzhledUctenky.ulozene.isEmpty())
        vm.napis("Nesmí \u0000projít")
        vm.uloz()
        assertTrue(j.vzhledUctenky.ulozene.isEmpty())
        assertNull(vm.stav.value.vysledek)
    }

    @Test
    fun smazaniVsehoUlozivyslovnePrazdnyKonec() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(listOf(OdstavecTextu("Starý text")))
        val (vm, _) = sestav(j)
        vm.smaz(vm.prvni())
        assertTrue(vm.stav.value.zmeneno)
        vm.uloz()
        assertEquals(listOf(emptyList()), j.vzhledUctenky.ulozene)
        assertFalse(vm.stav.value.zmeneno)
    }

    @Test
    fun vysledkyUlozeniJsouRozlisene() = testVm {
        val j = FakeJadro()
        val (vm, _) = sestav(j)
        vm.napis("Text")
        val ocekavane = listOf(
            VysledekVzhledu.JenOvereni to VysledekUlozeniTextu.JEN_OVERENI,
            VysledekVzhledu.DbNedostupna(ZdraviDb.POSKOZENA) to VysledekUlozeniTextu.DB_NEDOSTUPNA,
            VysledekVzhledu.Chyba("SQLiteException") to VysledekUlozeniTextu.CHYBA,
            VysledekVzhledu.NeplatneUdaje(listOf(ChybaVzhledu.PrilisZnaku(500))) to VysledekUlozeniTextu.NEPLATNE_UDAJE,
        )
        for ((core, ui) in ocekavane) {
            j.vzhledUctenky.ulozVysledek = core
            vm.uloz()
            assertEquals(ui, vm.stav.value.vysledek, core.toString())
            assertTrue(vm.stav.value.zmeneno, "po neúspěchu zůstávají změny: $core")
            assertFalse(vm.stav.value.uklada)
            assertTrue(vm.stav.value.lzeUlozit, "dá se zkusit znovu: $core")
        }
    }

    @Test
    fun neplatneUdajeZCoreSePrepisouNaOdstavce() = testVm {
        val j = FakeJadro()
        val (vm, _) = sestav(j)
        val id = vm.napis("Text")
        j.vzhledUctenky.ulozVysledek = VysledekVzhledu.NeplatneUdaje(listOf(ChybaVzhledu.OdstavecDlouhy(0)))
        vm.uloz()
        assertEquals(listOf<ChybaOdstavceUi>(ChybaOdstavceUi.Dlouhy), vm.stav.value.chyby[id])
        assertFalse(vm.stav.value.lzeUlozit)
    }

    @Test
    fun vyjimkaPriUlozeniNeshodiEditorADaSeZopakovat() = testVm {
        val (vm, j) = sestav()
        vm.napis("Text")
        j.vzhledUctenky.vyjimka = IllegalStateException("zápis")
        vm.uloz()
        assertEquals(VysledekUlozeniTextu.CHYBA, vm.stav.value.vysledek)
        assertFalse(vm.stav.value.uklada)
        j.vzhledUctenky.vyjimka = null
        vm.uloz()
        assertEquals(VysledekUlozeniTextu.ULOZENO, vm.stav.value.vysledek)
    }

    @Test
    fun poUpraveSeVysledekUlozeniSchova() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("Text")
        vm.uloz()
        assertNotNull(vm.stav.value.vysledek)
        vm.zmenText(id, "Jiný text")
        assertNull(vm.stav.value.vysledek)
    }

    // ---------------------------------------------------------------- neuložené změny

    @Test
    fun odchodBezeZmenyZavreEditorHned() = testVm {
        val (vm, _) = sestav()
        vm.pozadavekZpet()
        assertTrue(vm.stav.value.odejit)
        assertFalse(vm.stav.value.dialogOdchodu)
    }

    @Test
    fun odchodSeZmenouSeZeptaAZahozeniOdejde() = testVm {
        val (vm, j) = sestav()
        vm.napis("Rozpracované")
        vm.pozadavekZpet()
        assertTrue(vm.stav.value.dialogOdchodu)
        assertFalse(vm.stav.value.odejit)
        vm.zrusOdchod()
        assertFalse(vm.stav.value.dialogOdchodu)
        assertFalse(vm.stav.value.odejit)
        vm.pozadavekZpet()
        vm.zahodZmeny()
        assertTrue(vm.stav.value.odejit)
        assertTrue(j.vzhledUctenky.ulozene.isEmpty(), "zahození nic neukládá")
    }

    @Test
    fun navratKPuvodnimuTextuZmenuZhasne() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(listOf(OdstavecTextu("Původní")))
        val (vm, _) = sestav(j)
        val id = vm.prvni()
        vm.zmenText(id, "Jiný")
        assertTrue(vm.stav.value.zmeneno)
        vm.zmenText(id, "Původní")
        assertFalse(vm.stav.value.zmeneno)
        vm.zmenTucne(id, true)
        assertTrue(vm.stav.value.zmeneno)
    }

    @Test
    fun poNeuspesnemUlozeniSeOdchodDalHlidaZmeny() = testVm {
        val (vm, j) = sestav()
        vm.napis("Text")
        j.vzhledUctenky.ulozVysledek = VysledekVzhledu.JenOvereni
        vm.uloz()
        vm.pozadavekZpet()
        assertTrue(vm.stav.value.dialogOdchodu, "nic se neuložilo, ptá se")
        assertFalse(vm.stav.value.odejit)
    }

    @Test
    fun toStringStavuNeobsahujeTextOdstavcu() = testVm {
        val (vm, _) = sestav()
        vm.napis("Soukromý telefon 777 123 456")
        val s = vm.stav.value
        assertFalse(s.toString().contains("777"))
        assertFalse(s.odstavce.first().toString().contains("777"))
    }

    // ---------------------------------------------------------------- náhled VZOR

    @Test
    fun nahledMaVzorUpozorneniNahoreIDoleACisloVzor() = testVm {
        val (vm, _) = sestav()
        val radky = checkNotNull(vm.stav.value.nahled).radky
        assertEquals("VZOR – NENÍ DOKLAD", (radky.first() as Radek.Upozorneni).text)
        assertEquals("VZOR – NENÍ DOKLAD", (radky.last() as Radek.Upozorneni).text)
        val doklad = radky.filterIsInstance<Radek.Hodnota>().first { it.popis.startsWith("Doklad") }
        assertEquals("Doklad č. VZOR", doklad.popis)
        assertFalse(Regex("""\d{10}""").containsMatchIn(doklad.popis), "číslo mimo tvar RRZNNNNNNN")
        assertTrue("EET: VZOR" in vm.stav.value.nahled!!.texty())
    }

    @Test
    fun nahledObsahujeAktualniProdejceARozpracovanyTextSOddelovaci() = testVm {
        val (vm, _) = sestav()
        vm.napis("Neuložená věta")
        val radky = checkNotNull(vm.stav.value.nahled).radky
        assertEquals("Jan Novák", radky.filterIsInstance<Radek.Nadpis>().single().text)
        assertTrue("Neuložená věta" in vm.stav.value.nahled!!.texty())
        val i = radky.indexOfFirst { it is Radek.Text && it.text == "Neuložená věta" }
        assertTrue(radky[i - 1] === Radek.Oddelovac && radky[i + 1] === Radek.Oddelovac, "text je mezi oddělovači")
    }

    @Test
    fun nahledSeObnovujeSTextemANevadiMuChyba() = testVm {
        val (vm, _) = sestav()
        val id = vm.napis("První")
        assertTrue("První" in vm.stav.value.nahled!!.texty())
        vm.zmenText(id, "Druhý \uD83D\uDE00")
        assertTrue(vm.stav.value.chyby.isNotEmpty())
        assertTrue("Druhý \uD83D\uDE00" in vm.stav.value.nahled!!.texty(), "náhled ukáže, co je v poli")
        vm.smaz(id)
        assertTrue(vm.stav.value.nahled!!.texty().none { it.startsWith("Druhý") })
    }

    @Test
    fun nahledNicNezapisujeAniNevydavaUctenku() = testVm {
        val (vm, j) = sestav()
        val id = vm.napis("Text")
        vm.zmenTucne(id, true)
        vm.zmenVelikost(id, VelikostTextu.L)
        vm.smaz(id)
        assertTrue(j.uctenky.vydaniVolani.isEmpty(), "žádné vydání účtenky")
        assertEquals(0, j.uctenky.pocetPripravit)
        assertTrue(j.vzhledUctenky.ulozene.isEmpty(), "bez výslovného Uložit se nic neukládá")
        assertTrue(j.nastaveni.ulozene.isEmpty(), "prodejce se jen čte")
    }

    @Test
    fun bezUdajuProdejceNahledPouzijeNahradniAChybaTextuNevadi() = testVm {
        val j = FakeJadro()
        j.nastaveni.udaje = null
        val (vm, _) = sestav(j)
        val nadpis = checkNotNull(vm.stav.value.nahled).radky.filterIsInstance<Radek.Nadpis>().single()
        assertEquals("Název prodejce", nadpis.text)
        val (vm2, _) = sestav(texty = { error("resources") })
        assertEquals(FazeEditoru.EDITACE, vm2.stav.value.faze)
        assertNull(vm2.stav.value.nahled)
        vm2.napis("Text")
        assertTrue(vm2.stav.value.lzeUlozit)
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
