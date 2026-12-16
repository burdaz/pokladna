package cz.ok3nko.pokladna.nastaveni

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.StavTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniKarta
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.nav_diagnostics
import cz.ok3nko.pokladna.resources.presets_row_hint
import cz.ok3nko.pokladna.resources.presets_row_title
import cz.ok3nko.pokladna.resources.seller_row_hint
import cz.ok3nko.pokladna.resources.seller_row_title
import cz.ok3nko.pokladna.resources.settings_title
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Bezstavový obsah obrazovky Nastavení (preview, testy): Předvolby a v debugu Diagnostika. */
@Composable
fun NastaveniObsah(
    uiState: NastaveniUiState,
    onZpet: () -> Unit,
    onPredvolby: () -> Unit,
    onOtevritDiagnostiku: () -> Unit,
    modifier: Modifier = Modifier,
    onProdejce: () -> Unit = {},
    testSpojeni: StavTestu = StavTestu.Nespusteno,
    akceTestu: AkceTestu = AkceTestu.Zadne,
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(titulek = stringResource(Res.string.settings_title), onZpet = onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            RadekNastaveni(
                titulek = stringResource(Res.string.presets_row_title),
                popis = stringResource(Res.string.presets_row_hint),
                onClick = onPredvolby,
            )
            RadekNastaveni(
                titulek = stringResource(Res.string.seller_row_title),
                popis = stringResource(Res.string.seller_row_hint),
                onClick = onProdejce,
            )
            // test spojení ověřovacím módem (U10b): PG i PRODUKCE (tam do fáze 5 „zavřeno“)
            TestSpojeniKarta(testSpojeni, akceTestu)
        }
        // hlavní akce dole v zóně palce
        if (uiState.diagnostikaDostupna) {
            PrimaryActionButton(
                text = stringResource(Res.string.nav_diagnostics),
                onClick = onOtevritDiagnostiku,
            )
        }
    }
}

/** Řádek nastavení: titulek, popis a šipka; celý řádek je cíl (≥ 64 dp). */
@Composable
private fun RadekNastaveni(titulek: String, popis: String, onClick: () -> Unit) {
    val rozmery = PokladnaTheme.rozmery
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = rozmery.hlavniAkceVyska),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(rozmery.okraj),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulek, style = MaterialTheme.typography.titleMedium)
                Text(text = popis, style = MaterialTheme.typography.bodyMedium)
            }
            Text(text = "›", style = MaterialTheme.typography.headlineSmall)
        }
    }
}
