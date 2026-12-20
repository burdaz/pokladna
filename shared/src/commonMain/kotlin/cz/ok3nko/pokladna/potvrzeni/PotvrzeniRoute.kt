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
    onImportovatCertifikat: () -> Unit,
    onOtevritPuvodni: (() -> Unit)? = null,
    onUctenka: (Long) -> Unit = {},
    zUzaverky: Boolean = false,
    viewModel: PotvrzeniViewModel = koinViewModel { parametersOf(trzbaId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // nejdřív nový prodej (stav relace do výchozího), teprve potom zpět; onCleared je jen pojistka
    val zavrit = {
        viewModel.novyProdej()
        onZavrit()
    }
    LaunchedEffect(uiState.zavrit) { if (uiState.zavrit) zavrit() }
    val akce = remember(viewModel) {
        PotvrzeniAkce(
            onNovyProdej = zavrit,
            onImportovatCertifikat = onImportovatCertifikat,
            onOdeslatNyni = viewModel::odeslatNyni,
            onUvolnit = viewModel::uvolnitBlokaci,
            onStavEet = onStavEet,
            // jako `zavrit`: výsledek převzít dřív, než se otevře Detail/Storno (jinak by Storno jiné tržby krátce
            // ukázalo „Storno uloženo“ s tímto stornem, dokud `onCleared` nezavolá `novy()`)
            onOtevritPuvodni = onOtevritPuvodni?.let { otevri ->
                {
                    viewModel.novyProdej()
                    otevri()
                }
            },
            onUctenka = {
                // jen zastavit odpočet: `novyProdej` se nevolá, Zpět z účtenky vrací na toto Potvrzení
                viewModel.zastavOdpocet()
                onUctenka(trzbaId)
            },
            zUzaverky = zUzaverky,
        )
    }
    PotvrzeniObsah(uiState = uiState, akce = akce)
}
