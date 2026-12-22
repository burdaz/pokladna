@file:OptIn(JenProTesty::class)
@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview Exportu dat (světlý/tmavý režim, písmo 130 %)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.export.ChybaNacteniExportu
import cz.ok3nko.pokladna.export.ChybaToku
import cz.ok3nko.pokladna.export.CilAkce
import cz.ok3nko.pokladna.export.ExportAkce
import cz.ok3nko.pokladna.export.ExportObsah
import cz.ok3nko.pokladna.export.ExportUiState
import cz.ok3nko.pokladna.export.KartaRoku
import cz.ok3nko.pokladna.export.PrikazExportu
import cz.ok3nko.pokladna.export.PripominkaExportu
import cz.ok3nko.pokladna.export.PripominkaExportuObsah
import cz.ok3nko.pokladna.export.StavRoku
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.VysledekToku
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private const val T0 = 1_797_341_520L // 15. 12. 2026

private fun karta(rok: Int, stav: StavRoku, nepotvrzene: Int = 0, prekazky: Set<PrekazkaUplnosti> = emptySet()) =
    KartaRoku(
        TestovaciTovarny.rokEvidence(
            rok = rok,
            pocetCisel = 5_321,
            pocetTrzeb = 5_290,
            nepotvrzene = nepotvrzene,
            prekazkyUplnosti = prekazky,
        ),
        stav,
    )

private fun vsechnyKarty() = listOf(
    karta(2030, StavRoku.Probiha, prekazky = setOf(PrekazkaUplnosti.ROK_NEUKONCEN)),
    karta(
        2029,
        StavRoku.Blokovano(setOf(PrekazkaUplnosti.NEPOTVRZENE_TRZBY, PrekazkaUplnosti.OTEVRENA_REZERVACE)),
        nepotvrzene = 3,
        prekazky = setOf(PrekazkaUplnosti.NEPOTVRZENE_TRZBY, PrekazkaUplnosti.OTEVRENA_REZERVACE),
    ),
    karta(2028, StavRoku.BezExportu),
    karta(2027, StavRoku.Zapsano(1)),
    karta(2026, StavRoku.Potvrzeno(2, T0)),
    karta(2025, StavRoku.Overeno(3, T0, "3fa81c0e")),
    karta(2024, StavRoku.Zastaraly),
)

private fun stav(karty: List<KartaRoku> = vsechnyKarty(), odlozene: Int = 0) =
    ExportUiState(nacita = false, karty = karty, playground = true, odlozeneDb = odlozene)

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

@Preview(widthDp = 360)
@Composable
private fun PripominkaExportuPreview() = Obal {
    PripominkaExportuObsah(PripominkaExportu(2027, 0), {}, {}, {})
}

@Preview(widthDp = 360)
@Composable
private fun PripominkaNepotvrzeneTmavaPreview() = Obal(tmave = true, pismo = 1.3f) {
    PripominkaExportuObsah(PripominkaExportu(2027, 3), {}, {}, {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportBezUzaverekPreview() = Obal {
    val bez = ExportUiState(nacita = false, bezUzaverek = true)
    ExportObsah(bez, StavToku.Klid, neulozeno = false, akce = ExportAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportDialogUzaverkyPreview() = Obal {
    ExportObsah(
        stav(),
        StavToku.PotvrditUdaje(PrikazExportu.Uzaverky, CilAkce.ULOZIT, odlozeneDb = 0),
        neulozeno = false,
        akce = ExportAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 1400)
@Composable
private fun ExportKartyPreview() = Obal {
    ExportObsah(stav(), StavToku.Klid, neulozeno = false, akce = ExportAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 1400)
@Composable
private fun ExportKartyTmavePreview() = Obal(tmave = true, pismo = 1.3f) {
    ExportObsah(stav(odlozene = 2), StavToku.Klid, neulozeno = true, akce = ExportAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportDialogPreview() = Obal {
    ExportObsah(
        stav(),
        StavToku.PotvrditUdaje(PrikazExportu.Rocni(2027, 1), CilAkce.ULOZIT, odlozeneDb = -1),
        neulozeno = false,
        akce = ExportAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportDialogNeuplnyTmavyPreview() = Obal(tmave = true, pismo = 1.3f) {
    ExportObsah(
        stav(),
        StavToku.PotvrditUdaje(PrikazExportu.RocniNeuplny(2030), CilAkce.ULOZIT, odlozeneDb = 2),
        neulozeno = false,
        akce = ExportAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportPrubehPreview() = Obal {
    ExportObsah(stav(), StavToku.Overuje, neulozeno = false, akce = ExportAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportOverenoPreview() = Obal {
    val hotovo = StavToku.Hotovo(VysledekToku.Overeno("3fa81c0e"), PrikazExportu.Rocni(2027, 1))
    ExportObsah(stav(), hotovo, neulozeno = false, akce = ExportAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportKartaSdileniPreview() = Obal(tmave = true) {
    val hotovo = StavToku.Hotovo(VysledekToku.Sdileno(ptatSe = true), PrikazExportu.Rocni(2027, 1))
    ExportObsah(stav(), hotovo, neulozeno = false, akce = ExportAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportChybaPreview() = Obal(pismo = 1.3f) {
    ExportObsah(
        stav(),
        StavToku.Chyba(ChybaToku.Zapis, PrikazExportu.Rocni(2027, 1)),
        neulozeno = false,
        akce = ExportAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ExportChybaZastaralyPreview() = Obal(tmave = true) {
    ExportObsah(
        stav(),
        StavToku.Chyba(ChybaToku.Zastaraly, PrikazExportu.Rocni(2027, 1)),
        neulozeno = false,
        akce = ExportAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun ExportJenOvereniPreview() = Obal {
    ExportObsah(
        ExportUiState(nacita = false, chyba = ChybaNacteniExportu.JEN_OVERENI),
        StavToku.Klid,
        neulozeno = false,
        akce = ExportAkce.Zadne,
    )
}
