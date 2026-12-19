@file:OptIn(JenProTesty::class)
@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview Uzávěrky (světlý/tmavý režim, písmo 130 %)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.prodej.MenuProdeje
import cz.ok3nko.pokladna.prodej.MenuProdejeAkce
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.uzaverka.ChybaHotovosti
import cz.ok3nko.pokladna.uzaverka.ChybaNacteni
import cz.ok3nko.pokladna.uzaverka.ChybaUzaverek
import cz.ok3nko.pokladna.uzaverka.DetailUzaverkyAkce
import cz.ok3nko.pokladna.uzaverka.DetailUzaverkyObsah
import cz.ok3nko.pokladna.uzaverka.DetailUzaverkyUiState
import cz.ok3nko.pokladna.uzaverka.FazeUzaverky
import cz.ok3nko.pokladna.uzaverka.HlaskaUzaverky
import cz.ok3nko.pokladna.uzaverka.PredchoziUzaverka
import cz.ok3nko.pokladna.uzaverka.UzaverkaAkce
import cz.ok3nko.pokladna.uzaverka.UzaverkaObsah
import cz.ok3nko.pokladna.uzaverka.UzaverkaUiState
import cz.ok3nko.pokladna.uzaverka.UzaverkySeznamAkce
import cz.ok3nko.pokladna.uzaverka.UzaverkySeznamObsah
import cz.ok3nko.pokladna.uzaverka.UzaverkySeznamUiState
import cz.ok3nko.pokladna.uzaverka.ZalozkaUzaverky

private const val T0 = 1_797_341_520L // 15. 12. 2026

private fun kc(k: Long) = Halere(k * 100)

private fun souhrn(
    prodeju: Int = 23,
    storen: Int = 2,
    hotove: Long = 4_200,
    qr: Long = 1_230,
    ceka: Int = 1,
    odmitnuto: Int = 1,
    propadlych: Int = 3,
): SouhrnTrzeb = TestovaciTovarny.souhrnTrzeb(
    pocetProdeju = prodeju,
    pocetStoren = storen,
    prodejHotove = kc(hotove),
    prodejQr = kc(qr),
    stornoHotove = if (storen > 0) kc(-80) else kc(0),
    stornoPrevod = if (storen > 0) kc(-50) else kc(0),
    vratkyBezVazby = if (storen > 0) kc(-30) else kc(0),
    pocetPropadlych = propadlych,
    eetPotvrzeno = prodeju + storen - ceka - odmitnuto,
    eetCeka = ceka,
    eetOdmitnuto = odmitnuto,
    casOd = T0 - 34_000,
    casDo = T0,
)

private fun prazdnySouhrn() = souhrn(prodeju = 0, storen = 0, ceka = 0, odmitnuto = 0, propadlych = 0)

private val NEPOTVRZENE = listOf(
    TestovaciTovarny.trzbaKratce(1, "2610000140", StavEet.ODMITNUTA, kc(120), T0 - 1_000),
    TestovaciTovarny.trzbaKratce(2, "2610000141", StavEet.CEKA, kc(80), T0 - 500),
)

private fun navrh(s: SouhrnTrzeb = souhrn(), nepotvrzene: Boolean = true, fronta: Boolean = true) =
    TestovaciTovarny.navrhUzaverky(
        souhrn = s,
        nepotvrzene = if (nepotvrzene) NEPOTVRZENE else emptyList(),
        fronta = TestovaciTovarny.stavFronty {
            if (fronta) it.copy(cekajici = 3, po24h = 1, blokace = setOf(Blokace.SYSTEMOVA)) else it
        },
        navrhPocatku = kc(2_000),
    )

private fun stavSmeny(
    n: NavrhUzaverky = navrh(),
    pocatek: String = "2000",
    konec: String = "",
    rozdil: Halere? = null,
) = UzaverkaUiState(
    faze = FazeUzaverky.NAVRH,
    navrh = n,
    predchozi = PredchoziUzaverka.Cas(T0 - 86_000),
    pocatek = pocatek,
    konec = konec,
    rozdil = rozdil,
)

