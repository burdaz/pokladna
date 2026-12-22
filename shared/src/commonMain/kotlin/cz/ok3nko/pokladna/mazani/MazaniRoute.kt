package cz.ok3nko.pokladna.mazani

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.export.DialogUpozorneni
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.VyberUmisteni
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Napojení obrazovky smazání roku na ViewModel (docs/48 kap. 11.1). */
@Composable
fun MazaniRoute(
    rok: Int,
    onZpet: () -> Unit,
    onStavEet: () -> Unit,
    onProdej: () -> Unit,
    viewModel: MazaniViewModel = koinViewModel { parametersOf(rok) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tok by viewModel.tok.stav.collectAsStateWithLifecycle()
    VyberUmisteni(viewModel.tok, tok)
    BlokujZpet(uiState.faze == FazeMazani.Maze)
    // po návratu ze Stavu EET nebo z Prodeje se překážky zjistí znovu; kopii a souhrn návrat z výběru souboru nemění
    var prvni by rememberSaveable { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val faze = viewModel.uiState.value.faze
        if (prvni) {
            prvni = false
        } else if (faze is FazeMazani.Nelze || faze == FazeMazani.Nenacteno) {
            viewModel.nactiZnovu()
        }
    }
    val akce = remember(viewModel) {
        MazaniAkce(
            onZpet = onZpet,
            onUlozKopii = viewModel::ulozKopii,
            onVybratZnovu = viewModel.tok::znovuVybrat,
            onSmazatDialog = viewModel::otevriDialog,
            onZavritDialog = viewModel::zavriDialog,
            onOpsat = viewModel::opsat,
            onSmazat = viewModel::smazat,
            onZkusitZnovu = viewModel::nactiZnovu,
            onStavEet = onStavEet,
            onProdej = onProdej,
        )
    }
    MazaniObsah(uiState, tok, akce)
    (tok as? StavToku.PotvrditUdaje)?.let {
        DialogUpozorneni(it, onPokracovat = viewModel.tok::pokracuj, onZrusit = viewModel.tok::zrusit)
    }
}
