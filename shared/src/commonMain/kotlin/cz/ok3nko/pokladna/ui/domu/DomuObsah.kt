package cz.ok3nko.pokladna.ui.domu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_app_name
import cz.ok3nko.pokladna.resources.nav_diagnostics
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Bezstavový obsah obrazovky Domů (preview, testy). */
@Composable
fun DomuObsah(
    uiState: DomuUiState,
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
        Text(
            text = stringResource(Res.string.common_app_name),
            style = MaterialTheme.typography.headlineMedium,
        )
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
