package cz.ok3nko.pokladna.ui.prostredi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.oaplikaci.NahlasitChybuTlacitko
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.env_block_code
import cz.ok3nko.pokladna.resources.env_block_deadline
import cz.ok3nko.pokladna.resources.env_block_keep_data
import cz.ok3nko.pokladna.resources.env_block_share_failed
import cz.ok3nko.pokladna.resources.env_block_share_log
import cz.ok3nko.pokladna.resources.env_block_text
import cz.ok3nko.pokladna.resources.env_block_title
import cz.ok3nko.pokladna.resources.env_block_update
import cz.ok3nko.pokladna.resources.report_log_note
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Napojení chybové obrazovky pojistky prostředí na ViewModel (jen v grafu Zablokovano). */
@Composable
internal fun ChybaProstrediRoute(viewModel: ChybaProstrediViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ChybaProstrediObsah(uiState = uiState, onSdiletLog = viewModel::sdilejLog)
}

/**
 * Bezstavový obsah chybové obrazovky (docs/27 kap. 2.5, P2 A): co se stalo, nemazat data, aktualizovat,
 * lhůta běží, kód a sdílení logu. Záměrně bez tlačítka k obejití a bez typu binárky a ID aplikace.
 */
@Composable
internal fun ChybaProstrediObsah(
    uiState: ChybaProstrediUiState,
    onSdiletLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Text(
            text = stringResource(Res.string.env_block_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error,
        )
        Text(text = stringResource(Res.string.env_block_text), style = MaterialTheme.typography.bodyLarge)
        Bod(stringResource(Res.string.env_block_keep_data), zvyraznit = true)
        Bod(stringResource(Res.string.env_block_update))
        Bod(stringResource(Res.string.env_block_deadline), zvyraznit = true)
        Text(
            text = stringResource(Res.string.env_block_code, uiState.kod),
            style = MaterialTheme.typography.titleMedium,
        )
        if (uiState.sdileniDostupne) {
            PrimaryActionButton(
                text = stringResource(Res.string.env_block_share_log),
                onClick = onSdiletLog,
                enabled = !uiState.sdileniBezi,
            )
            Text(text = stringResource(Res.string.report_log_note), style = MaterialTheme.typography.bodyMedium)
        }
        if (uiState.chybaSdileni) {
            Text(
                text = stringResource(Res.string.env_block_share_failed),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }
        NahlasitChybuTlacitko()
    }
}

@Composable
private fun Bod(text: String, zvyraznit: Boolean = false) {
    Text(
        text = "•  $text",
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (zvyraznit) FontWeight.Bold else null,
    )
}
