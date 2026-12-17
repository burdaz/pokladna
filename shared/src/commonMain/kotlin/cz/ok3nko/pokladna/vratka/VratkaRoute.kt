package cz.ok3nko.pokladna.vratka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.qr.ZachytitZpet
import org.koin.compose.viewmodel.koinViewModel

/** Napojení vratky bez dokladu na ViewModel; [onPotvrzeni] dostane id nové tržby a důvod (jen u vratky odsud). */
@Composable
fun VratkaRoute(
    onZpet: () -> Unit,
    onPotvrzeni: (trzbaId: Long, duvod: DuvodBezVazby?) -> Unit,
    onDetail: (trzbaId: Long) -> Unit,
    viewModel: VratkaViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.udalosti.collect {
            when (it) {
                is UdalostVratky.Potvrzeni -> onPotvrzeni(it.trzbaId, it.duvod)
            }
        }
    }
    // během ukládání vratky systémové Zpět nic neudělá (Android; na iOS Zpět není, šipka je v hlavičce skrytá)
    if (uiState.ukladam) ZachytitZpet {}
    val kontext = platformniKontext()
    val akce = remember(viewModel, onZpet, onDetail, kontext) {
        VratkaAkce(
            onZpet = onZpet,
            onVstup = viewModel::zmenVstup,
            onZpusob = viewModel::zvolZpusob,
            onDuvod = viewModel::zvolDuvod,
            onCislo = viewModel::zmenCislo,
            onVratit = viewModel::vratit,
            onZavriDialog = viewModel::zavriDialog,
            onDoplnitCislo = viewModel::doplnitCislo,
            onPotvrd = viewModel::potvrd,
            onOverZnovu = viewModel::overZnovu,
            onZavriHlasku = viewModel::zavriHlasku,
            onBezCisla = viewModel::bezCisla,
            onOtevriUlozene = viewModel::otevriUlozene,
            onFokusVyrizen = viewModel::fokusVyrizen,
            onHistorie = onZpet,
            onDetailProdeje = onDetail,
            cas = AkceCasu(
                onNastavitCas = { viewModel.nastavitCas(kontext) },
                onHodinySpravne = viewModel::hodinySpravne,
                onVstup = viewModel::zmenVstupCasu,
                onPotvrdit = viewModel::potvrdCas,
                onZavrit = viewModel::zavriDialogCasu,
            ),
        )
    }
    VratkaObsah(uiState, akce)
}
