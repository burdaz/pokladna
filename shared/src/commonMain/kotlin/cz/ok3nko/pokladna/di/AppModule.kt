package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.certifikat.CertifikatViewModel
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.historie.DetailViewModel
import cz.ok3nko.pokladna.historie.HistorieViewModel
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadraRelace
import cz.ok3nko.pokladna.log.SdileniLoguAkce
import cz.ok3nko.pokladna.log.SdileniLoguViewModel
import cz.ok3nko.pokladna.log.sdilejLog
import cz.ok3nko.pokladna.nastaveni.NastaveniViewModel
import cz.ok3nko.pokladna.nastaveni.tiskarna.TiskarnaViewModel
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyViewModel
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoViewModel
import cz.ok3nko.pokladna.nastaveni.uctenka.nactiTextyVzoru
import cz.ok3nko.pokladna.onboarding.OnboardingViewModel
import cz.ok3nko.pokladna.overeni.TestSpojeniViewModel
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniViewModel
import cz.ok3nko.pokladna.pozadi.NezhasinaniDispleje
import cz.ok3nko.pokladna.pozadi.NezhasinaniNedostupne
import cz.ok3nko.pokladna.pozadi.PozadiViewModel
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavPozadiVzdyDostupne
import cz.ok3nko.pokladna.predvolby.PredvolbyJadro
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyViewModel
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prodej.NastaveniProdejeJadro
import cz.ok3nko.pokladna.prodej.ProdejViewModel
import cz.ok3nko.pokladna.prodejce.ProdejceViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.qr.QrPlatbaViewModel
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.sale_default_description
import cz.ok3nko.pokladna.start.StartViewModel
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import cz.ok3nko.pokladna.staveet.StavEetViewModel
import cz.ok3nko.pokladna.storno.StornoViewModel
import cz.ok3nko.pokladna.uctenka.UctenkaViewModel
import cz.ok3nko.pokladna.uctenka.ZdrojTextuUctenky
import cz.ok3nko.pokladna.uctenka.nactiUctenkuKTisku
import cz.ok3nko.pokladna.uctenka.sdilejUctenku
import cz.ok3nko.pokladna.vratka.VratkaViewModel
import cz.ok3nko.pokladna.zarizeni.RozhodnutiZarizeniViewModel
import cz.ok3nko.pokladna.zkouska.BehZkousky
import cz.ok3nko.pokladna.zkouska.VstupZkouskyViewModel
import org.jetbrains.compose.resources.getString
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

