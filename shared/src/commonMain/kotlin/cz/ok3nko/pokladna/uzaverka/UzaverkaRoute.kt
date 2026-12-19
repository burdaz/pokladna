package cz.ok3nko.pokladna.uzaverka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Napojení Uzávěrky na ViewModel; po uložení vede na Detail (`nova = true`). */
@Composable
fun UzaverkaRoute(
    onZpet: () -> Unit,
    onUlozena: (Long) -> Unit,
    onSeznam: () -> Unit,
    onStavEet: () -> Unit,
    onTrzba: (Long) -> Unit,
    onQrPlatba: (String) -> Unit,
    viewModel: UzaverkaViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.udalosti.collect {
            when (it) {
                is UdalostUzaverky.Ulozena -> onUlozena(it.id)
            }
        }
    }
    val akce = remember(viewModel) {
        UzaverkaAkce(
            onZpet = onZpet,
            onZalozka = viewModel::zmenZalozku,
            onPocatek = viewModel::zmenPocatek,
            onKonec = viewModel::zmenKonec,
            onUzavrit = viewModel::otevriDialog,
            onPotvrdit = viewModel::potvrdUzavreni,
            onZavritDialog = viewModel::zavriDialog,
            onZavritHlasku = viewModel::zavriHlasku,
            onZkusitZnovu = viewModel::zkusitZnovu,
            onSeznam = onSeznam,
            onStavEet = onStavEet,
            onTrzba = onTrzba,
            onQrPlatba = onQrPlatba,
        )
    }
    UzaverkaObsah(uiState, akce)
}

/** Napojení seznamu uzávěrek. */
@Composable
fun UzaverkySeznamRoute(
    onZpet: () -> Unit,
    onDetail: (Long) -> Unit,
    viewModel: UzaverkySeznamViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val akce = remember(viewModel) {
        UzaverkySeznamAkce(
            onZpet = onZpet,
            onDetail = onDetail,
            onDalsi = viewModel::dalsiStranka,
            onZkusitZnovu = viewModel::zkusitZnovu,
        )
    }
    UzaverkySeznamObsah(uiState, akce)
}

/** Napojení detailu uzávěrky; [nova] = právě uložená (pruh „Uzávěrka uložena“). */
@Composable
fun DetailUzaverkyRoute(
    id: Long,
    nova: Boolean,
    onZpet: () -> Unit,
    onStavEet: () -> Unit,
    viewModel: DetailUzaverkyViewModel = koinViewModel { parametersOf(id) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val akce = remember(viewModel) {
        DetailUzaverkyAkce(onZpet = onZpet, onStavEet = onStavEet, onZkusitZnovu = viewModel::zkusitZnovu)
    }
    DetailUzaverkyObsah(uiState, nova, akce)
}
