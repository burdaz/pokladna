package cz.ok3nko.pokladna.predvolby

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/** Napojení obrazovky Předvolby na ViewModel; Zpět přichází lambdou z NavHostu. */
@Composable
fun SpravaPredvolbyRoute(onZpet: () -> Unit, viewModel: SpravaPredvolbyViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val akce = remember(viewModel, onZpet) {
        SpravaPredvolbyAkce(
            onZpet = onZpet,
            onNacti = viewModel::nacti,
            onPridat = viewModel::pridat,
            onUpravit = viewModel::upravit,
            onNahoru = viewModel::posunNahoru,
            onDolu = viewModel::posunDolu,
            onArchivovat = viewModel::pozadatArchivaci,
            onObnovit = viewModel::obnov,
            onPrepnoutArchivovane = viewModel::prepnoutArchivovane,
            onNazev = viewModel::zmenNazev,
            onCena = viewModel::zmenCenu,
            onUlozit = viewModel::ulozit,
            onZavritEditor = viewModel::zavritEditor,
            onPotvrditArchivaci = viewModel::potvrditArchivaci,
            onZrusitArchivaci = viewModel::zrusitArchivaci,
        )
    }
    SpravaPredvolbyObsah(uiState = uiState, akce = akce)
}
