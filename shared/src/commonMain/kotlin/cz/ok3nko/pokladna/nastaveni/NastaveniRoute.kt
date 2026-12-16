package cz.ok3nko.pokladna.nastaveni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/** Napojení obrazovky Nastavení na ViewModel; navigace přichází lambdou z NavHostu. */
@Composable
fun NastaveniRoute(
    onZpet: () -> Unit,
    onPredvolby: () -> Unit,
    onProdejce: () -> Unit,
    onOtevritDiagnostiku: () -> Unit,
    viewModel: NastaveniViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NastaveniObsah(
        uiState = uiState,
        onZpet = onZpet,
        onPredvolby = onPredvolby,
        onOtevritDiagnostiku = onOtevritDiagnostiku,
        onProdejce = onProdejce,
    )
}
