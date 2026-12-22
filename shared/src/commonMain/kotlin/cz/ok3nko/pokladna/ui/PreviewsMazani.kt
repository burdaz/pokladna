@file:OptIn(JenProTesty::class)
@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview ročního mazání (360×800, 320 dp, písmo 130 %)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.export.ExportAkce
import cz.ok3nko.pokladna.export.ExportObsah
import cz.ok3nko.pokladna.export.ExportUiState
import cz.ok3nko.pokladna.export.KartaRoku
import cz.ok3nko.pokladna.export.StavRoku
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.jadro.NavrhRoku
import cz.ok3nko.pokladna.mazani.DuvodNelze
import cz.ok3nko.pokladna.mazani.FazeMazani
import cz.ok3nko.pokladna.mazani.MazaniAkce
import cz.ok3nko.pokladna.mazani.MazaniObsah
import cz.ok3nko.pokladna.mazani.MazaniUiState
import cz.ok3nko.pokladna.mazani.ProblemMazani
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private const val T0 = 1_832_000_000L // leden 2028

private val prehled = PrehledMazani(
    rok = 2027,
    prekazky = emptySet(),
    odmitnute = 0,
    pocetTrzeb = 15_290,
    pocetCisel = 15_321,
    prevedeStoren = 2,
    mimoUzaverku = 14,
    odlozeneDb = 1,
    poObnove = true,
    castka = Halere(123_456_700),
)

private val navrh = NavrhRoku(prehled, T0, "trzby_2027_cz.ok3nko.pokladna_export-000012_v1.csv")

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

@Composable
private fun Obrazovka(stav: MazaniUiState, tok: StavToku = StavToku.Klid) = MazaniObsah(stav, tok, MazaniAkce())

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MazaniKopiePreview() = Obal {
    Obrazovka(MazaniUiState(2027, FazeMazani.Kopie(prehled)))
}

@Preview(widthDp = 320, heightDp = 640)
@Composable
private fun MazaniKopieUzkaPreview() = Obal(tmave = true, pismo = 1.3f) {
    Obrazovka(MazaniUiState(2027, FazeMazani.Kopie(prehled), ProblemMazani.Vyprsel))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MazaniSouhrnPreview() = Obal {
    Obrazovka(MazaniUiState(2027, FazeMazani.Souhrn(navrh, Halere(123_456_700))))
}

@Preview(widthDp = 320, heightDp = 640)
@Composable
private fun MazaniSouhrnUzkyPreview() = Obal(pismo = 1.3f) {
    Obrazovka(MazaniUiState(2027, FazeMazani.Souhrn(navrh, null), ProblemMazani.MaloMista(24)))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MazaniDialogPreview() = Obal {
    Obrazovka(MazaniUiState(2027, FazeMazani.Souhrn(navrh, Halere(123_456_700)), dialog = true, opsano = "202"))
}

@Preview(widthDp = 320, heightDp = 640)
@Composable
private fun MazaniDialogUzkyPreview() = Obal(tmave = true, pismo = 1.3f) {
    Obrazovka(MazaniUiState(2027, FazeMazani.Souhrn(navrh, Halere(0)), dialog = true, opsano = "2027"))
}

@Preview(widthDp = 320, heightDp = 640)
@Composable
private fun MazaniPrubehPreview() = Obal(pismo = 1.3f) {
    Obrazovka(MazaniUiState(2027, FazeMazani.Maze))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MazaniHotovoPreview() = Obal {
    val smazany = SmazanyRok(2027, 15_290, 15_321, T0, navrh.nazevSouboru, "3fa81c0e")
    Obrazovka(MazaniUiState(2027, FazeMazani.Hotovo(smazany, exportyZnovu = true)))
}

@Preview(widthDp = 320, heightDp = 640)
@Composable
private fun MazaniNelzePreview() = Obal(pismo = 1.3f) {
    val duvody = listOf(
        DuvodNelze.DalsiProdej,
        DuvodNelze.OdmitnuteTrzby(3),
        DuvodNelze.QrVNovemRoce,
    )
    Obrazovka(MazaniUiState(2027, FazeMazani.Nelze(duvody)))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MazaniStarsiUvizlPreview() = Obal(tmave = true) {
    Obrazovka(MazaniUiState(2028, FazeMazani.Nelze(listOf(DuvodNelze.StarsiUvizl(2027, odmitnute = true)))))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MazaniNovyExportPreview() = Obal {
    Obrazovka(MazaniUiState(2027, FazeMazani.Kopie(prehled), ProblemMazani.NovyExport))
}

@Preview(widthDp = 320, heightDp = 800)
@Composable
private fun ExportSeSmazanymRokemPreview() = Obal(pismo = 1.3f) {
    val karta = KartaRoku(
        TestovaciTovarny.rokEvidence(rok = 2028, pocetCisel = 120, pocetTrzeb = 118),
        StavRoku.Overeno(3, T0, "3fa81c0e"),
    )
    val stav = ExportUiState(
        nacita = false,
        karty = listOf(karta),
        smazane = listOf(SmazanyRok(2027, 15_290, 15_321, T0, navrh.nazevSouboru, "3fa81c0e")),
    )
    ExportObsah(stav, StavToku.Klid, neulozeno = false, akce = ExportAkce.Zadne)
}
