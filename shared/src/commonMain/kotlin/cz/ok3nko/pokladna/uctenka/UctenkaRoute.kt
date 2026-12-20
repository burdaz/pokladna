package cz.ok3nko.pokladna.uctenka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Napojení obrazovky Účtenka na ViewModel. [onProdejce] vede do Nastavení › Údaje prodejce; po návratu (obrazovka
 * znovu v popředí) se chybějící údaje načtou znovu, ostatní stavy se při návratu (např. ze sdílení) nemění.
 */
@Composable
fun UctenkaRoute(
    trzbaId: Long,
    onZpet: () -> Unit,
    onProdejce: () -> Unit,
    viewModel: UctenkaViewModel = koinViewModel { parametersOf(trzbaId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.poNavratu() }
    val akce = remember(viewModel) {
        UctenkaAkce(
            onZpet = onZpet,
            onPoslatPdf = viewModel::poslatPdf,
            onZkusitZnovu = viewModel::nacti,
            onProdejce = onProdejce,
            onPopis = viewModel::zmenPopis,
            onZobraz = viewModel::zobraz,
        )
    }
    UctenkaObsah(uiState, akce)
}
