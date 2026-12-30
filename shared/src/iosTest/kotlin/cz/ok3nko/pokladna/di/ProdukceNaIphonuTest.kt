@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.onboarding.OnboardingViewModel
import cz.ok3nko.pokladna.pozadi.PlanovacBgTask
import cz.ok3nko.pokladna.pozadi.PozadiViewModel
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni
import cz.ok3nko.pokladna.pozadi.ZaznamUloh
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import cz.ok3nko.pokladna.start.StartStav
import cz.ok3nko.pokladna.start.StartViewModel
import cz.ok3nko.pokladna.zkouska.OstraPokladna
import cz.ok3nko.pokladna.zkouska.PosudekVstupu
import cz.ok3nko.pokladna.zkouska.PrepinacZkousky
import cz.ok3nko.pokladna.zkouska.TestovaciDomov
import cz.ok3nko.pokladna.zkouska.VstupZkouskyViewModel
import cz.ok3nko.pokladna.zkouska.cekejAz
import cz.ok3nko.pokladna.zkouska.dodatecneModuly
import cz.ok3nko.pokladna.zkouska.ostraPokladna
import cz.ok3nko.pokladna.zkouska.stavHlavni
import cz.ok3nko.pokladna.zkouska.vRealnemCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import kotlin.concurrent.Volatile
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Release graf iPhonu s povolenou PRODUKCÍ (docs/54 kap. 8.2) nad skutečnou platformou a skutečným úložištěm DB
 * v dočasném domově. Bez certifikátu a bez tržeb, takže se nic neodesílá. Náhradou je jen Keychain, plán úloh
 * a oznámení (systém je testovací binárce nedá).
 */
class ProdukceNaIphonuTest {
    private val domov = TestovaciDomov()

    @BeforeTest
    fun priprav() = Dispatchers.setMain(Dispatchers.Unconfined)

    @AfterTest
    fun uklid() {
        Dispatchers.resetMain()
        domov.smaz()
    }

    /** Obsah náhradního Keychainu: přežije konec „procesu“ (dva běhy grafu v jednom testu). */
    private class ObsahTrezoru {
        @Volatile
        var znacka: String? = null

        @Volatile
        var stavy: List<StavRady> = emptyList()
    }

    private val obsahTrezoru = ObsahTrezoru()

    /**
     * Trezor zařízení v paměti: testovací binárka Keychain nemá. Stálé vlastnosti (`produkcni`, `muzeVratitStarsiStav`,
     * podpora stavu řady) bere ze [skutecny] trezoru iPhonu z platformy, čtou se bez I/O.
     */
    private class TrezorIphonu(skutecny: ZarizeniTrezor, private val obsah: ObsahTrezoru) :
        ZarizeniTrezor by FalesnyTrezor {
        override val produkcni = skutecny.produkcni
        override val muzeVratitStarsiStav = skutecny.muzeVratitStarsiStav
        override val podporujeStavRady = skutecny.podporujeStavRady

        override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> =
            obsah.znacka?.let { Trezor.Nalezeno(it) } ?: Trezor.Chybi

        override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean {
            obsah.znacka = uuid
            return true
        }

        override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = Trezor.Nalezeno(obsah.stavy)

        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean {
            obsah.stavy = obsah.stavy.filterNot { it.rok == stav.rok && it.z == stav.z } + stav
            return true
        }
    }

    private fun sReleaseGrafem(test: suspend (Koin) -> Unit) = vRealnemCase {
        val stav = assertIs<StavStartu.Povoleno>(stavHlavni(ladici = false))
        val p = platformaPozadi(stav.overene.povoleneDb(), zkusebniBeh = { null })
        val platforma = PlatformaPozadi(
            ulozisteDb = p.ulozisteDb,
            trezor = { TrezorIphonu(p.trezor(), obsahTrezoru) },
            hodiny = p.hodiny,
            stavPopredi = p.stavPopredi,
            pozadi = PlanovacBgTask(
                ZaznamUloh(),
                ZaznamOznameni(),
                (p.pozadi as PlanovacBgTask).povolene,
                { p.hodiny.ted() },
                { false },
                null,
            ),
            verzeAplikace = p.verzeAplikace,
            produkcePovolena = p.produkcePovolena,
            prepinacZkousky = p.prepinacZkousky,
            chranenaDataDostupna = p.chranenaDataDostupna,
            stavPozadi = p.stavPozadi,
            nezhasinani = p.nezhasinani,
            behZkousky = p.behZkousky,
        )
        val app = koinApplication {
            modules(
                modulyGrafu(stav) + zakladniModulIos(null) +
                    platformniModulPovoleno(stav, platforma, dodatecneModuly()),
            )
        }
        try {
            test(app.koin)
        } finally {
            app.koin.get<RelaceDb>().zavriNatrvalo()
            app.close()
        }
    }

