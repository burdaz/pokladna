@file:Suppress("MatchingDeclarationName") // obrazovka = akce + composable + pomocné části

package cz.ok3nko.pokladna.uctenka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.history_waiting_db
import cz.ok3nko.pokladna.resources.receipt_screen_description_help
import cz.ok3nko.pokladna.resources.receipt_screen_description_invalid
import cz.ok3nko.pokladna.resources.receipt_screen_description_label
import cz.ok3nko.pokladna.resources.receipt_screen_description_show
import cz.ok3nko.pokladna.resources.receipt_screen_emergency
import cz.ok3nko.pokladna.resources.receipt_screen_error_issue
import cz.ok3nko.pokladna.resources.receipt_screen_error_limit
import cz.ok3nko.pokladna.resources.receipt_screen_error_load
import cz.ok3nko.pokladna.resources.receipt_screen_error_pdf
import cz.ok3nko.pokladna.resources.receipt_screen_error_share
import cz.ok3nko.pokladna.resources.receipt_screen_error_too_long
import cz.ok3nko.pokladna.resources.receipt_screen_loading
import cz.ok3nko.pokladna.resources.receipt_screen_next_copy
import cz.ok3nko.pokladna.resources.receipt_screen_not_found
import cz.ok3nko.pokladna.resources.receipt_screen_pdf_note
import cz.ok3nko.pokladna.resources.receipt_screen_seller_missing
import cz.ok3nko.pokladna.resources.receipt_screen_seller_open
import cz.ok3nko.pokladna.resources.receipt_screen_send_pdf
import cz.ok3nko.pokladna.resources.receipt_screen_title
import cz.ok3nko.pokladna.resources.receipt_test_environment
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class UctenkaAkce(
    val onZpet: () -> Unit,
    val onPoslatPdf: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onProdejce: () -> Unit,
    val onPopis: (String) -> Unit,
    val onZobraz: () -> Unit,
) {
    companion object {
        val Zadne = UctenkaAkce({}, {}, {}, {}, {}, {})
    }
}

/** Bezstavový obsah obrazovky Účtenka na žádost (docs/34 kap. 9, U5). */
@Composable
fun UctenkaObsah(uiState: UctenkaUiState, akce: UctenkaAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.receipt_screen_title), akce.onZpet)
        when (uiState.faze) {
            FazeUctenky.NACITANI -> Text(stringResource(Res.string.receipt_screen_loading))

            FazeUctenky.CEKA_NA_DB -> ChybaSOpakovanim(Res.string.history_waiting_db, akce)

            FazeUctenky.CHYBA -> ChybaSOpakovanim(Res.string.receipt_screen_error_load, akce)

            FazeUctenky.NENALEZENA -> Text(stringResource(Res.string.receipt_screen_not_found))

            FazeUctenky.LIMIT -> Text(stringResource(Res.string.receipt_screen_error_limit))

            FazeUctenky.PRODEJCE_CHYBI -> {
                StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_screen_seller_missing))
                PlnaAkce(stringResource(Res.string.receipt_screen_seller_open), akce.onProdejce)
            }

            FazeUctenky.POPIS -> Popis(uiState, akce)

            FazeUctenky.HOTOVO -> Hotovo(uiState, akce)
        }
    }
}

@Composable
private fun ChybaSOpakovanim(text: StringResource, akce: UctenkaAkce) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
}

@Composable
private fun Popis(uiState: UctenkaUiState, akce: UctenkaAkce) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        Text(stringResource(Res.string.receipt_screen_description_help), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = uiState.popis,
            onValueChange = akce.onPopis,
            label = { Text(stringResource(Res.string.receipt_screen_description_label)) },
            isError = uiState.neplatnyPopis,
            supportingText = if (uiState.neplatnyPopis) {
                { Text(stringResource(Res.string.receipt_screen_description_invalid)) }
            } else {
                null
            },
            singleLine = true,
            enabled = !uiState.bezi,
            modifier = Modifier.fillMaxWidth(),
        )
        PrimaryActionButton(
            text = stringResource(Res.string.receipt_screen_description_show),
            onClick = akce.onZobraz,
            enabled = !uiState.bezi,
        )
    }
}

@Composable
private fun ColumnScope.Hotovo(uiState: UctenkaUiState, akce: UctenkaAkce) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        // doklad z PLAYGROUNDU je neplatný: upozornění je vidět i mimo účtenku (na účtence nahoře i dole)
        if (uiState.test) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_test_environment))
        }
        if (uiState.nouzove) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_screen_emergency))
        }
        uiState.uctenka?.let { UctenkaNahled(it) }
    }
    uiState.chybaVystupu?.let { StavovyPruh(UrovenStavu.CHYBA, stringResource(textChyby(it))) }
    if (uiState.dalsiPdfJeKopie) {
        Text(stringResource(Res.string.receipt_screen_next_copy), style = MaterialTheme.typography.bodyMedium)
    }
    PrimaryActionButton(
        text = stringResource(Res.string.receipt_screen_send_pdf),
        onClick = akce.onPoslatPdf,
        enabled = !uiState.bezi,
    )
    Text(stringResource(Res.string.receipt_screen_pdf_note), style = MaterialTheme.typography.bodyMedium)
}

private fun textChyby(c: ChybaVystupu) = when (c) {
    ChybaVystupu.ZAPIS -> Res.string.receipt_screen_error_issue
    ChybaVystupu.LIMIT -> Res.string.receipt_screen_error_limit
    ChybaVystupu.PRILIS_DLOUHA -> Res.string.receipt_screen_error_too_long
    ChybaVystupu.PDF -> Res.string.receipt_screen_error_pdf
    ChybaVystupu.SDILENI -> Res.string.receipt_screen_error_share
}
