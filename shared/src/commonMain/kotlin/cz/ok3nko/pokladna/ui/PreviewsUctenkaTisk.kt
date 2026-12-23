@file:Suppress("MagicNumber", "TooManyFunctions") // sada @Preview tisku na obrazovce Účtenka (docs/47 kap. 8.1)

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.printing.BluetoothPlatformy
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.uctenka.DostupnostTisku
import cz.ok3nko.pokladna.uctenka.FazeUctenky
import cz.ok3nko.pokladna.uctenka.PrubehUctenky
import cz.ok3nko.pokladna.uctenka.TiskUctenky
import cz.ok3nko.pokladna.uctenka.UctenkaAkce
import cz.ok3nko.pokladna.uctenka.UctenkaObsah
import cz.ok3nko.pokladna.uctenka.UctenkaUiState
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private val UCTENKA = Uctenka(
    listOf(
        Radek.Nadpis("Stánek U Lípy"),
        Radek.Oddelovac,
        Radek.Polozka("Párek v rohlíku", "2 × 45,00", "90,00"),
        Radek.Hodnota("CELKEM", "90,00 Kč", tucne = true),
    ),
)

private object BluetoothBezOpravneni : BluetoothPlatformy {
    override fun stav() = StavBluetoothUi.CHYBI_OPRAVNENI
    override fun zadejOpravneni() = Unit
    override fun zapni() = true
    override fun otevriParovani() = true
    override fun otevriNastaveniAplikace() = true
}

@Composable
private fun Nahled(
    prubeh: PrubehUctenky = PrubehUctenky.Nic,
    dostupnost: DostupnostTisku = DostupnostTisku.OVERENA,
    kopie: Boolean = false,
    pismo: Float = 1f,
) {
    PokladnaTheme {
        val hustota = Density(LocalDensity.current.density, pismo)
        CompositionLocalProvider(LocalDensity provides hustota) {
            UctenkaObsah(
                UctenkaUiState(
                    faze = FazeUctenky.HOTOVO,
                    uctenka = UCTENKA,
                    dalsiVydaniJeKopie = kopie,
                    tisk = TiskUctenky(dostupnost, prubeh),
                ),
                UctenkaAkce.Zadne,
                bluetooth = BluetoothStav(BluetoothBezOpravneni),
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskOverenaPreview() = Nahled()

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskBezTiskarnyPreview() = Nahled(dostupnost = DostupnostTisku.BEZ_OVERENE)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskOdesilaniPreview() = Nahled(PrubehUctenky.Odesilani(120, 300))

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskHotovoPreview() = Nahled(PrubehUctenky.Hotovo(kopie = false, nouzove = false), kopie = true)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskCiziPreview() = Nahled(PrubehUctenky.CiziUloha(zkusebniStranka = false))

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskChybaPismo13Preview() = Nahled(
    PrubehUctenky.Chyba(ChybaTisku.PRERUSENO, vydaniZapsano = true),
    kopie = true,
    pismo = 1.3f,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTiskOpravneniPismo20Preview() = Nahled(
    PrubehUctenky.Chyba(ChybaTisku.CHYBI_OPRAVNENI, vydaniZapsano = false),
    pismo = 2f,
)
