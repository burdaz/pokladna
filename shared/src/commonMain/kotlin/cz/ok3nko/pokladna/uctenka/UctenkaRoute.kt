package cz.ok3nko.pokladna.uctenka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.printing.rememberBluetooth
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Napojení obrazovky Účtenka na ViewModel. [onProdejce] vede do Nastavení › Údaje prodejce, [onTiskarna] do
 * Nastavení › Tiskárna; po návratu (obrazovka znovu v popředí) se chybějící údaje a tiskárna načtou znovu, ostatní
 * stavy se při návratu (např. ze sdílení) nemění.
 */
@Composable
fun UctenkaRoute(
    trzbaId: Long,
    onZpet: () -> Unit,
    onProdejce: () -> Unit,
    onTiskarna: () -> Unit = {},
    viewModel: UctenkaViewModel = koinViewModel { parametersOf(trzbaId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Bluetooth jen tam, kde platforma tisk umí
    val bluetooth = if (uiState.tisk.dostupnost == DostupnostTisku.NEPODPOROVANO) null else rememberBluetooth()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.poNavratu()
        bluetooth?.obnov()
    }
    // stav Bluetooth se mohl od posledního čtení změnit; až podle čerstvého se pozná, že chyba pominula
    val poChybe = uiState.tisk.prubeh is PrubehUctenky.Chyba
    LaunchedEffect(poChybe) { if (poChybe) bluetooth?.obnov() }
    LaunchedEffect(bluetooth?.stav) { bluetooth?.let { viewModel.poZmeneBluetooth(it.stav) } }
    val akce = remember(viewModel) {
        UctenkaAkce(
            onZpet = onZpet,
            onPoslatPdf = viewModel::poslatPdf,
            onZkusitZnovu = viewModel::nacti,
            onProdejce = onProdejce,
            onPopis = viewModel::zmenPopis,
            onZobraz = viewModel::zobraz,
            onVytisknout = viewModel::vytiskni,
            onZrusitTisk = viewModel::zrusTisk,
            onTiskarna = onTiskarna,
            onSystemovyTisk = viewModel::vytiskniPresSystem,
            onPredanoSystemu = viewModel::predano,
        )
    }
    UctenkaObsah(uiState, akce, bluetooth = bluetooth)
}
