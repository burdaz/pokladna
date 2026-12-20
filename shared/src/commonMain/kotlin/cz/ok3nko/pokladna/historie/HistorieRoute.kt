package cz.ok3nko.pokladna.historie

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Napojení Historie na ViewModel; [chip] = počáteční filtr (např. „Odmítnuto“ ze Stavu EET). */
@Composable
fun HistorieRoute(
    chip: ChipHistorie,
    onZpet: () -> Unit,
    onDetail: (Long) -> Unit,
    onStavEet: () -> Unit,
    onVratka: () -> Unit,
    viewModel: HistorieViewModel = koinViewModel { parametersOf(chip) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val akce = remember(viewModel) {
        HistorieAkce(
            onZpet = onZpet,
            onChip = viewModel::zmenChip,
            onDetail = onDetail,
            onDalsi = viewModel::dalsiStranka,
            onZkusitZnovu = viewModel::zkusitZnovu,
            onRetryVse = viewModel::otevriDialogVse,
            onPotvrditVse = viewModel::potvrditVse,
            onZavritVse = viewModel::zavriDialogVse,
            onUvolnit = viewModel::uvolnitBlokaci,
            onStavEet = onStavEet,
            onZavritZpravu = viewModel::zavriZpravu,
            onVratka = onVratka,
        )
    }
    HistorieObsah(uiState, akce)
}

/** Napojení Detailu tržby na ViewModel. */
@Composable
fun DetailRoute(
    trzbaId: Long,
    onZpet: () -> Unit,
    onStorno: (Long) -> Unit,
    onDetail: (Long) -> Unit,
    onUctenka: (Long) -> Unit,
    viewModel: DetailViewModel = koinViewModel { parametersOf(trzbaId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.udalosti.collect {
            when (it) {
                UdalostDetailu.Storno -> onStorno(trzbaId)
            }
        }
    }
    val akce = remember(viewModel) {
        DetailAkce(
            onZpet = onZpet,
            onZnovu = viewModel::otevriZnovu,
            onPotvrditZnovu = viewModel::potvrditZnovu,
            onZavritZnovu = viewModel::zavriZnovu,
            onStorno = viewModel::otevriStorno,
            onZavritStorno = viewModel::zavriStorno,
            onZkusitZnovu = viewModel::zkusitZnovu,
            onZavritZpravu = viewModel::zavriZpravu,
            onPokracovatStorno = viewModel::pokracovatStorno,
            onZaraditMisto = viewModel::zaraditMisto,
            onDetail = onDetail,
            onUctenka = { onUctenka(trzbaId) },
        )
    }
    DetailObsah(uiState, akce)
}