    private suspend fun Koin.cekejNaStart(ocekavany: StartStav) {
        val vm = get<StartViewModel>()
        cekejAz("Start $ocekavany") { vm.stav.value == ocekavany }
    }

    /** Zkouška je dostupná a nic jí nebrání, návrat z ní nabídne nastavení ostré pokladny (ne „jen vyzkoušet“). */
    private suspend fun Koin.overZkouskuBezPokladny() {
        assertTrue(get<PrepinacZkousky>().dostupny)
        val vstup = get<VstupZkouskyViewModel>()
        cekejAz("posudek vstupu") { vstup.ui.value.posudek != PosudekVstupu.Zjistuji }
        assertFalse(assertIs<PosudekVstupu.Povoleno>(vstup.ui.value.posudek).zalozena)
        assertEquals(OstraPokladna.NENI, ostraPokladna(get<ZdrojJadra>(), get()))
    }

    @Test
    fun prvniSpusteniVedeDoNastaveniANicNezalozi() = sReleaseGrafem { koin ->
        val relace = koin.get<RelaceDb>()
        assertEquals(EetEnvironment.PRODUKCE, relace.prostredi)
        assertIs<OtevreniVysledek.Chybi>(relace.znovuOtevrit())
        assertIs<StavRelace.ZadnaDb>(relace.stav.value)
        koin.cekejNaStart(StartStav.Onboarding)
        koin.overZkouskuBezPokladny()
        // Q11 A: povinné potvrzení (kartu a přepínač bez evidence hlídá PozadiViewModelTest)
        assertTrue(koin.get<OnboardingViewModel>().stav.value.potvrditOdesilani)
        assertFalse(domov.existuje("pokladna/pokladna-produkce.db"), "DB zakládá až onboarding")
    }

    @Test
    fun potvrzeniOdpovednostiZalozeniEvidence() = sReleaseGrafem { koin ->
        val relace = koin.get<RelacePokladny>()
        relace.znovuOtevrit()
        val vm = koin.get<OnboardingViewModel>()
        vm.potvrdOdpovednost(true)
        vm.pokracujPoOdpovednosti()
        assertFalse(domov.existuje("pokladna/pokladna-produkce.db"), "chybí potvrzení odesílání")
        vm.potvrdOdesilani(true)
        vm.pokracujPoOdpovednosti()
        cekejAz("založení evidence") { vm.stav.value.odpovednostHotova || vm.stav.value.evidenceNebezi }
        assertFalse(vm.stav.value.evidenceNebezi)

        val core = assertIs<StavRelace.Otevreno>(relace.stav.value).core
        assertEquals(EetEnvironment.PRODUKCE, core.prostredi)
        assertTrue(domov.existuje("pokladna/pokladna-produkce.db"))
        assertFalse(UpozorneniPriOtevreni.DbVZalozeTelefonu in core.upozorneni.value, "DB vyloučená ze zálohy iPhonu")
        // pokladna ještě není: zkouška je dál dostupná a Start vede zpět do nastavení
        cekejAz("jádro") { koin.get<ZdrojJadra>().stav.value is StavJadra.Otevreno }
        koin.cekejNaStart(StartStav.Onboarding)
        koin.overZkouskuBezPokladny()
        val pozadi = koin.get<PozadiViewModel>()
        cekejAz("karta") { pozadi.uiState.value.karta }
        assertTrue(pozadi.uiState.value.nezhasinaniDostupne)
    }

    /** Aplikace skončila uprostřed nastavení: nový proces evidenci otevře, potvrzení chce znovu a zkouška zůstává. */
    @Test
    fun preruseneNastaveniPoNovemSpusteni() {
        sReleaseGrafem { koin -> assertTrue(koin.get<RelacePokladny>().zalozEvidenci()) }
        sReleaseGrafem { koin ->
            val relace = koin.get<RelaceDb>()
            assertIs<OtevreniVysledek.Ok>(relace.znovuOtevrit())
            koin.cekejNaStart(StartStav.Onboarding)
            koin.overZkouskuBezPokladny()
            val stav = koin.get<OnboardingViewModel>().stav.value
            assertTrue(stav.potvrditOdesilani)
            assertFalse(stav.odpovednostPotvrzena || stav.odesilaniPotvrzeno)
        }
    }

    /** Jádro z grafu po založení evidence. */
    private suspend fun Koin.jadroSEvidenci(): Jadro {
        assertTrue(get<RelacePokladny>().zalozEvidenci())
        val zdroj = get<ZdrojJadra>()
        cekejAz("jádro") { zdroj.stav.value is StavJadra.Otevreno }
        return assertIs<StavJadra.Otevreno>(zdroj.stav.value).jadro
    }

