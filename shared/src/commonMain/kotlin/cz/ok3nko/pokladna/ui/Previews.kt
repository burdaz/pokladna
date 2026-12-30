@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview s ukázkovými daty (světlý/tmavý režim, velké písmo)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.cas.DialogCasu
import cz.ok3nko.pokladna.cas.HlaskaCasu
import cz.ok3nko.pokladna.cas.KartaCasuUi
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.NavodCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.certifikat.CertifikatUiState
import cz.ok3nko.pokladna.certifikat.PopisCertifikatu
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.konfigurace.ChybaUctu
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.nastaveni.ChybaPoleProdejce
import cz.ok3nko.pokladna.core.nastaveni.PoleProdejce
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.qr.QrKoder
import cz.ok3nko.pokladna.core.qr.VysledekQr
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.export.PripominkaExportu
import cz.ok3nko.pokladna.export.PripominkaExportuObsah
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.NapovedaCasu
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.jadro.Pripravenost
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.nastaveni.ChybaLimitu
import cz.ok3nko.pokladna.nastaveni.EditaceLimitu
import cz.ok3nko.pokladna.nastaveni.NastaveniObsah
import cz.ok3nko.pokladna.nastaveni.NastaveniUiState
import cz.ok3nko.pokladna.obnova.HlaskaQrPoObnove
import cz.ok3nko.pokladna.obnova.ZaplaceneQrObsah
import cz.ok3nko.pokladna.obnova.ZaplaceneQrUi
import cz.ok3nko.pokladna.onboarding.FazeUdaju
import cz.ok3nko.pokladna.onboarding.FormularUdaju
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import cz.ok3nko.pokladna.onboarding.OnboardingAkce
import cz.ok3nko.pokladna.onboarding.OnboardingObsah
import cz.ok3nko.pokladna.onboarding.OnboardingUiState
import cz.ok3nko.pokladna.onboarding.ZarizeniUiState
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.DruhTestu
import cz.ok3nko.pokladna.overeni.StavTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniKrokObsah
import cz.ok3nko.pokladna.overeni.VysledekTestu
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniAkce
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniObsah
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniUiState
import cz.ok3nko.pokladna.potvrzeni.RadekEet
import cz.ok3nko.pokladna.predvolby.ChybaPredvoleb
import cz.ok3nko.pokladna.predvolby.EditorPredvolby
import cz.ok3nko.pokladna.predvolby.NacteniPredvoleb
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyAkce
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyObsah
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyUiState
import cz.ok3nko.pokladna.prodej.HlaskaQr
import cz.ok3nko.pokladna.prodej.NedokoncenaQrKarta
import cz.ok3nko.pokladna.prodej.ProdejAkce
import cz.ok3nko.pokladna.prodej.ProdejObsah
import cz.ok3nko.pokladna.prodej.ProdejUiState
import cz.ok3nko.pokladna.prodej.PropadlaQrKarta
import cz.ok3nko.pokladna.prodej.RadekKosiku
import cz.ok3nko.pokladna.prodejce.FormularProdejce
import cz.ok3nko.pokladna.prodejce.ProdejceAkce
import cz.ok3nko.pokladna.prodejce.ProdejceObsah
import cz.ok3nko.pokladna.prodejce.ProdejceUiState
import cz.ok3nko.pokladna.qr.ChybaQr
import cz.ok3nko.pokladna.qr.DialogQr
import cz.ok3nko.pokladna.qr.HlaskaZaplaceno
import cz.ok3nko.pokladna.qr.QrAkce
import cz.ok3nko.pokladna.qr.QrObsah
import cz.ok3nko.pokladna.qr.QrUiState
import cz.ok3nko.pokladna.staveet.AkceBlokace
import cz.ok3nko.pokladna.staveet.RadekBlokace
import cz.ok3nko.pokladna.staveet.StavEetAkce
import cz.ok3nko.pokladna.staveet.StavEetObsah
import cz.ok3nko.pokladna.staveet.StavEetUiState
import cz.ok3nko.pokladna.ui.components.FrontaChip
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zarizeni.AkceZarizeni
import cz.ok3nko.pokladna.zarizeni.DialogZarizeniUi
import cz.ok3nko.pokladna.zarizeni.FazeDialogu
import cz.ok3nko.pokladna.zarizeni.HlaskaZarizeni
import cz.ok3nko.pokladna.zarizeni.RozhodnutiZarizeniDialog

private val MED = Predvolba(1, "Med květový 500 g", Halere(18_000))
private val PROPOLIS = Predvolba(2, "Propolis", Halere(25_000))
private val TRZBA = HotovaTrzba(TrzbaId(1), "2710000123", 1_800_000_000L)

