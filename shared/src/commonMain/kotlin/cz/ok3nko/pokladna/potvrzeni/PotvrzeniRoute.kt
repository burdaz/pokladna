package cz.ok3nko.pokladna.potvrzeni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun PotvrzeniRoute(
    trzbaId: Long,
    onZavrit: () -> Unit,
    onStavEet: () -> Unit,
    viewModel: PotvrzeniViewModel = koinViewModel { parametersOf(trzbaId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.zavrit) { if (uiState.zavrit) onZavrit() }
    val akce = remember(viewModel) {
        PotvrzeniAkce(
            onNovyProdej = onZavrit,
            onOdeslatNyni = viewModel::odeslatNyni,
            onUvolnit = viewModel::uvolnitBlokaci,
            onStavEet = onStavEet,
        )
    }
    PotvrzeniObsah(uiState = uiState, akce = akce)
}