    private suspend fun Jadro.zaloz(volba: VolbaZ, z: Int, odpovedi: OdpovediOnboardingu): ZmenaZVysledek =
        zarizeni.zalozPokladnu(volba, UDAJE, z, odpovedi, emptySet())

    /**
     * Volba Z na iPhonu (docs/54 Q4 A). Krok údajů v onboardingu vyžaduje aktivní certifikát a jeho klíč patří do
     * Keychainu, proto testy volby volají přímo [Jadro.zarizeni] z grafu (tudy jde i onboarding).
     */
    @Test
    fun prvniVolbaZJeNeuplnaAChcePotvrzeni() = sReleaseGrafem { koin ->
        val jadro = koin.jadroSEvidenci()
        assertNull(jadro.rozhodnutiZarizeni.value)
        val volba = assertNotNull(jadro.zarizeni.nactiVolbuZ(null, RucniVylouceni()))
        assertEquals(listOf<Neuplnost>(Neuplnost.TrezorMuzeBytStary), volba.neuplnost)
        assertEquals((1..9).toList(), volba.volnaZ)
        assertNull(volba.navrhZ(), "Z se nesmí navrhnout")
        val bezPotvrzeni = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni())
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, jadro.zaloz(volba, 3, bezPotvrzeni))
        assertEquals(CtenaPokladna.Zadna, jadro.pokladna())
    }

    /** Dříve použité Z ani Z z posledního čísla účtenky se nenabídne a nepřijme, ani s potvrzením neúplné volby. */
    @Test
    fun drivePouziteZSeNenabidneAniNeprijme() = sReleaseGrafem { koin ->
        val jadro = koin.jadroSEvidenci()
        val rr = PragueTime.rok(epochSecondsNow()) % 100
        val pripady = listOf(
            RucniVylouceni(drivePouzitaZ = setOf(2, 7)) to setOf(2, 7),
            RucniVylouceni(posledniCislo = "${rr}40000123") to setOf(4),
        )
        for ((rucne, zakazana) in pripady) {
            val volba = assertNotNull(jadro.zarizeni.nactiVolbuZ(null, rucne))
            assertEquals((1..9) - zakazana, volba.volnaZ)
            assertNull(volba.navrhZ())
            val potvrzeno = OdpovediOnboardingu(drivePouzivano = true, rucne = rucne, potvrzeniNeuplne = true)
            for (z in zakazana) assertEquals(ZmenaZVysledek.ZNeniVolne, jadro.zaloz(volba, z, potvrzeno), "Z = $z")
        }
        assertEquals(CtenaPokladna.Zadna, jadro.pokladna())
    }

    /** Založená pokladna má zvolené Z v DB PRODUKCE a nový proces s ní jde rovnou na Prodej. */
    @Test
    fun zalozenaPokladnaMaZvoleneZIPoNovemSpusteni() {
        sReleaseGrafem { koin ->
            val jadro = koin.jadroSEvidenci()
            val rucne = RucniVylouceni(drivePouzitaZ = setOf(1))
            val volba = assertNotNull(jadro.zarizeni.nactiVolbuZ(null, rucne))
            val potvrzeno = OdpovediOnboardingu(drivePouzivano = true, rucne = rucne, potvrzeniNeuplne = true)
            assertEquals(ZmenaZVysledek.Zmeneno(znackaZapsana = true), jadro.zaloz(volba, 6, potvrzeno))
            koin.overPokladnu(z = 6)
        }
        sReleaseGrafem { koin ->
            assertIs<OtevreniVysledek.Ok>(koin.get<RelaceDb>().znovuOtevrit())
            koin.cekejNaStart(StartStav.Prodej)
            koin.overPokladnu(z = 6)
            assertEquals(OstraPokladna.ZALOZENA, ostraPokladna(koin.get(), koin.get()))
        }
    }

    private suspend fun Koin.overPokladnu(z: Int) {
        val core = assertIs<StavRelace.Otevreno>(get<RelacePokladny>().stav.value).core
        assertEquals(EetEnvironment.PRODUKCE, core.prostredi)
        assertNull(core.rozhodnutiZarizeni.value)
        val pokladna = assertNotNull(assertIs<ProdejVysledek.Ok<Pokladna?>>(core.konfigurace.pokladna()).hodnota)
        assertEquals(z, pokladna.z)
        assertEquals(UDAJE.idPokl, pokladna.idPokl)
        assertTrue(domov.existuje("pokladna/pokladna-produkce.db"))
        assertFalse(domov.existuje("pokladna/pokladna-playground.db"))
    }

    private companion object {
        val UDAJE = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 3_000)
    }
}
