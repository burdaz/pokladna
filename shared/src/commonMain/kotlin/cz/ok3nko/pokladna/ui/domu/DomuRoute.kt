package cz.ok3nko.pokladna.ui.domu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/** Napojení obrazovky Domů na ViewModel; navigace přichází lambdou z NavHostu. */
@Composable
fun DomuRoute(
    onOtevritDiagnostiku: () -> Unit,
    viewModel: DomuViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DomuObsah(
        uiState = uiState,
        onOtevritDiagnostiku = onOtevritDiagnostiku,
    )
}
