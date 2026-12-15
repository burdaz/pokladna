package cz.ok3nko.pokladna.nastaveni

import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.nav_diagnostics
import cz.ok3nko.pokladna.resources.settings_title

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Bezstavový obsah obrazovky Nastavení (preview, testy); v 4c-1 jen Diagnostika v debugu. */
@Composable
fun NastaveniObsah(
    uiState: NastaveniUiState,
    onZpet: () -> Unit,
    onOtevritDiagnostiku: () -> Unit,
    modifier: Modifier = Modifier,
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
        // hlavní akce dole v zóně palce
        Spacer(Modifier.weight(1f))
        if (uiState.diagnostikaDostupna) {
            PrimaryActionButton(
                text = stringResource(Res.string.nav_diagnostics),
                onClick = onOtevritDiagnostiku,
            )
        }
    }
}
