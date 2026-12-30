@file:OptIn(JenProTesty::class)
@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview zkušebního režimu (docs/45 kap. 3.4)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.qr.QrKoder
import cz.ok3nko.pokladna.core.qr.QrPlatba
import cz.ok3nko.pokladna.core.qr.VysledekQr
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.historie.HistorieAkce
import cz.ok3nko.pokladna.historie.HistorieObsah
import cz.ok3nko.pokladna.historie.HistorieUiState
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.Pripravenost
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.nastaveni.NastaveniObsah
import cz.ok3nko.pokladna.nastaveni.NastaveniUiState
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniAkce
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniObsah
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniUiState
import cz.ok3nko.pokladna.potvrzeni.RadekEet
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.prodej.ProdejAkce
import cz.ok3nko.pokladna.prodej.ProdejObsah
import cz.ok3nko.pokladna.prodej.ProdejUiState
import cz.ok3nko.pokladna.prodej.RadekKosiku
import cz.ok3nko.pokladna.qr.QrAkce
import cz.ok3nko.pokladna.qr.QrObsah
import cz.ok3nko.pokladna.qr.QrUiState
import cz.ok3nko.pokladna.start.DruhChybyEvidence
import cz.ok3nko.pokladna.start.StartObsah
import cz.ok3nko.pokladna.start.StartStav
import cz.ok3nko.pokladna.staveet.StavEetAkce
import cz.ok3nko.pokladna.staveet.StavEetObsah
import cz.ok3nko.pokladna.staveet.StavEetUiState
import cz.ok3nko.pokladna.ui.components.ZkusebniPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.uzaverka.FazeUzaverky
import cz.ok3nko.pokladna.uzaverka.PredchoziUzaverka
import cz.ok3nko.pokladna.uzaverka.UzaverkaAkce
import cz.ok3nko.pokladna.uzaverka.UzaverkaObsah
import cz.ok3nko.pokladna.uzaverka.UzaverkaUiState
import cz.ok3nko.pokladna.zkouska.Brana
import cz.ok3nko.pokladna.zkouska.ChybaKoreneObsah
import cz.ok3nko.pokladna.zkouska.DruhUpozorneni
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.NavratAkce
import cz.ok3nko.pokladna.zkouska.NavratObsah
import cz.ok3nko.pokladna.zkouska.PruhOstrychUpozorneni
import cz.ok3nko.pokladna.zkouska.UpozorneniOstre

// Hlavní obrazovky ve zkušebním vzhledu (docs/45 kap. 3.4): oranžové téma + velký pruh, jediná paleta pro světlý i
// tmavý režim systému a písmo
// 200 %. Stejné nastavení jako v `PokladnaApp`: `PokladnaTheme(zkusebni = true)`, `LocalZkusebni`, `ZkusebniPruh`.

private const val T0 = 1_797_341_520L // 15. 12. 2026

@Composable
private fun ZkusebniObal(pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme(zkusebni = true) {
        CompositionLocalProvider(
            LocalDensity provides Density(2.75f, pismo),
            LocalZkusebni provides true,
        ) {
            Column {
                ZkusebniPruh()
                obsah()
            }
        }
    }
}

// --- Prodej ---

private val KAVA = Predvolba(1, "Káva", Halere(4_000))
private val KOLAC = Predvolba(2, "Koláč", Halere(3_500))
private val KOSIK = listOf(RadekKosiku("Káva", 2, Halere(4_000), 1))

