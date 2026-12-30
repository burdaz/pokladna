package cz.ok3nko.pokladna.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/** Rozcestník: Onboarding/Prodej přesměruje, ostatní stavy ukáže kartou. */
@Composable
internal fun StartRoute(
    onOnboarding: () -> Unit,
    onProdej: () -> Unit,
    onZkusit: (() -> Unit)?,
    viewModel: StartViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    LaunchedEffect(stav) {
        when (stav) {
            StartStav.Onboarding -> onOnboarding()
            StartStav.Prodej -> onProdej()
            else -> Unit
        }
    }
    StartObsah(stav, onZkusit = onZkusit)
}
