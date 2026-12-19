package cz.ok3nko.pokladna.nastaveni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniViewModel
import org.koin.compose.viewmodel.koinViewModel

/** Napojení obrazovky Nastavení na ViewModel; navigace přichází lambdou z NavHostu. */
@Composable
fun NastaveniRoute(
    onZpet: () -> Unit,
    onPredvolby: () -> Unit,
    onProdejce: () -> Unit,
    onOtevritDiagnostiku: () -> Unit,
    onUdajePokladny: () -> Unit,
    onCertifikat: () -> Unit,
    viewModel: NastaveniViewModel = koinViewModel(),
    test: TestSpojeniViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stavTestu by test.stav.collectAsStateWithLifecycle()
    // po návratu z opravy starý výsledek testu neplatí; test se sám nespustí
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        test.vynuluj()
        viewModel.nactiPrehled()
    }
    val akceTestu = remember(test, onUdajePokladny, onCertifikat) {
        AkceTestu(test::otestuj, onUdajePokladny, onCertifikat)
    }
    val akceLimitu = remember(viewModel) {
        AkceLimitu(
            viewModel::zacniEditaciLimitu,
            viewModel::zmenText,
            viewModel::ulozLimit,
            viewModel::zrusEditaci,
        )
    }
    NastaveniObsah(
        uiState = uiState,
        onZpet = onZpet,
        onPredvolby = onPredvolby,
        onOtevritDiagnostiku = onOtevritDiagnostiku,
        onProdejce = onProdejce,
        onCertifikat = onCertifikat,
        onUdajePokladny = onUdajePokladny,
        testSpojeni = stavTestu,
        akceTestu = akceTestu,
        akceLimitu = akceLimitu,
    )
}
