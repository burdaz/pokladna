package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.pokladna.certifikat.CertifikatViewModel
import cz.ok3nko.pokladna.certifikat.SpravaKlicuPlatforma
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadraRelace
import cz.ok3nko.pokladna.log.SdileniLoguAkce
import cz.ok3nko.pokladna.log.SdileniLoguViewModel
import cz.ok3nko.pokladna.log.sdilejLog
import cz.ok3nko.pokladna.nastaveni.NastaveniViewModel
import cz.ok3nko.pokladna.onboarding.OnboardingViewModel
import cz.ok3nko.pokladna.overeni.TestSpojeniViewModel
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniViewModel
import cz.ok3nko.pokladna.predvolby.PredvolbyJadro
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyViewModel
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.NastaveniProdejeDocasne
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.prodejce.ProdejceViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.qr.QrPlatbaViewModel
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.sale_default_description
import cz.ok3nko.pokladna.start.StartViewModel
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import cz.ok3nko.pokladna.staveet.StavEetViewModel
import cz.ok3nko.pokladna.zarizeni.RozhodnutiZarizeniViewModel
import org.jetbrains.compose.resources.getString
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

// Tajemství (hesla, klíče) nikdy do grafu přes parametersOf ani single.
// `RelacePokladny` a aplikační scope `named("aplikace")` dodává `di/ModulyProstredi.kt` (graf Povoleno).
internal val appModule = module {
    single<SpravaKlicu> { SpravaKlicuPlatforma(KlicoveUloziste(), get<SestaveniInfo>()) }
    single<ZdrojJadra> { ZdrojJadraRelace(get(), get(), get(named("aplikace"))) }
    single { ProdejRelace(get(), get(named("aplikace"))) }
    // ruční odeslání a zásahy: aplikační scope, společný cooldown pro Potvrzení i Stav EET
    single { RucniOdeslani(get(), get(named("aplikace"))) }
    single<PredvolbyZdroj> { PredvolbyJadro(get(), get(named("aplikace"))) }
    single<NastaveniProdeje> { NastaveniProdejeDocasne() } // TODO-F
    single<SdileniLoguAkce> {
        val logovani = getOrNull<Logovani>()
        SdileniLoguAkce { logovani?.sdilejLog() }
    }

    viewModelOf(::StartViewModel)
    // SpousteciNastaveni registruje jen platformní modul (Android; iOS bez otevření) → getOrNull
    // QR je zapnuté i v PRODUKCI: `RESTART_RADY` má od U10a dialog klonu (K1); prodej v PRODUKCI do fáze 5 zakazuje
    // brána B-2 (`PROSTREDI_NEPOVOLENO`), ne příznak UI
    viewModel {
        ProdejViewModel(
            get(),
            get(),
            get(),
            get(),
            getOrNull(),
            getOrNull(),
            true,
            { getString(Res.string.sale_default_description) },
        )
    }
    viewModel { params -> QrPlatbaViewModel(params.get(), get(), get(), get(), getOrNull()) }
    viewModelOf(::ProdejceViewModel)
    viewModel { params -> PotvrzeniViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { StavEetViewModel(get(), get(), get(), getOrNull(), get()) }
    // PRODUKCE = build bez ladění: DB zakládá onboarding přes `RelacePokladny.otevri(ZALOZIT)` (docs/36 kap. 2.5)
    viewModel { OnboardingViewModel(get(), relace = get(), produkce = !get<SestaveniInfo>().jeLadici) }
    viewModelOf(::TestSpojeniViewModel)
    viewModel { RozhodnutiZarizeniViewModel(get(), get()) }
    viewModel { CertifikatViewModel(get(), get<SestaveniInfo>()) }
    viewModelOf(::NastaveniViewModel)
    viewModelOf(::SpravaPredvolbyViewModel)
    viewModelOf(::SdileniLoguViewModel)
}