private fun pripravena(vararg pruhy: PruhProdeje, karta: KartaProdeje? = null) = Pripravenost(karta, pruhy.toList())

private val MNOHO_PREDVOLEB = listOf(
    MED,
    PROPOLIS,
    Predvolba(3, "Svíčka", Halere(9_000)),
    Predvolba(4, "Perník", Halere(4_500)),
    Predvolba(5, "Mýdlo", Halere(12_000)),
    Predvolba(6, "Čaj", Halere(8_000)),
)

private fun prodej(
    vstup: String = "",
    kosik: List<RadekKosiku> = emptyList(),
    pripravenost: Pripravenost? = pripravena(),
    chip: ChipFronty = ChipFronty.VseEvidovano,
    predvolby: List<Predvolba> = listOf(MED, PROPOLIS),
    nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
    predvolbyVse: Boolean = false,
) = ProdejUiState(
    qrZapnuto = true, // jako v aplikaci, jinak náhledy ukážou víc místa, než je
    predvolbyNactene = true,
    nastaveniCasu = nastaveniCasu,
    predvolbyVse = predvolbyVse,
    vstup = vstup,
    kosik = kosik,
    predvolby = predvolby,
    rozepsana = vstup.toLongOrNull()?.let { RadekKosiku("Zboží", 1, Halere(it * 100)) },
    pripravenost = pripravenost,
    chip = chip,
)

@Composable
private fun Obal(tmave: Boolean = false, pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme(darkTheme = tmave) {
        CompositionLocalProvider(LocalDensity provides Density(2.75f, pismo)) {
            Column {
                PlaygroundPruh()
                obsah()
            }
        }
    }
}

@Preview
@Composable
private fun ProdejPrazdnyPreview() = Obal { ProdejObsah(prodej(), true, ProdejAkce.Zadne) }

@Preview
@Composable
private fun ProdejKosikTmavyPreview() = Obal(tmave = true) {
    val kosik = listOf(RadekKosiku("Med květový 500 g", 2, Halere(18_000), 1))
    ProdejObsah(prodej("90", kosik, chip = ChipFronty.Ceka(2)), true, ProdejAkce.Zadne)
}

@Preview
@Composable
private fun ProdejVelkePismoPreview() = Obal(pismo = 1.3f) {
    ProdejObsah(prodej("450"), true, ProdejAkce.Zadne)
}

@Preview
@Composable
private fun ProdejKosikVelkePismo130Preview() = Obal(tmave = true, pismo = 1.3f) {
    val kosik =
        listOf(RadekKosiku("Med květový 500 g", 2, Halere(18_000), 1), RadekKosiku("Propolis", 1, Halere(25_000), 2))
    ProdejObsah(prodej("90", kosik, chip = ChipFronty.Ceka(2)), true, ProdejAkce.Zadne)
}

@Preview
@Composable
private fun ProdejKosikVelkePismo200Preview() = Obal(pismo = 2f) {
    val kosik =
        listOf(RadekKosiku("Med květový 500 g", 2, Halere(18_000), 1), RadekKosiku("Propolis", 1, Halere(25_000), 2))
    ProdejObsah(prodej("90", kosik, chip = ChipFronty.Ceka(2)), true, ProdejAkce.Zadne)
}