// Tajemství (hesla, klíče) nikdy do grafu přes parametersOf ani single.
// `RelacePokladny` a aplikační scope `named("aplikace")` dodává `di/ModulyProstredi.kt` (graf Povoleno).
// Funkce, ne `val`: viz `pokladnaModuly`.
@Suppress("LongMethod") // jen výčet definic
internal fun appModule() = module {
    // SpravaKlicu a SestavovacQr dodává graf podle provozu (modulOdesilani / modulZkusebni, docs/45 kap. 3.2)
    single<ZdrojJadra> {
        ZdrojJadraRelace(get(), get(), get(named("aplikace")), get(), get<SestaveniInfo>().jeZkusebni)
    }
    single { ZdrojTextuUctenky(get<SestaveniInfo>().jeZkusebni) }
    single { ProdejRelace(get(), get(named("aplikace"))) }
    // ruční odeslání a zásahy: aplikační scope, společný cooldown pro Potvrzení i Stav EET
    single { RucniOdeslani(get(), get(named("aplikace"))) }
    single<PredvolbyZdroj> { PredvolbyJadro(get(), get(named("aplikace"))) }
    single<NastaveniProdeje> { NastaveniProdejeJadro(get(), get(named("aplikace"))) }
    single<SdileniLoguAkce> {
        val logovani = getOrNull<Logovani>()
        SdileniLoguAkce { logovani?.sdilejLog() }
    }

    viewModelOf(::StartViewModel)
    // SpousteciNastaveni registruje jen platformní modul (Android; iOS bez otevření) → getOrNull
    // QR je zapnuté v PLAYGROUNDU i v PRODUKCI (od 19. 12. 2026, docs/36 kap. 1.1). Vypnout jde konstantou
    // `QR_V_PRODUKCI` v core: rezervaci pak odmítne core (`NedostupnaVProdukci`)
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
            stavPozadi = getOrNull() ?: StavPozadiVzdyDostupne,
        )
    }
    // karta a přepínač práce na pozadí (iOS, docs/52 kap. 4.6); bez platformní služby se nic neukazuje
    viewModel { PozadiViewModel(getOrNull() ?: StavPozadiVzdyDostupne, getOrNull() ?: NezhasinaniNedostupne, get()) }
    viewModel { params -> QrPlatbaViewModel(params.get(), get(), get(), get(), getOrNull()) }
    viewModelOf(::ProdejceViewModel)
    viewModel { params -> PotvrzeniViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { params -> HistorieViewModel(get(), params.get(), get()) }
    viewModel { params -> DetailViewModel(params.get(), get(), get()) }
    // PdfUctenky dodává platformní modul (Android PdfDocument, iOS UIGraphicsPDFRenderer)
    viewModel { params ->
        val texty = get<ZdrojTextuUctenky>()
        val sdilej: suspend (String) -> Unit = { sdilejUctenku(it) }
        UctenkaViewModel(
            params.get(),
            get(),
            get(),
            { texty.nacti() },
            sdilej,
            getOrNull(),
            getOrNull(),
            nactiPdf = { nactiUctenkuKTisku(it) },
        )
    }
    viewModel {
        VstupZkouskyViewModel(get(), get(), get(), get(), get(), vProcesu = getOrNull<BehZkousky>() != null)
    }
    // Nastavení › Účtenka: texty vzoru z resources, čas fiktivní tržby ze systémových hodin
    viewModel {
        val zdrojTextu = get<ZdrojTextuUctenky>()
        UctenkaTextyViewModel(get(), { nactiTextyVzoru(zdrojTextu.nacti()) { getString(it) } })
    }
    // logo účtenky: dekodér obrázku dodává platforma (iOS do „iOS release“ nepodporuje), soubory sdílí export
    viewModel { LogoViewModel(get(), get(), get()) }
    viewModel { VratkaViewModel(get(), get(), get(), get(), getOrNull(), getOrNull()) }
    viewModel { params -> StornoViewModel(params.get(), get(), get(), get(), getOrNull(), getOrNull()) }
    viewModel { StavEetViewModel(get(), get(), get(), getOrNull(), get()) }
    // PRODUKCE = prostředí jediné PLNY DB (ne typ buildu): DB zakládá onboarding přes `otevri(ZALOZIT)` (docs/36 2.5)
    viewModel {
        val relace = get<RelacePokladny>()
        OnboardingViewModel(
            get(),
            relace = relace,
            produkce = relace.prostredi == EetEnvironment.PRODUKCE,
            // jen iPhone (stejný znak jako v PozadiViewModel): potvrzení omezení práce na pozadí, docs/54 Q11 A
            omezeneOdesilani = getOrNull<NezhasinaniDispleje>()?.dostupne == true,
        )
    }
    viewModelOf(::TestSpojeniViewModel)
    viewModel { RozhodnutiZarizeniViewModel(get(), get()) }
    viewModel { CertifikatViewModel(get(), get<SestaveniInfo>()) }
    viewModelOf(::NastaveniViewModel)
    viewModelOf(::SpravaPredvolbyViewModel)
    viewModelOf(::SdileniLoguViewModel)
    // `TiskPlatformy` registruje jen platforma, která tisk umí; jinde se obrazovka neotevře a ViewModel nevznikne
    viewModel { TiskarnaViewModel(get(), get(named("aplikace"))) }
}
