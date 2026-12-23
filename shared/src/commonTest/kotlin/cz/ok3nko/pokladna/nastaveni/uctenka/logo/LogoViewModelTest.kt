package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.TestoveUmisteni
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Řízený dekodér: vrací [vysledek], případně čeká na [brana]; počítá volání. */
private class FakeDekoder(var podporovanoHodnota: Boolean = true) : DekoderObrazku {
    var vysledek: VysledekDekodovani = ukazkovyVysledek()
    var vyjimka: Throwable? = null
    var brana: CompletableDeferred<Unit>? = null
    var pocet = 0
    var poslednich: Int? = null

    override val podporovano: Boolean get() = podporovanoHodnota

    override suspend fun dekoduj(bajty: ByteArray): VysledekDekodovani {
        pocet++
        poslednich = bajty.size
        brana?.await()
        vyjimka?.let { throw it }
        return vysledek
    }
}

private const val SIRKA = 64
private const val VYSKA = 32

/** Jas s plynulým přechodem zleva doprava (0..252): práh Otsu i posuvník mění podíl černé. */
private fun prechod(): ByteArray = ByteArray(SIRKA * VYSKA) { i -> ((i % SIRKA) * 4).toByte() }

private fun ukazkovyVysledek(jas: ByteArray = prechod()) = VysledekDekodovani.Ok(SIRKA, VYSKA, jas)

private fun ulozene(): LogoUctenky = PrevodLoga.preved(prechod(), SIRKA, VYSKA, 20)

class LogoViewModelTest {
    private class Prostredi(val jadro: FakeJadro, val dekoder: FakeDekoder, val soubory: FakeSouboryExportu) {
        val vzhled get() = jadro.vzhledUctenky
    }

    private fun prostredi(
        logo: LogoUctenky? = null,
        podporovano: Boolean = true,
        poskozeneLogo: Boolean = false,
    ): Pair<LogoViewModel, Prostredi> {
        val j = FakeJadro()
        j.vzhledUctenky.vzhled = VzhledUctenky(emptyList(), logo = logo, poskozeneLogo = poskozeneLogo)
        val d = FakeDekoder(podporovano)
        val s = FakeSouboryExportu()
        s.cteni = { CteniSouboru.Ok(ByteArray(PAR_BAJTU)) }
        return LogoViewModel(FakeZdroj(j), d, s, Dispatchers.Main) to Prostredi(j, d, s)
    }

    private fun LogoViewModel.vyberSoubor() {
        vybrat()
        vybrano(TestoveUmisteni)
    }

    // ---------------------------------------------------------------- načtení

    @Test
    fun nacteUlozeneLogoPresneBity() = testVm {
        val logo = ulozene()
        val (vm, _) = prostredi(logo)
        val s = vm.stav.value
        assertEquals(FazeLogo.NECINNY, s.faze)
        assertEquals(logo, s.ulozene)
        assertEquals(logo, s.logoProVzor)
        assertTrue(s.podporovano)
        assertFalse(s.vUprave)
    }

    @Test
    fun bezLogaJeNecinnyAPrazdny() = testVm {
        val (vm, _) = prostredi()
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
        assertNull(vm.stav.value.ulozene)
        assertNull(vm.stav.value.logoProVzor)
    }

    @Test
    fun selhaniCteniNabidneZnovuAPoOpravePokracuje() = testVm {
        val j = FakeJadro()
        j.vzhledUctenky.cteni = VysledekVzhledu.DbNedostupna(ZdraviDb.ZAVRENA)
        val vm = LogoViewModel(FakeZdroj(j), FakeDekoder(), FakeSouboryExportu(), Dispatchers.Main)
        assertEquals(FazeLogo.NACTENI_SELHALO, vm.stav.value.faze)
        j.vzhledUctenky.cteni = null
        j.vzhledUctenky.vzhled = VzhledUctenky(emptyList(), logo = ulozene())
        vm.nacti()
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
        assertNotNull(vm.stav.value.ulozene)
    }

    @Test
    fun cekaNaOtevreniEvidence() = testVm {
        val zdroj = FakeZdroj()
        val vm = LogoViewModel(zdroj, FakeDekoder(), FakeSouboryExportu(), Dispatchers.Main)
        assertEquals(FazeLogo.NACITANI, vm.stav.value.faze)
        zdroj.stavFlow.value = StavJadra.Otevreno(FakeJadro())
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
    }