private fun prodejZkouska() = ProdejUiState(
    predvolbyNactene = true,
    predvolby = listOf(KAVA, KOLAC, Predvolba(3, "Limonáda", Halere(3_000))),
    kosik = KOSIK,
    vstup = "35",
    rozepsana = RadekKosiku("Zboží", 1, Halere(3_500)),
    pripravenost = Pripravenost(null, emptyList()),
    chip = ChipFronty.NicNeceka,
    qrZapnuto = true,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaProdejPreview() = ZkusebniObal { ProdejObsah(prodejZkouska(), true, ProdejAkce.Zadne) }

@Preview(widthDp = 320, heightDp = 800)
@Composable
private fun ZkouskaProdejPismo200Preview() = ZkusebniObal(pismo = 2f) {
    ProdejObsah(prodejZkouska(), true, ProdejAkce.Zadne)
}

// --- Potvrzení ---

private val TRZBA = HotovaTrzba(TrzbaId(1), "0000000001", T0)

private fun potvrzeniZkouska() =
    PotvrzeniUiState(trzba = TRZBA, celkem = Halere(11_500), eet = RadekEet.ZkusebniProdej, zbyvaS = 7, test = true)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaPotvrzeniPreview() = ZkusebniObal { PotvrzeniObsah(potvrzeniZkouska(), PotvrzeniAkce.Zadne) }

@Preview(widthDp = 320, heightDp = 800)
@Composable
private fun ZkouskaPotvrzeniPismo200Preview() = ZkusebniObal(pismo = 2f) {
    PotvrzeniObsah(potvrzeniZkouska(), PotvrzeniAkce.Zadne)
}

// --- Historie ---

private fun radekZkouska(id: Long, celkem: Long, typ: TypTrzby = TypTrzby.PRODEJ) = RadekHistorie(
    id = TrzbaId(id),
    poradCis = "00000000" + id.toString().padStart(2, '0'),
    cas = T0 - id * 1_200,
    celkem = Halere(if (typ == TypTrzby.STORNO) -celkem else celkem),
    typ = typ,
    hotove = Halere(celkem),
    bezhotovostne = Halere(0),
    zpusob = ZpusobPlatby.HOTOVE,
    stavEet = StavEet.CEKA,
    bezVazby = false,
    lhuta = null,
    vBudoucnosti = false,
)

private fun historieZkouska() = HistorieUiState(
    chip = ChipHistorie.VSE,
    radky = listOf(radekZkouska(3, 11_500), radekZkouska(2, 4_000, TypTrzby.STORNO), radekZkouska(1, 8_000)),
    nacitani = false,
    test = true,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaHistoriePreview() = ZkusebniObal { HistorieObsah(historieZkouska(), HistorieAkce.Zadne) }

@Preview(widthDp = 320, heightDp = 800)
@Composable
private fun ZkouskaHistoriePismo200Preview() = ZkusebniObal(pismo = 2f) {
    HistorieObsah(historieZkouska(), HistorieAkce.Zadne)
}

// --- QR: nápis „UKÁZKA – NELZE ZAPLATIT“ přes kód ---

private val REZERVACE = QrRezervace("0000000002", Halere(11_500), Halere(11_500), T0)

private fun ukazkoveQr() = VysledekQrPlatby.Ok(
    QrPlatba.TEXT_UKAZKY,
    (QrKoder.koduj(QrPlatba.TEXT_UKAZKY) as VysledekQr.Ok).matice,
    Halere(11_500),
    "0000000002",
    QrPlatba.UCET_UKAZKY,
)

private fun qrZkouska() = QrUiState(nacitam = false, rezervace = REZERVACE, qr = ukazkoveQr(), test = true)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaQrPreview() = ZkusebniObal { QrObsah(qrZkouska(), QrAkce.Zadne) }

@Preview(widthDp = 320, heightDp = 800)
@Composable
private fun ZkouskaQrPismo200Preview() = ZkusebniObal(pismo = 2f) { QrObsah(qrZkouska(), QrAkce.Zadne) }

// --- Uzávěrka ---

private fun souhrnZkouska() = TestovaciTovarny.souhrnTrzeb(
    pocetProdeju = 4,
    pocetStoren = 1,
    prodejHotove = Halere(30_000),
    prodejQr = Halere(11_500),
    stornoHotove = Halere(-4_000),
    stornoPrevod = Halere(0),
    vratkyBezVazby = Halere(0),
    pocetPropadlych = 0,
    eetPotvrzeno = 0,
    eetCeka = 5,
    eetOdmitnuto = 0,
    casOd = T0 - 34_000,
    casDo = T0,
)

private fun uzaverkaZkouska() = UzaverkaUiState(
    faze = FazeUzaverky.NAVRH,
    navrh = TestovaciTovarny.navrhUzaverky(
        souhrn = souhrnZkouska(),
        nepotvrzene = emptyList(),
        fronta = TestovaciTovarny.stavFronty { it.copy(cekajici = 5) },
        navrhPocatku = Halere(200_000),
    ),
    predchozi = PredchoziUzaverka.Zadna,
    pocatek = "2000",
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaUzaverkaPreview() = ZkusebniObal { UzaverkaObsah(uzaverkaZkouska(), UzaverkaAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaStavEetPreview() = ZkusebniObal {
    StavEetObsah(StavEetUiState(chip = ChipFronty.NicNeceka, test = true), StavEetAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaNastaveniPreview() = ZkusebniObal {
    NastaveniObsah(NastaveniUiState(), onZpet = {}, onPredvolby = {}, onOtevritDiagnostiku = {})
}

// --- iPhone (docs/56): pruh ostrých upozornění, verze bez ostrého provozu, pojistka kořene ---

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ZkouskaPruhOstrePreview() = ZkusebniObal {
    PruhOstrychUpozorneni(UpozorneniOstre(DruhUpozorneni.PRES_24H, pocet = 3), onUkoncit = {})
    ProdejObsah(prodejZkouska(), true, ProdejAkce.Zadne)
}

@Preview(widthDp = 320, heightDp = 400)
@Composable
private fun ZkouskaPruhOstrePismo200Preview() = ZkusebniObal(pismo = 2f) {
    PruhOstrychUpozorneni(UpozorneniOstre(DruhUpozorneni.CAS_BLOKUJE), onUkoncit = {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StartJenZkouskaPreview() = PokladnaTheme {
    Surface { StartObsah(StartStav.Evidence(DruhChybyEvidence.OSTRY_PROVOZ_NEDOSTUPNY, null), onZkusit = {}) }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun NavratBezOstrehoProvozuPreview() = PokladnaTheme {
    Surface { NavratObsah(Brana.NEDOSTUPNO, nezacala = false, NavratAkce.Zadne) }
}

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun ZkouskuNejdeOtevritPreview() = PokladnaTheme { Surface { ChybaKoreneObsah(onUkoncit = {}) } }
