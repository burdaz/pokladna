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
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.history_waiting_db
import cz.ok3nko.pokladna.resources.receipt_screen_description_invalid
import cz.ok3nko.pokladna.resources.receipt_screen_description_label
import cz.ok3nko.pokladna.resources.receipt_screen_error_pdf
import cz.ok3nko.pokladna.resources.receipt_screen_error_share
import cz.ok3nko.pokladna.resources.receipt_screen_error_system_print
import cz.ok3nko.pokladna.resources.receipt_screen_ico_missing
import cz.ok3nko.pokladna.resources.receipt_screen_next_copy
import cz.ok3nko.pokladna.resources.receipt_screen_not_found
import cz.ok3nko.pokladna.resources.receipt_screen_seller_missing
import cz.ok3nko.pokladna.resources.receipt_screen_seller_open
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class UctenkaAkce(
    val onZpet: () -> Unit,
    val onPoslatPdf: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onProdejce: () -> Unit,
    val onPopis: (String) -> Unit,
    val onZobraz: () -> Unit,
    val onVytisknout: () -> Unit = {},
    val onZrusitTisk: () -> Unit = {},
    val onTiskarna: () -> Unit = {},
    val onSystemovyTisk: () -> Unit = {},
    val onPredanoSystemu: (Boolean) -> Unit = {},
) {
    companion object {
        val Zadne = UctenkaAkce({}, {}, {}, {}, {}, {})
    }
}

/** Bezstavový obsah obrazovky Účtenka na žádost (docs/34 kap. 9, U5). [bluetooth] jen tam, kde se tiskne. */
@Composable
internal fun UctenkaObsah(
    uiState: UctenkaUiState,
    akce: UctenkaAkce,
    modifier: Modifier = Modifier,
    bluetooth: BluetoothStav? = null,
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(MistoZkousky.UCTENKA_NADPIS.text(), akce.onZpet)
        when (uiState.faze) {
            FazeUctenky.NACITANI -> Text(MistoZkousky.UCTENKA_NACITAM.text())

            FazeUctenky.CEKA_NA_DB -> ChybaSOpakovanim(Res.string.history_waiting_db, akce)

            FazeUctenky.CHYBA -> ChybaSOpakovanim(MistoZkousky.UCTENKA_CHYBA_NACTENI.klic(LocalZkusebni.current), akce)

            FazeUctenky.NENALEZENA -> Text(stringResource(Res.string.receipt_screen_not_found))

            FazeUctenky.LIMIT -> Text(MistoZkousky.UCTENKA_CHYBA_LIMIT.text())

            FazeUctenky.PRODEJCE_CHYBI -> {
                StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_screen_seller_missing))
                PlnaAkce(stringResource(Res.string.receipt_screen_seller_open), akce.onProdejce)
            }

            FazeUctenky.POPIS -> Popis(uiState, akce)

            FazeUctenky.HOTOVO -> Hotovo(uiState, akce, bluetooth)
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
        Text(MistoZkousky.UCTENKA_POPIS.text(), style = MaterialTheme.typography.bodyLarge)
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
            text = MistoZkousky.UCTENKA_ZOBRAZIT.text(),
            onClick = akce.onZobraz,
            enabled = !uiState.bezi,
        )
    }
}

@Composable
private fun ColumnScope.Hotovo(uiState: UctenkaUiState, akce: UctenkaAkce, bluetooth: BluetoothStav?) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        if (uiState.nouzove) {
            StavovyPruh(UrovenStavu.VAROVANI, MistoZkousky.UCTENKA_NOUZOVE.text())
        }
        StavTiskuUctenky(uiState.tisk, bluetooth, akce)
        // zkouška má prodejce „UKÁZKA“ bez IČO záměrně (docs/51 kap. 8.3)
        if (uiState.chybiIco && !LocalZkusebni.current) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_screen_ico_missing))
            // během vydání ne: čekající systémový tisk by se otevřel až po návratu
            SekundarniAkce(
                stringResource(Res.string.receipt_screen_seller_open),
                akce.onProdejce,
                enabled = !uiState.bezi,
            )
        }
        uiState.uctenka?.let { UctenkaNahled(it) }
    }
    uiState.chybaVystupu?.let { StavovyPruh(UrovenStavu.CHYBA, stringResource(textChyby(it, LocalZkusebni.current))) }
    if (uiState.upozornitNaKopii) {
        Text(stringResource(Res.string.receipt_screen_next_copy), style = MaterialTheme.typography.bodyMedium)
    }
    TlacitkaVystupu(uiState, akce)
    SystemovyTiskUctenky(uiState, akce.onSystemovyTisk, akce.onPredanoSystemu)
}

private fun textChyby(c: ChybaVystupu, zkusebni: Boolean) = when (c) {
    ChybaVystupu.ZAPIS -> MistoZkousky.UCTENKA_CHYBA_VYDANI.klic(zkusebni)
    ChybaVystupu.LIMIT -> MistoZkousky.UCTENKA_CHYBA_LIMIT.klic(zkusebni)
    ChybaVystupu.PRILIS_DLOUHA -> MistoZkousky.UCTENKA_CHYBA_DLOUHA.klic(zkusebni)
    ChybaVystupu.PDF -> Res.string.receipt_screen_error_pdf
    ChybaVystupu.SDILENI -> Res.string.receipt_screen_error_share
    ChybaVystupu.SYSTEMOVY_TISK -> Res.string.receipt_screen_error_system_print
}
