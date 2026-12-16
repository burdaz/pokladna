package cz.ok3nko.pokladna.prodejce

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/**
 * Napojení formuláře prodejce na ViewModel. [onboarding] = krok „Prodejce a účet pro QR“; [onHotovo] se volá po
 * uložení (a potvrzení případného varování účtu), [onPozdeji] jen v onboardingu („Vyplnit později“).
 */
@Composable
fun ProdejceRoute(
    onboarding: Boolean,
    onZpet: (() -> Unit)?,
    onHotovo: () -> Unit,
    onPozdeji: () -> Unit = onHotovo,
    viewModel: ProdejceViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    LaunchedEffect(stav.hotovo) { if (stav.hotovo) onHotovo() }
    val akce = remember(viewModel, onZpet, onPozdeji) {
        ProdejceAkce(
            onZpet = onZpet,
            onZmena = viewModel::zmen,
            onOkamzita = viewModel::nastavOkamzitou,
            onUlozit = viewModel::uloz,
            onPreskocitUcet = viewModel::preskocUcet,
            onPotvrditVarovani = viewModel::potvrdVarovani,
            onZkusitZnovu = viewModel::nacti,
            onPozdeji = onPozdeji,
        )
    }
    ProdejceObsah(stav, onboarding, akce)
}
