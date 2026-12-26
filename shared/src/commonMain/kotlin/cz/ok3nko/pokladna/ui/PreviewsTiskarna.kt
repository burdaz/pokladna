@file:Suppress("MagicNumber", "TooManyFunctions") // sada @Preview Nastavení › Tiskárna (docs/47 kap. 7.1)

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.nastaveni.tiskarna.AkceTiskarny
import cz.ok3nko.pokladna.nastaveni.tiskarna.PokrocileUi
import cz.ok3nko.pokladna.nastaveni.tiskarna.PoleProfilu
import cz.ok3nko.pokladna.nastaveni.tiskarna.TiskUi
import cz.ok3nko.pokladna.nastaveni.tiskarna.TiskarnaObsah
import cz.ok3nko.pokladna.nastaveni.tiskarna.TiskarnaUiState
import cz.ok3nko.pokladna.nastaveni.tiskarna.VyberUi
import cz.ok3nko.pokladna.nastaveni.tiskarna.ZpravaTiskarny
import cz.ok3nko.pokladna.printing.BleCil
import cz.ok3nko.pokladna.printing.BluetoothPlatformy
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private val PROFIL = ProfilTiskarny(
    druh = DruhPripojeni.SPP,
    adresa = "00:11:22:33:44:55",
    nazev = "PT-210",
    overeno = true,
    zmerenoBps = 960,
)

private val KANDIDATI = listOf(
    KandidatTiskarny(DruhPripojeni.SPP, "A", "PT-210_A1B2", "…:A1:B2", null, pravdepodobneTiskarna = true),
    KandidatTiskarny(DruhPripojeni.SPP, "B", "", "…:0C:4F", null, pravdepodobneTiskarna = false),
    KandidatTiskarny(DruhPripojeni.SPP, "C", "Sluchátka", "…:77:10", null, false, jineZarizeni = true),
)

private class BluetoothNahled(private val stav: StavBluetoothUi) : BluetoothPlatformy {
    override fun stav() = stav
    override fun zadejOpravneni() = Unit
    override fun zapni() = true
    override fun otevriParovani() = true
    override fun otevriNastaveniAplikace() = true
}

@Composable
private fun Nahled(
    stav: TiskarnaUiState,
    bluetooth: StavBluetoothUi = StavBluetoothUi.ZAPNUTY,
    tmave: Boolean = false,
    pismo: Float = 1f,
) {
    PokladnaTheme(darkTheme = tmave) {
        val hustota = Density(LocalDensity.current.density, pismo)
        CompositionLocalProvider(LocalDensity provides hustota) {
            TiskarnaObsah(stav, BluetoothStav(BluetoothNahled(bluetooth)), onZpet = {}, akce = AkceTiskarny())
        }
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaZadnaPreview() = Nahled(TiskarnaUiState(nacteno = true))

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaOverenaPreview() = Nahled(TiskarnaUiState(nacteno = true, profil = PROFIL))

/** Pomalý tisk přes BLE: varování, „Zrychlit tisk“ a rychlý text nad kartou. */
@Preview(widthDp = 320, heightDp = 560)
@Composable
private fun TiskarnaZrychleniPreview() = Nahled(
    TiskarnaUiState(
        nacteno = true,
        profil = ProfilTiskarny(
            druh = DruhPripojeni.BLE,
            adresa = "00:11:22:33:44:55",
            nazev = "PTP-II",
            prodlevaMs = 0,
            overeno = true,
            zmerenoBps = 500,
            ble = BleCil("ff00", "ff02", sOdezvou = true),
        ),
    ),
)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaVyberPreview() =
    Nahled(TiskarnaUiState(nacteno = true, vyber = VyberUi(otevreny = true, sparovane = KANDIDATI)))

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaBezOpravneniPreview() = Nahled(
    TiskarnaUiState(nacteno = true, vyber = VyberUi(otevreny = true)),
    bluetooth = StavBluetoothUi.CHYBI_OPRAVNENI,
)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaTiskPreview() =
    Nahled(TiskarnaUiState(nacteno = true, profil = PROFIL, tisk = TiskUi.Odesilani(120, 300)))

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaOtazkaPreview() =
    Nahled(TiskarnaUiState(nacteno = true, profil = PROFIL.copy(overeno = false), tisk = TiskUi.Otazka(12_000)))

@Preview(widthDp = 320, heightDp = 560)
@Composable
private fun TiskarnaOtazkaMalyDisplejPreview() = Nahled(
    TiskarnaUiState(nacteno = true, profil = PROFIL.copy(overeno = false), tisk = TiskUi.Otazka(12_000)),
    pismo = 1.3f,
)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaChybaTmavaPreview() = Nahled(
    TiskarnaUiState(
        nacteno = true,
        profil = PROFIL,
        tisk = TiskUi.Chyba(ChybaTisku.NEDOSTUPNA),
        zprava = ZpravaTiskarny.Vraceno,
    ),
    tmave = true,
)

@Preview(widthDp = 360, heightDp = 1400)
@Composable
private fun TiskarnaPokrocilePreview() = Nahled(
    TiskarnaUiState(
        nacteno = true,
        profil = PROFIL,
        pokrocile = PokrocileUi(
            mapOf(
                PoleProfilu.SIRKA to "300",
                PoleProfilu.ZNAKU to "32",
                PoleProfilu.BLOK to "256",
                PoleProfilu.PRODLEVA to "10",
            ),
            chyby = setOf(PoleProfilu.SIRKA),
        ),
    ),
)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun TiskarnaPotvrzeniPreview() = Nahled(
    TiskarnaUiState(
        nacteno = true,
        vyber = VyberUi(otevreny = true, sparovane = KANDIDATI),
        potvrditKandidata = KANDIDATI[1],
    ),
)

private val OKOLI = listOf(
    KandidatTiskarny(DruhPripojeni.BLE, "D", "PTP-II", "…:0D:1E", -55, pravdepodobneTiskarna = true),
    KandidatTiskarny(DruhPripojeni.BLE, "E", "Hodinky", "…:51:E0", -70, pravdepodobneTiskarna = false),
)

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun TiskarnaHledaniPreview() = Nahled(
    TiskarnaUiState(
        nacteno = true,
        vyber = VyberUi(
            otevreny = true,
            sparovane = KANDIDATI.take(1),
            lzeHledat = true,
            okoli = OKOLI,
            hledani = true,
        ),
    ),
)
