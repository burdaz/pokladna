package cz.ok3nko.pokladna.storno

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.qr.ZachytitZpet
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Napojení Storna na ViewModel; [onPotvrzeni] dostane id nové tržby a id původní (odkaz z varování). */
@Composable
fun StornoRoute(
    trzbaId: Long,
    onZpet: () -> Unit,
    onPotvrzeni: (trzbaId: Long, puvodniId: Long?) -> Unit,
    viewModel: StornoViewModel = koinViewModel { parametersOf(trzbaId) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.udalosti.collect {
            when (it) {
                is UdalostStorna.Potvrzeni -> onPotvrzeni(it.trzbaId, it.puvodniId)
            }
        }
    }
    // během ukládání storna systémové Zpět nic neudělá (Android; na iOS Zpět není, šipka je v hlavičce skrytá)
    if (uiState.ukladam) ZachytitZpet {}
    val kontext = platformniKontext()
    val akce = remember(viewModel, onZpet, kontext) {
        StornoAkce(
            onZpet = onZpet,
            onVstup = viewModel::zmenVstup,
            onZpusob = viewModel::zvolZpusob,
            onVratit = viewModel::vratit,
            onZavriDialog = viewModel::zavriDialog,
            onPotvrd = viewModel::potvrd,
            onOverZnovu = viewModel::overZnovu,
            onZavriHlasku = viewModel::zavriHlasku,
            onZkusitZnovu = viewModel::zkusitZnovu,
            onOtevriUlozene = viewModel::otevriUlozene,
            cas = AkceCasu(
                onNastavitCas = { viewModel.nastavitCas(kontext) },
                onHodinySpravne = viewModel::hodinySpravne,
                onVstup = viewModel::zmenVstupCasu,
                onPotvrdit = viewModel::potvrdCas,
                onZavrit = viewModel::zavriDialogCasu,
            ),
        )
    }
    StornoObsah(uiState, akce)
}