    @Test
    fun poskozeneLogoJdeOdebratAIBezPodporyVyberu() = testVm {
        for (podporovano in listOf(true, false)) {
            val (vm, p) = prostredi(podporovano = podporovano, poskozeneLogo = true)
            val s = vm.stav.value
            assertTrue(s.poskozeneLogo)
            assertNull(s.ulozene)
            assertTrue(s.lzeOdebrat)
            assertTrue(s.viditelna, "sekce zůstane, aby šlo logo odebrat")
            vm.odebrat()
            assertTrue(vm.stav.value.dialogOdebrat)
            vm.potvrdOdebrani()
            assertEquals(listOf<LogoUctenky?>(null), p.vzhled.ulozenaLoga)
            assertFalse(vm.stav.value.poskozeneLogo)
            assertEquals(VysledekLoga.ODEBRANO, vm.stav.value.vysledek)
        }
    }

    @Test
    fun sekceLogaJeSkrytaJenBezPodporyBezLogaABezPoskozeni() = testVm {
        assertFalse(prostredi(podporovano = false).first.stav.value.viditelna)
        assertTrue(prostredi(podporovano = true).first.stav.value.viditelna)
        assertTrue(prostredi(ulozene(), podporovano = false).first.stav.value.viditelna)
    }

    // ---------------------------------------------------------------- výběr a dekódování

    @Test
    fun vyberZrusenyVraciDoNecinneho() = testVm {
        val (vm, p) = prostredi()
        vm.vybrat()
        assertEquals(FazeLogo.VYBER, vm.stav.value.faze)
        vm.vybrano(null)
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
        assertEquals(0, p.soubory.pocetPrecti)
        assertEquals(0, p.dekoder.pocet)
    }

    @Test
    fun vyberZVyberuJdeZnovuPoZtraceneRotaci() = testVm {
        val (vm, _) = prostredi()
        vm.vybrat()
        vm.vybrat()
        assertEquals(FazeLogo.VYBER, vm.stav.value.faze)
    }

