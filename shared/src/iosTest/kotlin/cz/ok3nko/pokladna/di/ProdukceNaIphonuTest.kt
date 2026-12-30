@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.jadro.StavJadra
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
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Release graf iPhonu s povolenou PRODUKCÍ (docs/54 kap. 8.2) nad skutečnou platformou a skutečným úložištěm DB
 * v dočasném domově. Bez certifikátu a bez pokladny, takže se nic neodesílá. Náhradou je jen Keychain, plán úloh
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

    /** Trezor zařízení, který PRODUKCE přijme. */
    private object TrezorIphonu : ZarizeniTrezor by FalesnyTrezor {
        override val produkcni = true
    }

    private fun sReleaseGrafem(test: suspend (Koin) -> Unit) = vRealnemCase {
        val stav = assertIs<StavStartu.Povoleno>(stavHlavni(ladici = false))
        val p = platformaPozadi(stav.overene.povoleneDb(), zkusebniBeh = { null })
        val platforma = PlatformaPozadi(
            ulozisteDb = p.ulozisteDb,
            trezor = { TrezorIphonu },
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
}