// Rozložení podle výšky (docs/57): 360×800 předvolby v řadě; 360×640 a 200 % pod tlačítkem v liště nebo posuv.
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ProdejMalyDisplejPreview() = Obal {
    ProdejObsah(prodej("60", KOSIK_QR), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ProdejMalyDisplejPismo200Preview() = Obal(pismo = 2f) {
    ProdejObsah(prodej("123456", KOSIK_QR), true, ProdejAkce.Zadne)
}

// Bez předvoleb: odkaz na přidání je v liště a ☰ i bublina vedle něj zůstávají.
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ProdejMalyDisplejBezPredvolebPismo200Preview() = Obal(pismo = 2f) {
    ProdejObsah(prodej(predvolby = emptyList()), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPismo200Preview() = Obal(pismo = 2f) {
    ProdejObsah(prodej("60", KOSIK_QR), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejHaleryPreview() = Obal {
    val kosik = listOf(RadekKosiku("Perník", 1, Halere(2_450), 1))
    ProdejObsah(prodej(kosik = kosik), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejDlouhePredvolbyPreview() = Obal {
    val predvolby = listOf(
        Predvolba(1, "Med květový pastovaný se skořicí 500 g", Halere(18_000)),
        Predvolba(2, "Medovina tradiční z lipového medu 0,75 l", Halere(25_000)),
        Predvolba(3, "Svíčka", Halere(9_000)),
    )
    ProdejObsah(prodej(predvolby = predvolby), true, ProdejAkce.Zadne)
}

// Cizí nedokončená QR na nízkém displeji: řádek s odkazem na kartu.
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ProdejCiziQrMalyDisplejPreview() = Obal {
    val karta = NedokoncenaQrKarta("2710000123", 1_800_000_000L, Halere(36_000), Halere(36_000))
    ProdejObsah(prodej("90").copy(nedokoncenaQr = karta), true, ProdejAkce.Zadne)
}

// Karta QR z košíku: číselník je schovaný a naťukaná částka je poslední řádek.
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejQrZKosikuSNatukanouPreview() = Obal {
    val karta = NedokoncenaQrKarta("2710000123", 1_800_000_000L, Halere(45_000), Halere(45_000))
    val stav = prodej("90", KOSIK_QR).copy(nedokoncenaQr = karta, rezervaceKosiku = karta.poradCis)
    ProdejObsah(stav, true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPrazdny360x800Preview() = Obal {
    ProdejObsah(prodej(), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKosik360x800Pismo130Preview() = Obal(pismo = 1.3f) {
    val kosik = listOf(
        RadekKosiku("Med květový 500 g", 2, Halere(18_000), 1),
        RadekKosiku("Propolis", 1, Halere(25_000), 2),
        RadekKosiku("Svíčka", 1, Halere(9_000), 3),
    )
    ProdejObsah(prodej("90", kosik, chip = ChipFronty.VseEvidovano), true, ProdejAkce.Zadne)
}

// Předvolby: co se nevejde do řady, je pod „Další“ (sheet se všemi).
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejMnohoPredvoleb360x800Preview() = Obal {
    ProdejObsah(prodej(predvolby = MNOHO_PREDVOLEB), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejMnohoPredvoleb360x800Pismo130Preview() = Obal(tmave = true, pismo = 1.3f) {
    ProdejObsah(prodej("90", predvolby = MNOHO_PREDVOLEB), true, ProdejAkce.Zadne)
}

@Composable
private fun ProdejSPripominkou(chyba: Boolean = false) = ProdejObsah(
    prodej(predvolby = MNOHO_PREDVOLEB),
    true,
    ProdejAkce.Zadne,
    pripominka = { PripominkaExportuObsah(PripominkaExportu(2027, 0, chybaOdlozeni = chyba), {}, {}, {}) },
)

// Připomenutí ročního exportu (docs/40 kap. 5) se má při běžném písmu vejít nad částku bez posuvu.
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPripominka360x800Preview() = Obal { ProdejSPripominkou() }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPripominka360x800Pismo130Preview() = Obal(pismo = 1.3f) { ProdejSPripominkou() }

// Hláška o neúspěšném odložení musí být vidět i při větším písmu.
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPripominkaChyba360x800Pismo130Preview() = Obal(pismo = 1.3f) { ProdejSPripominkou(chyba = true) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPredvolbySheetPreview() = Obal {
    ProdejObsah(prodej(predvolby = MNOHO_PREDVOLEB, predvolbyVse = true), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKartaZnackaPreview() = Obal(pismo = 1.3f) {
    ProdejObsah(
        prodej(pripravenost = pripravena(karta = KartaProdeje.ZNACKA)),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview
@Composable
private fun ProdejKartaCasuPreview() = Obal {
    ProdejObsah(
        prodej(
            pripravenost = pripravena(karta = KartaProdeje.CAS_BLOKUJE),
            nastaveniCasu = NastaveniCasuUi(tlacitko = true),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview
@Composable
private fun ProdejKartaCasuIosNavodPreview() = Obal {
    ProdejObsah(
        prodej(
            pripravenost = pripravena(karta = KartaProdeje.CAS_BLOKUJE),
            nastaveniCasu = NastaveniCasuUi(navod = NavodCasu.IOS),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview
@Composable
private fun ProdejPruhCasuNastavitPreview() = Obal {
    ProdejObsah(
        prodej(
            pripravenost = pripravena(PruhProdeje.CasPosledniMereni(900, NapovedaCasu.Zadna)),
            nastaveniCasu = NastaveniCasuUi(tlacitko = true, navod = NavodCasu.ANDROID),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview
@Composable
private fun ProdejPruhyPreview() = Obal {
    val pruhy = pripravena(
        PruhProdeje.Fronta(Blokace.CERT_NEPOUZITELNY, 1, 2, 0, 0),
        PruhProdeje.CasVarovani(3_600, NapovedaCasu.CeleHodiny(1)),
        PruhProdeje.CasPosledniMereni(900, NapovedaCasu.Zadna),
        PruhProdeje.Upozorneni(UpozorneniPriOtevreni.PrerusenePokusy(2)),
    )
    ProdejObsah(prodej(pripravenost = pruhy, chip = ChipFronty.ZasahNutny), true, ProdejAkce.Zadne)
}

@Preview
@Composable
private fun ChipVsechnyBarvyPreview() = Obal {
    Column {
        listOf(
            ChipFronty.NicNeceka,
            ChipFronty.VseEvidovano,
            ChipFronty.Ceka(3),
            ChipFronty.CekaPres24h(1),
            ChipFronty.ZasahNutny,
            ChipFronty.OdesilaniVypnuto,
        ).forEach { FrontaChip(it, true, {}) }
    }
}

private fun potvrzeni(eet: RadekEet) = PotvrzeniUiState(trzba = TRZBA, celkem = Halere(45_000), eet = eet, zbyvaS = 7)

@Preview
@Composable
private fun PotvrzeniPrijatoPreview() = Obal {
    PotvrzeniObsah(potvrzeni(RadekEet.Potvrzena("ab12ff", true)), PotvrzeniAkce.Zadne)
}

@Preview
@Composable
private fun PotvrzeniCekaPreview() = Obal(tmave = true) {
    PotvrzeniObsah(potvrzeni(RadekEet.Ceka(1_800_000_300)), PotvrzeniAkce.Zadne)
}

@Preview
@Composable
private fun PotvrzeniOdmitnutaPreview() = Obal {
    PotvrzeniObsah(potvrzeni(RadekEet.Odmitnuta(6, Lhuta.VAROVANI_24H)), PotvrzeniAkce.Zadne)
}

@Preview
@Composable
private fun StavEetPreview() = Obal {
    val f = StavFronty.POCATECNI.copy(cekajici = 2, blokace = setOf(Blokace.CERT_NEPOUZITELNY), po24h = 1)
    StavEetObsah(
        StavEetUiState(
            fronta = f,
            chip = ChipFronty.ZasahNutny,
            blokace = listOf(RadekBlokace(Blokace.CERT_NEPOUZITELNY, listOf(AkceBlokace.IMPORTOVAT_CERTIFIKAT), null)),
            odeslatNyni = true,
            test = true,
        ),
        StavEetAkce.Zadne,
    )
}

@Preview
@Composable
private fun OnboardingOdpovednostPreview() = Obal {
    OnboardingObsah(
        KrokOnboardingu.ODPOVEDNOST,
        OnboardingUiState(odpovednostPotvrzena = true),
        CertifikatUiState(),
        null,
        OnboardingAkce.Zadne,
    )
}

@Preview
@Composable
private fun OnboardingCertifikatPreview() = Obal {
    OnboardingObsah(
        KrokOnboardingu.CERTIFIKAT,
        OnboardingUiState(),
        CertifikatUiState(nacteny = PopisCertifikatu("CZ12345678", 1_900_000_000L)),
        "pokladna.p12",
        OnboardingAkce.Zadne,
    )
}

@Preview
@Composable
private fun OnboardingUdajePreview() = Obal(tmave = true) {
    OnboardingObsah(
        KrokOnboardingu.UDAJE,
        OnboardingUiState(formular = FormularUdaju("CZ12345678", "11", "MOBIL-A2B3")),
        CertifikatUiState(),
        null,
        OnboardingAkce.Zadne,
    )
}

// Prodej bez předvoleb: odkaz „Přidat předvolby“ do Nastavení.
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejBezPredvolebPreview() = Obal {
    ProdejObsah(prodej(predvolby = emptyList()), true, ProdejAkce.Zadne)
}

@Preview
@Composable
private fun NastaveniPreview() = Obal {
    NastaveniObsah(NastaveniUiState(diagnostikaDostupna = true), {}, {}, {})
}

@Preview
@Composable
private fun NastaveniLimitEditacePreview() = Obal {
    NastaveniObsah(
        NastaveniUiState(editaceLimitu = EditaceLimitu("2500")),
        {},
        {},
        {},
    )
}

@Preview
@Composable
private fun NastaveniLimitChybaPreview() = Obal {
    NastaveniObsah(
        NastaveniUiState(editaceLimitu = EditaceLimitu("0", ChybaLimitu.MIMO_ROZSAH)),
        {},
        {},
        {},
    )
}

private val RADKY_PREDVOLEB = listOf(
    PredvolbaRadek(1, "Med květový 500 g", Halere(18_000), true),
    PredvolbaRadek(2, "Propolis", Halere(25_000), true),
    PredvolbaRadek(3, "Svíčka", Halere(9_000), true),
)

private val ARCHIVOVANA = PredvolbaRadek(4, "Perník – vánoční edice s polevou", Halere(4_500), false)

private fun sprava(
    aktivni: List<PredvolbaRadek> = RADKY_PREDVOLEB,
    archivovane: List<PredvolbaRadek> = emptyList(),
    nacteni: NacteniPredvoleb = NacteniPredvoleb.HOTOVO,
    rozbaleno: Boolean = false,
    editor: EditorPredvolby? = null,
    kArchivaci: PredvolbaRadek? = null,
    chyba: ChybaPredvoleb? = null,
) = SpravaPredvolbyUiState(nacteni, aktivni, archivovane, rozbaleno, editor, kArchivaci, false, chyba)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbySeznamPreview() = Obal {
    SpravaPredvolbyObsah(sprava(archivovane = listOf(ARCHIVOVANA)), SpravaPredvolbyAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbySeznamTmavyPismo130Preview() = Obal(tmave = true, pismo = 1.3f) {
    SpravaPredvolbyObsah(
        sprava(archivovane = listOf(ARCHIVOVANA), rozbaleno = true),
        SpravaPredvolbyAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbyPrazdnePreview() = Obal {
    SpravaPredvolbyObsah(sprava(aktivni = emptyList()), SpravaPredvolbyAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbyEditorChybyPreview() = Obal {
    SpravaPredvolbyObsah(
        sprava(editor = EditorPredvolby(null, "", "", chybaNazvu = true, chybaCeny = true)),
        SpravaPredvolbyAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbyEditorCenaSHaleriPreview() = Obal(tmave = true) {
    SpravaPredvolbyObsah(
        sprava(editor = EditorPredvolby(2, "Propolis", "250", puvodniCena = Halere(25_050))),
        SpravaPredvolbyAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbyArchivaceDialogPreview() = Obal(tmave = true) {
    SpravaPredvolbyObsah(sprava(kArchivaci = RADKY_PREDVOLEB.first()), SpravaPredvolbyAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbyChybaDbPreview() = Obal {
    SpravaPredvolbyObsah(
        sprava(aktivni = emptyList(), nacteni = NacteniPredvoleb.CHYBA, chyba = ChybaPredvoleb.DB_NEDOSTUPNA),
        SpravaPredvolbyAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PredvolbyChybaAkcePreview() = Obal {
    SpravaPredvolbyObsah(sprava(chyba = ChybaPredvoleb.PRILIS_MNOHO), SpravaPredvolbyAkce.Zadne)
}

// --- QR platba a údaje prodejce (docs/36 kap. 5, 6.2) ---

private val KOSIK_QR = listOf(RadekKosiku("Med květový 500 g", 2, Halere(18_000), 1))

private fun ukazkoveQr(): VysledekQrPlatby.Ok {
    val spayd = "SPD*1.0*ACC:CZ6508000000001920014539*AM:250.00*CC:CZK*X-VS:2710000123"
    val matice = (QrKoder.koduj(spayd) as VysledekQr.Ok).matice
    return VysledekQrPlatby.Ok(spayd, matice, Halere(25_000), "2710000123", "19-2000145399/0800")
}

private val REZERVACE_QR = QrRezervace("2710000123", Halere(25_000), Halere(25_000), 1_800_000_000L)

private fun qrStav(
    dialog: DialogQr? = null,
    hlaska: HlaskaZaplaceno? = null,
    chyba: ChybaQr? = null,
    probiha: Boolean = false,
    nejasny: Boolean = false,
    zrusitSkryto: Boolean = false,
) = QrUiState(
    nacitam = false,
    rezervace = REZERVACE_QR,
    qr = if (chyba == null) ukazkoveQr() else null,
    chyba = chyba,
    dialog = dialog,
    hlaska = hlaska,
    probiha = probiha,
    nejasny = nejasny,
    zrusitSkryto = zrusitSkryto,
    test = true,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejSQrTlacitkemPreview() = Obal {
    ProdejObsah(prodej("90", KOSIK_QR).copy(qrZapnuto = true), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejBezQrVProdukciPreview() = Obal {
    ProdejObsah(prodej("90", KOSIK_QR), false, ProdejAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKartaNedokoncenaQrPreview() = Obal(tmave = true) {
    ProdejObsah(
        prodej("", KOSIK_QR).copy(
            qrZapnuto = true,
            nedokoncenaQr = NedokoncenaQrKarta("2710000123", 1_800_000_000L, Halere(25_000), Halere(25_000)),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejPropadlaQrVarovaniPreview() = Obal {
    val karta = PropadlaQrKarta("2710000123", 1_800_000_000L, Halere(25_000), Halere(25_000))
    ProdejObsah(
        prodej().copy(qrZapnuto = true, propadleQr = listOf(karta), dialogPropadla = karta),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejQrBezUctuPreview() = Obal {
    ProdejObsah(
        prodej("90", KOSIK_QR).copy(qrZapnuto = true, qrHlaska = HlaskaQr.BezUctu),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrObrazovkaPreview() = Obal { QrObsah(qrStav(), QrAkce.Zadne) }

/** Nízké displeje: kód je menší, aby pod ním byla vidět celá částka. */
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun QrObrazovkaNizkaPreview() = Obal { QrObsah(qrStav(), QrAkce.Zadne) }

@Preview(widthDp = 375, heightDp = 667)
@Composable
private fun QrObrazovkaNizkaKombinovanaPreview() = Obal {
    QrObsah(qrStav().copy(rezervace = REZERVACE_QR.copy(celkem = Halere(35_000))), QrAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrObrazovkaTmavaPreview() = Obal(tmave = true) { QrObsah(qrStav(), QrAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrObrazovkaVelkePismoPreview() = Obal(pismo = 1.3f) { QrObsah(qrStav(), QrAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrZaplacenoDialogPreview() = Obal { QrObsah(qrStav(dialog = DialogQr.ZAPLACENO), QrAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrZpetDialogPreview() = Obal(tmave = true) { QrObsah(qrStav(dialog = DialogQr.ZPET), QrAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrPozdniEvidencePreview() = Obal {
    QrObsah(qrStav(hlaska = HlaskaZaplaceno.NEVEROHODNY_CAS), QrAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrRestartRadySkrytoZrusitPreview() = Obal(tmave = true) {
    QrObsah(qrStav(hlaska = HlaskaZaplaceno.RESTART_RADY, zrusitSkryto = true), QrAkce.Zadne)
}

// malá obrazovka a písmo 1,3: karta s hláškou je až pod kódem, proto vyšší náhled (obsah se posouvá)
@Preview(widthDp = 320, heightDp = 1100)
@Composable
private fun QrPlneUlozisteMalyDisplejPreview() = Obal(pismo = 1.3f) {
    QrObsah(qrStav(hlaska = HlaskaZaplaceno.PLNE_ULOZISTE), QrAkce.Zadne)
}

@Preview(widthDp = 320, heightDp = 1100)
@Composable
private fun QrZruseniPlneUlozisteMalyDisplejPreview() = Obal(pismo = 1.3f) {
    QrObsah(
        qrStav(hlaska = HlaskaZaplaceno.ZRUSENI_PLNE_ULOZISTE).copy(hlaskaZruseni = true),
        QrAkce.Zadne,
    )
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
private fun ProdejZruseniQrPlneUlozisteMalyDisplejPreview() = Obal(pismo = 1.3f) {
    ProdejObsah(
        prodej("90", KOSIK_QR).copy(qrZapnuto = true, qrHlaska = HlaskaQr.ZruseniSelhalo(plneUloziste = true)),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
private fun QrPoObnovePlneUlozisteMalyDisplejPreview() = Obal(pismo = 1.3f) {
    ZaplaceneQrObsah(
        ZaplaceneQrUi(
            polozky = listOf(ZaplacenaQr("2710000123", 25_000, 1_800_000_000L)),
            hlaska = HlaskaQrPoObnove.PLNE_ULOZISTE,
        ),
        onZaevidovat = {},
        onOdmitnout = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrNejasnyPreview() = Obal { QrObsah(qrStav(nejasny = true), QrAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrBezUctuPreview() = Obal { QrObsah(qrStav(chyba = ChybaQr.UCET_NENASTAVEN), QrAkce.Zadne) }

private val UKAZKOVY_PRODEJCE = FormularProdejce(
    jmeno = "Jan Novák",
    adresa = "Stánková 1, 110 00 Praha",
    ico = "12345679",
    ucet = "19-2000145399/0800",
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejceNastaveniPreview() = Obal {
    ProdejceObsah(ProdejceUiState(nacitam = false, formular = UKAZKOVY_PRODEJCE), false, ProdejceAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejceOnboardingPrazdnyPreview() = Obal(tmave = true) {
    ProdejceObsah(ProdejceUiState(nacitam = false), true, ProdejceAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejceChybyPreview() = Obal(pismo = 1.3f) {
    ProdejceObsah(
        ProdejceUiState(
            nacitam = false,
            formular = UKAZKOVY_PRODEJCE.copy(jmeno = "", ucet = "19-2000145399/0801"),
            chyby = mapOf(
                PoleProdejce.JMENO to ChybaPoleProdejce.Povinne,
                PoleProdejce.IBAN to ChybaPoleProdejce.Ucet(ChybaUctu.CISLO_KONTROLNI_SOUCET),
            ),
        ),
        false,
        ProdejceAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejceVarovaniUctuPreview() = Obal {
    ProdejceObsah(
        ProdejceUiState(
            nacitam = false,
            formular = UKAZKOVY_PRODEJCE,
            varovaniUctu = setOf(VarovaniUctu.VNITRNI_MOD11),
        ),
        false,
        ProdejceAkce.Zadne,
    )
}

// --- Karta času a potvrzení bez PINu (docs/36 kap. 2.1, 3.2) ---

/** Ukázková karta času a dialog z vlastního UI modelu (bez tokenu a bez testovacích továren). */
private fun casUi(
    duvod: DuvodNeverohodnehoCasu,
    potvrditLze: Boolean = true,
    kryje: Set<DuvodNeverohodnehoCasu> = emptySet(),
    dialogVstup: String? = null,
    hlaska: HlaskaCasu? = null,
): PotvrzeniCasuUi {
    val karta = KartaCasuUi(
        duvod = duvod,
        lzePotvrdit = potvrditLze,
        aktualniCas = 1_800_000_000L,
        ocekavanyCas = 1_799_999_100L,
        casPoslednihoZaznamu = 1_800_000_900L,
        casFs = 1_800_000_900L,
        rok = 2027,
        aktualniRok = 2027,
        kryje = kryje,
    )
    val dialog = dialogVstup?.let {
        DialogCasu(
            token = null,
            duvod = duvod,
            casPoslednihoZaznamu = karta.casPoslednihoZaznamu,
            rok = karta.rok,
            aktualniRok = karta.aktualniRok,
            datum = "15.01.2027",
            vstup = it,
            hlaska = hlaska,
        )
    }
    return PotvrzeniCasuUi(karta = karta, dialog = dialog)
}

private val NASTAVIT_CAS = NastaveniCasuUi(tlacitko = true)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKartaCasuOdchylkaPreview() = Obal {
    ProdejObsah(
        prodej("90", KOSIK_QR, nastaveniCasu = NASTAVIT_CAS).copy(
            qrZapnuto = true,
            cas = casUi(
                DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS,
                kryje = setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM),
            ),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKartaCasuPredPoslednimTmavyPreview() = Obal(tmave = true) {
    ProdejObsah(
        prodej("90", KOSIK_QR, nastaveniCasu = NASTAVIT_CAS).copy(
            cas = casUi(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKartaCasuBezTokenuIosPreview() = Obal {
    ProdejObsah(
        prodej("90", KOSIK_QR, nastaveniCasu = NastaveniCasuUi(navod = NavodCasu.IOS)).copy(
            cas = casUi(DuvodNeverohodnehoCasu.PRED_CASEM_FS, potvrditLze = false),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejKartaCasuPismo130Preview() = Obal(pismo = 1.3f) {
    ProdejObsah(
        prodej("90", KOSIK_QR, nastaveniCasu = NASTAVIT_CAS).copy(
            cas = casUi(
                DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS,
                kryje = setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM),
            ),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejDialogCasuPreview() = Obal {
    ProdejObsah(
        prodej("90", KOSIK_QR, nastaveniCasu = NASTAVIT_CAS).copy(
            cas = casUi(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, dialogVstup = "15.01."),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejDialogCasuSpatneDatumTmavyPreview() = Obal(tmave = true) {
    ProdejObsah(
        prodej("90", KOSIK_QR, nastaveniCasu = NASTAVIT_CAS).copy(
            cas = casUi(
                DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
                dialogVstup = "16.01.2027",
                hlaska = HlaskaCasu.DB,
            ),
        ),
        true,
        ProdejAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun QrKartaCasuPreview() = Obal {
    QrObsah(
        qrStav(hlaska = HlaskaZaplaceno.NEVEROHODNY_CAS).copy(
            nastaveniCasu = NASTAVIT_CAS,
            cas = casUi(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM),
        ),
        QrAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StavEetKartaCasuPreview() = Obal(tmave = true) {
    StavEetObsah(
        StavEetUiState(
            nastaveniCasu = NASTAVIT_CAS,
            potvrzeniCasu = casUi(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS),
        ),
        StavEetAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProdejChipZjistujiPreview() = Obal {
    ProdejObsah(prodej("90", KOSIK_QR, chip = ChipFronty.Zjistuji), true, ProdejAkce.Zadne)
}

// --- U10: produkční onboarding, dialog klonu, K1, test spojení ---

private val PRODUKCNI_ZARIZENI = OnboardingUiState(
    produkce = true,
    faze = FazeUdaju.ZARIZENI,
    certifikatAktivni = true,
    formular = FormularUdaju("CZ12345678", "11", "MOBIL-A2B3"),
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun OnboardingProdukceOdpovedPreview() = Obal {
    OnboardingObsah(
        KrokOnboardingu.UDAJE,
        PRODUKCNI_ZARIZENI.copy(zarizeni = ZarizeniUiState(drivePouzivano = true, drivePouzitaZ = "3")),
        CertifikatUiState(),
        null,
        OnboardingAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun OnboardingProdukceVolbaZPreview() = Obal(tmave = true, pismo = 1.3f) {
    OnboardingObsah(
        KrokOnboardingu.UDAJE,
        PRODUKCNI_ZARIZENI.copy(
            zarizeni = ZarizeniUiState(
                drivePouzivano = false,
                volba = VolbaZ(emptyList(), emptyList(), listOf(1, 2, 4, 5, 6, 7, 8, 9)),
                vybraneZ = 4,
            ),
        ),
        CertifikatUiState(),
        null,
        OnboardingAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun OnboardingProdukceNeuplnaVolbaPreview() = Obal {
    OnboardingObsah(
        KrokOnboardingu.UDAJE,
        PRODUKCNI_ZARIZENI.copy(
            zarizeni = ZarizeniUiState(
                drivePouzivano = true,
                volba = VolbaZ(emptyList(), listOf(Neuplnost.HodinyNeverohodne), listOf(2, 3, 6)),
            ),
        ),
        CertifikatUiState(),
        null,
        OnboardingAkce.Zadne,
    )
}

private fun dialogKlonu(
    d: DuvodRozhodnuti,
    puvodni: Boolean = false,
    zmen: (DialogZarizeniUi) -> DialogZarizeniUi = { it },
) = zmen(
    DialogZarizeniUi(
        duvod = d,
        puvodniTelefonPovolen = puvodni,
        faze = FazeDialogu.VOLBA,
        volba = VolbaZ(emptyList(), emptyList(), listOf(1, 2, 4, 5, 6, 8, 9)),
        vybraneZ = 4,
    ),
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DialogKlonuJinaInstalacePreview() = Obal {
    RozhodnutiZarizeniDialog(
        dialogKlonu(DuvodRozhodnuti.JINA_INSTALACE) { it.copy(puvodniProdava = true, idPokl = "MOBIL-K7X2") },
        AkceZarizeni(),
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DialogObnovaIPhonePreview() = Obal {
    RozhodnutiZarizeniDialog(
        dialogKlonu(DuvodRozhodnuti.OBNOVA) {
            it.copy(
                volba = VolbaZ(emptyList(), listOf(Neuplnost.TrezorMuzeBytStary), listOf(2, 3, 5, 6)),
                vybraneZ = null,
                posledniCislo = "2740000123",
            )
        },
        AkceZarizeni(),
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DialogKlonuZnackaChybiAndroidPreview() = Obal(tmave = true) {
    RozhodnutiZarizeniDialog(dialogKlonu(DuvodRozhodnuti.ZNACKA_CHYBI, puvodni = true), AkceZarizeni())
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DialogKlonuK1Preview() = Obal(pismo = 1.3f) {
    RozhodnutiZarizeniDialog(
        dialogKlonu(DuvodRozhodnuti.RESTART_RADY) {
            it.copy(
                faze = FazeDialogu.QR_OTAZKA,
                qr = QrRezervace("2710000007", Halere(18_000), Halere(18_000), 1_800_000_000L),
                hlaska = HlaskaZarizeni.QR_NEZAPSANO,
            )
        },
        AkceZarizeni(),
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun TestSpojeniOkPreview() = Obal {
    TestSpojeniKrokObsah(
        StavTestu.Hotovo(VysledekTestu(DruhTestu.SPOJENI_NAVAZANO)),
        produkce = false,
        titulek = "Krok 5 z 5",
        akce = AkceTestu.Zadne,
        onZpet = {},
        onDokoncit = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun TestSpojeniChybaNastaveniPreview() = Obal(tmave = true) {
    TestSpojeniKrokObsah(
        StavTestu.Hotovo(VysledekTestu(DruhTestu.NASTAVENI_EIC_A_JEDNOTKA)),
        produkce = false,
        titulek = "Krok 5 z 5",
        akce = AkceTestu.Zadne,
        onZpet = {},
        onDokoncit = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun TestSpojeniProdukceZavrenoPreview() = Obal(pismo = 1.3f) {
    TestSpojeniKrokObsah(
        StavTestu.Hotovo(VysledekTestu(DruhTestu.ZAVRENO)),
        produkce = true,
        titulek = "Krok 5 z 5",
        akce = AkceTestu.Zadne,
        onZpet = {},
        onDokoncit = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun TestSpojeniBeziPreview() = Obal {
    TestSpojeniKrokObsah(StavTestu.Bezi, false, "Krok 5 z 5", AkceTestu.Zadne, {}, {})
}