private fun uzaverka(s: SouhrnTrzeb = souhrn(), pocatek: Halere? = kc(2_000), konec: Halere? = kc(6_000)): Uzaverka =
    TestovaciTovarny.uzaverka(
        id = 7,
        vytvoreno = T0,
        souhrn = s,
        frontaCeka = 3,
        frontaPo24h = 1,
        frontaOdmitnuto = 1,
        blokace = setOf(Blokace.SYSTEMOVA),
        hotovostPocatek = pocatek,
        hotovostKonec = konec,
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

// --- Uzávěrka ---

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaSmenaPreview() = Obal {
    UzaverkaObsah(stavSmeny(konec = "6000", rozdil = Halere(-12_050)), UzaverkaAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaSmenaTmavaPreview() = Obal(tmave = true) {
    UzaverkaObsah(stavSmeny(konec = "6120", rozdil = Halere(0)), UzaverkaAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaSmenaVelkePismoPreview() = Obal(pismo = 1.3f) {
    UzaverkaObsah(stavSmeny(konec = "6170", rozdil = kc(50)), UzaverkaAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaDialogPreview() = Obal(pismo = 1.3f) {
    UzaverkaObsah(stavSmeny().copy(dialog = true), UzaverkaAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaPrazdnaPreview() = Obal {
    UzaverkaObsah(
        stavSmeny(navrh(souhrn(prodeju = 0, storen = 0, ceka = 0, odmitnuto = 0, propadlych = 2), false, false)),
        UzaverkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaNacitaniPreview() = Obal {
    UzaverkaObsah(UzaverkaUiState(faze = FazeUzaverky.NACITA), UzaverkaAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaChybaPreview() = Obal {
    UzaverkaObsah(UzaverkaUiState(faze = FazeUzaverky.NAVRH, chyba = ChybaNacteni.CHYBA), UzaverkaAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaOtevrenaQrPreview() = Obal {
    UzaverkaObsah(
        stavSmeny().copy(hlaska = HlaskaUzaverky.OtevrenaRezervace("2610000150")),
        UzaverkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaChybaHotovostiPreview() = Obal(pismo = 1.3f) {
    UzaverkaObsah(
        stavSmeny(pocatek = "2000", konec = "12,5").copy(chybaKonec = ChybaHotovosti.NEPLATNA),
        UzaverkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkaDnesPreview() = Obal {
    UzaverkaObsah(
        UzaverkaUiState(zalozka = ZalozkaUzaverky.DNES, faze = FazeUzaverky.NAVRH, dnes = souhrn()),
        UzaverkaAkce.Zadne,
    )
}

// --- Seznam ---

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkySeznamPreview() = Obal {
    UzaverkySeznamObsah(
        UzaverkySeznamUiState(
            radky = listOf(
                uzaverka(),
                TestovaciTovarny.uzaverka(id = 6, vytvoreno = T0 - 86_400, souhrn = souhrn(ceka = 1, odmitnuto = 0)),
                TestovaciTovarny.uzaverka(id = 5, vytvoreno = T0 - 172_800, souhrn = souhrn(ceka = 0, odmitnuto = 0)),
                TestovaciTovarny.uzaverka(id = 4, vytvoreno = T0 - 259_200, souhrn = prazdnySouhrn()),
            ),
            nacita = false,
        ),
        UzaverkySeznamAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkySeznamTmavyVelkePismoPreview() = Obal(tmave = true, pismo = 1.3f) {
    UzaverkySeznamObsah(
        UzaverkySeznamUiState(radky = listOf(uzaverka()), nacita = false),
        UzaverkySeznamAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkySeznamPrazdnyPreview() = Obal {
    UzaverkySeznamObsah(UzaverkySeznamUiState(nacita = false), UzaverkySeznamAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UzaverkySeznamChybaPreview() = Obal {
    UzaverkySeznamObsah(UzaverkySeznamUiState(nacita = false, chyba = ChybaUzaverek.CHYBA), UzaverkySeznamAkce.Zadne)
}

// --- Detail ---

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailUzaverkyNovaPreview() = Obal {
    DetailUzaverkyObsah(
        DetailUzaverkyUiState(uzaverka = uzaverka(), nacita = false),
        nova = true,
        akce = DetailUzaverkyAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailUzaverkyTmavyVelkePismoPreview() = Obal(tmave = true, pismo = 1.3f) {
    DetailUzaverkyObsah(
        DetailUzaverkyUiState(uzaverka = uzaverka(konec = null), nacita = false),
        nova = false,
        akce = DetailUzaverkyAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailUzaverkyNenalezenaPreview() = Obal {
    DetailUzaverkyObsah(
        DetailUzaverkyUiState(nacita = false, chyba = ChybaUzaverek.NENALEZENO),
        nova = false,
        akce = DetailUzaverkyAkce.Zadne,
    )
}

// --- Menu Prodeje ---

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MenuProdejePreview() = Obal { MenuProdeje(jenOvereni = false, akce = MenuProdejeAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MenuProdejeJenOvereniPreview() = Obal(tmave = true, pismo = 1.3f) {
    MenuProdeje(jenOvereni = true, akce = MenuProdejeAkce.Zadne)
}