    @Test
    fun souborSeCtePodLimitemADekodovanyObrazekOtevreUpravu() = testVm {
        val (vm, p) = prostredi()
        vm.vyberSoubor()
        val s = vm.stav.value
        assertEquals(LIMIT_SOUBORU_LOGA, p.soubory.poslednLimit)
        assertEquals(PAR_BAJTU, p.dekoder.poslednich)
        assertEquals(FazeLogo.UPRAVA, s.faze)
        assertTrue(s.vUprave)
        assertEquals(0, s.tmavost)
        assertEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, 0), s.nahled)
        assertEquals(s.nahled, s.logoProVzor)
        assertTrue(p.vzhled.ulozenaLoga.isEmpty(), "Úprava nic nezapisuje")
    }

    @Test
    fun uUpravyJeLogoProVzorRozpracovaneAPoZahozeniUlozene() = testVm {
        val stare = ulozene()
        val (vm, _) = prostredi(stare)
        vm.vyberSoubor()
        assertTrue(vm.stav.value.logoProVzor != stare)
        vm.zahodUpravy()
        assertEquals(stare, vm.stav.value.logoProVzor)
    }

    @Test
    fun priliVelkySouborNevolaDekoder() = testVm {
        val (vm, p) = prostredi()
        p.soubory.cteni = { CteniSouboru.PrilisVelky }
        vm.vyberSoubor()
        assertEquals(FazeLogo.CHYBA, vm.stav.value.faze)
        assertEquals(ChybaLoga.PRILIS_VELKY_SOUBOR, vm.stav.value.chyba)
        assertEquals(0, p.dekoder.pocet)
    }

    @Test
    fun chybaCteniSouboruJePoskozeny() = testVm {
        val (vm, p) = prostredi()
        p.soubory.cteni = { CteniSouboru.Chyba("IOException") }
        vm.vyberSoubor()
        assertEquals(ChybaLoga.POSKOZENY, vm.stav.value.chyba)
        p.soubory.cteni = { CteniSouboru.NeplatnyCil }
        vm.potvrdChybu()
        vm.vyberSoubor()
        assertEquals(ChybaLoga.POSKOZENY, vm.stav.value.chyba)
        p.soubory.cteni = { throw IllegalStateException("x") }
        vm.potvrdChybu()
        vm.vyberSoubor()
        assertEquals(ChybaLoga.POSKOZENY, vm.stav.value.chyba)
    }

    @Test
    fun vsechnyVysledkyDekoderuMajiVlastniHlasku() = testVm {
        val ocekavani = listOf(
            VysledekDekodovani.NepodporovanyFormat to ChybaLoga.NEPODPOROVANY_FORMAT,
            VysledekDekodovani.PrilisVelkeRozmery to ChybaLoga.PRILIS_VELKE_ROZMERY,
            VysledekDekodovani.Poskozeny to ChybaLoga.POSKOZENY,
            VysledekDekodovani.CasVyprsel to ChybaLoga.CAS_VYPRSEL,
            VysledekDekodovani.Zaneprazdneno to ChybaLoga.ZANEPRAZDNENO,
        )
        for ((vysledek, chyba) in ocekavani) {
            val (vm, p) = prostredi()
            p.dekoder.vysledek = vysledek
            vm.vyberSoubor()
            assertEquals(FazeLogo.CHYBA, vm.stav.value.faze, "$vysledek")
            assertEquals(chyba, vm.stav.value.chyba)
            assertNull(vm.stav.value.nahled)
            vm.potvrdChybu()
            assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
            assertNull(vm.stav.value.chyba)
        }
    }

    @Test
    fun vyjimkaDekoderuJePoskozenyAZrusenaUlohaSeNechytne() = testVm {
        val (vm, p) = prostredi()
        p.dekoder.vyjimka = IllegalStateException("x")
        vm.vyberSoubor()
        assertEquals(ChybaLoga.POSKOZENY, vm.stav.value.chyba)
    }

    @Test
    fun zruseniBehemDekodovaniNenechaStavViset() = testVm {
        val (vm, p) = prostredi()
        p.dekoder.vyjimka = kotlin.coroutines.cancellation.CancellationException("odchod")
        vm.vyberSoubor()
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
        assertNull(vm.stav.value.nahled)
    }

    @Test
    fun dekoderMimoSmlouvuJePoskozeny() = testVm {
        val (vm, p) = prostredi()
        p.dekoder.vysledek = VysledekDekodovani.Ok(SIRKA, VYSKA, ByteArray(10))
        vm.vyberSoubor()
        assertEquals(ChybaLoga.POSKOZENY, vm.stav.value.chyba)
        p.dekoder.vysledek = VysledekDekodovani.Ok(2, 2, ByteArray(4))
        vm.potvrdChybu()
        vm.vyberSoubor()
        assertEquals(ChybaLoga.POSKOZENY, vm.stav.value.chyba)
    }

    @Test
    fun behemCteniADekodovaniSeDalsiVyberIgnoruje() = testVm {
        val (vm, p) = prostredi()
        p.dekoder.brana = CompletableDeferred()
        vm.vyberSoubor()
        assertEquals(FazeLogo.DEKODOVANI, vm.stav.value.faze)
        assertTrue(vm.stav.value.zaneprazdneno)
        vm.vybrat()
        vm.vybrano(TestoveUmisteni)
        vm.odebrat()
        assertEquals(1, p.dekoder.pocet)
        assertEquals(1, p.soubory.pocetPrecti)
        p.dekoder.brana!!.complete(Unit)
        assertEquals(FazeLogo.UPRAVA, vm.stav.value.faze)
    }

    @Test
    fun nepodporovanyDekoderVyberSkrytAleUlozeneLogoJdeOdebrat() = testVm {
        val (vm, p) = prostredi(ulozene(), podporovano = false)
        assertFalse(vm.stav.value.podporovano)
        assertNotNull(vm.stav.value.ulozene)
        vm.vybrat()
        vm.vybrano(TestoveUmisteni)
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
        assertEquals(0, p.soubory.pocetPrecti)
        vm.odebrat()
        vm.potvrdOdebrani()
        assertNull(vm.stav.value.ulozene)
        assertEquals(listOf<LogoUctenky?>(null), p.vzhled.ulozenaLoga)
    }

    // ---------------------------------------------------------------- úprava

    @Test
    fun posuvnikMeniBityAZachovavaPomerCerne() = testVm {
        val (vm, _) = prostredi()
        vm.vyberSoubor()
        val vychozi = vm.stav.value.nahled!!
        vm.zmenTmavost(40)
        val tmavsi = vm.stav.value.nahled!!
        vm.zmenTmavost(-40)
        val svetlejsi = vm.stav.value.nahled!!
        assertEquals(-40, vm.stav.value.tmavost)
        assertTrue(PrevodLoga.podilCerne(tmavsi) > PrevodLoga.podilCerne(vychozi))
        assertTrue(PrevodLoga.podilCerne(svetlejsi) < PrevodLoga.podilCerne(vychozi))
        assertEquals(PrevodLoga.preved(prechod(), SIRKA, VYSKA, -40), svetlejsi)
        vm.zmenTmavost(0)
        assertEquals(vychozi, vm.stav.value.nahled)
    }

    @Test
    fun tmavostSeOrezeNaRozsah() = testVm {
        val (vm, _) = prostredi()
        vm.vyberSoubor()
        vm.zmenTmavost(500)
        assertEquals(PrevodLoga.MAX_TMAVOST, vm.stav.value.tmavost)
        vm.zmenTmavost(-500)
        assertEquals(PrevodLoga.MIN_TMAVOST, vm.stav.value.tmavost)
    }

    @Test
    fun tmavostMimoUpravuNicNedela() = testVm {
        val (vm, _) = prostredi(ulozene())
        vm.zmenTmavost(10)
        assertEquals(0, vm.stav.value.tmavost)
        assertNull(vm.stav.value.nahled)
    }

    @Test
    fun prazdneLogoMaVarovaniAUlozitJde() = testVm {
        val (vm, p) = prostredi()
        p.dekoder.vysledek = ukazkovyVysledek(ByteArray(SIRKA * VYSKA) { 0xFF.toByte() })
        vm.vyberSoubor()
        assertTrue(vm.stav.value.prazdne)
        assertFalse(vm.stav.value.prilisCerne)
        vm.uloz()
        assertEquals(1, p.vzhled.ulozenaLoga.size)
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
    }

    @Test
    fun temerCerneLogoMaVarovaniAUlozitJde() = testVm {
        val (vm, p) = prostredi()
        p.dekoder.vysledek = ukazkovyVysledek(ByteArray(SIRKA * VYSKA) { 0x10 })
        vm.vyberSoubor()
        assertTrue(vm.stav.value.prilisCerne)
        assertFalse(vm.stav.value.prazdne)
        vm.uloz()
        assertEquals(1, p.vzhled.ulozenaLoga.size)
    }

    @Test
    fun beznyObrazekBezVarovani() = testVm {
        val (vm, _) = prostredi()
        vm.vyberSoubor()
        assertFalse(vm.stav.value.prazdne)
        assertFalse(vm.stav.value.prilisCerne)
    }

    // ---------------------------------------------------------------- uložení

    @Test
    fun ulozeniZapiseNahledAVratiDoNecinnehoSVysledkem() = testVm {
        val (vm, p) = prostredi()
        vm.vyberSoubor()
        vm.zmenTmavost(15)
        val nahled = vm.stav.value.nahled
        vm.uloz()
        val s = vm.stav.value
        assertEquals(listOf(nahled), p.vzhled.ulozenaLoga)
        assertEquals(FazeLogo.NECINNY, s.faze)
        assertEquals(nahled, s.ulozene)
        assertNull(s.nahled)
        assertEquals(VysledekLoga.ULOZENO, s.vysledek)
        assertEquals(0, s.tmavost)
        vm.zavriVysledek()
        assertNull(vm.stav.value.vysledek)
    }

    @Test
    fun chybaUlozeniZustaneVUpraveSHlaskouAPotomJdeZnovu() = testVm {
        val (vm, p) = prostredi()
        vm.vyberSoubor()
        val vysledky = listOf(
            VysledekVzhledu.DbNedostupna(ZdraviDb.ZAVRENA) to VysledekLoga.DB_NEDOSTUPNA,
            VysledekVzhledu.JenOvereni to VysledekLoga.JEN_OVERENI,
            VysledekVzhledu.Chyba("X") to VysledekLoga.CHYBA,
            VysledekVzhledu.NeplatneUdaje(emptyList()) to VysledekLoga.CHYBA,
        )
        for ((v, ocekavano) in vysledky) {
            p.vzhled.ulozVysledek = v
            vm.uloz()
            assertEquals(FazeLogo.UPRAVA, vm.stav.value.faze, "$v")
            assertEquals(ocekavano, vm.stav.value.vysledek)
            assertNotNull(vm.stav.value.nahled)
            assertNull(vm.stav.value.ulozene)
        }
        p.vzhled.ulozVysledek = null
        vm.uloz()
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
        assertNotNull(vm.stav.value.ulozene)
    }

    @Test
    fun vyjimkaPriUlozeniJeChybaAUpravaZustane() = testVm {
        val (vm, p) = prostredi()
        vm.vyberSoubor()
        p.vzhled.vyjimka = IllegalStateException("x")
        vm.uloz()
        assertEquals(FazeLogo.UPRAVA, vm.stav.value.faze)
        assertEquals(VysledekLoga.CHYBA, vm.stav.value.vysledek)
    }

    @Test
    fun ulozitMimoUpravuNicNedela() = testVm {
        val (vm, p) = prostredi(ulozene())
        vm.uloz()
        assertTrue(p.vzhled.ulozenaLoga.isEmpty())
    }

    // ---------------------------------------------------------------- zpět a zahození

    @Test
    fun zpetVUpraveSeVzdyZeptaAZahozeniNicNezapise() = testVm {
        val stare = ulozene()
        val (vm, p) = prostredi(stare)
        vm.pozadavekZpet()
        assertFalse(vm.stav.value.dialogZahodit, "mimo Úpravu se nic neptá")
        vm.vyberSoubor()
        vm.pozadavekZpet()
        assertTrue(vm.stav.value.dialogZahodit)
        vm.zrusZahozeni()
        assertFalse(vm.stav.value.dialogZahodit)
        assertEquals(FazeLogo.UPRAVA, vm.stav.value.faze)
        vm.pozadavekZpet()
        vm.zahodUpravy()
        val s = vm.stav.value
        assertEquals(FazeLogo.NECINNY, s.faze)
        assertFalse(s.dialogZahodit)
        assertNull(s.nahled)
        assertEquals(stare, s.ulozene)
        assertTrue(p.vzhled.ulozenaLoga.isEmpty())
        // původní jas je pryč: posuvník po zahození nic nepřepočítá
        vm.zmenTmavost(30)
        assertNull(vm.stav.value.nahled)
    }

    // ---------------------------------------------------------------- odebrání

    @Test
    fun odebraniVyzadujePotvrzeni() = testVm {
        val (vm, p) = prostredi(ulozene())
        vm.odebrat()
        assertTrue(vm.stav.value.dialogOdebrat)
        vm.zrusOdebrani()
        assertFalse(vm.stav.value.dialogOdebrat)
        assertTrue(p.vzhled.ulozenaLoga.isEmpty())
        vm.odebrat()
        vm.potvrdOdebrani()
        val s = vm.stav.value
        assertEquals(listOf<LogoUctenky?>(null), p.vzhled.ulozenaLoga)
        assertNull(s.ulozene)
        assertEquals(VysledekLoga.ODEBRANO, s.vysledek)
        assertEquals(FazeLogo.NECINNY, s.faze)
        assertFalse(s.dialogOdebrat)
    }

    @Test
    fun odebraniBezLogaSeNenabidne() = testVm {
        val (vm, p) = prostredi()
        vm.odebrat()
        assertFalse(vm.stav.value.dialogOdebrat)
        vm.potvrdOdebrani()
        assertTrue(p.vzhled.ulozenaLoga.isEmpty())
    }

    @Test
    fun selhaniOdebraniLogoPonechaAUkazeHlasku() = testVm {
        val stare = ulozene()
        val (vm, p) = prostredi(stare)
        p.vzhled.ulozVysledek = VysledekVzhledu.DbNedostupna(ZdraviDb.ZAVRENA)
        vm.odebrat()
        vm.potvrdOdebrani()
        assertEquals(stare, vm.stav.value.ulozene)
        assertEquals(VysledekLoga.DB_NEDOSTUPNA, vm.stav.value.vysledek)
        assertEquals(FazeLogo.NECINNY, vm.stav.value.faze)
    }

    @Test
    fun odebraniVJenOvereniNicNemeni() = testVm {
        val stare = ulozene()
        val (vm, p) = prostredi(stare)
        p.vzhled.ulozVysledek = VysledekVzhledu.JenOvereni
        vm.odebrat()
        vm.potvrdOdebrani()
        assertEquals(stare, vm.stav.value.ulozene)
        assertEquals(VysledekLoga.JEN_OVERENI, vm.stav.value.vysledek)
    }

    @Test
    fun toStringNenesePixely() = testVm {
        val (vm, _) = prostredi(ulozene())
        val text = vm.stav.value.toString()
        assertTrue("bity" !in text && text.length < LIMIT_TEXTU)
    }

    private companion object {
        const val PAR_BAJTU = 16
        const val LIMIT_TEXTU = 200
    }
}
