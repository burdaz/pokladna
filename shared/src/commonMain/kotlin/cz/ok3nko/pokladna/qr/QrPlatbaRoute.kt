package cz.ok3nko.pokladna.qr

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.zarizeni.RozhodnutiZarizeniHost
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Napojení QR obrazovky na ViewModel; navigace přichází lambdami z NavHostu. */
@Composable
fun QrPlatbaRoute(
    poradCis: String,
    onPotvrzeni: (Long) -> Unit,
    onZpetDoProdeje: () -> Unit,
    onNastaveniProdejce: () -> Unit,
    viewModel: QrPlatbaViewModel = koinViewModel(parameters = { parametersOf(poradCis) }),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.udalosti.collect {
            when (it) {
                is UdalostQr.Potvrzeni -> onPotvrzeni(it.trzbaId)
                UdalostQr.ZpetDoProdeje -> onZpetDoProdeje()
            }
        }
    }
    // Zpět (systémové i šipka) nikdy nezahodí rezervaci: ukáže se volba Zaplaceno / Zrušit / Zůstat
    ZachytitZpet(viewModel::zpet)
    // návrat z Nastavení (oprava účtu) nebo z pozadí: QR se znovu ověří proti otevřené rezervaci
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.priNavratu() }
    QrObrazovkaRezim()
    val kontext = platformniKontext()
    val akce = remember(viewModel, onNastaveniProdejce, kontext) {
        QrAkce(
            onZpet = viewModel::zpet,
            onZaplaceno = viewModel::zaplaceno,
            onPotvrdZaplaceno = viewModel::potvrdZaplaceno,
            onZeptejSeNaZruseni = viewModel::zeptejSeNaZruseni,
            onZrus = viewModel::zrus,
            onZavriDialog = viewModel::zavriDialog,
            onZavriHlasku = viewModel::zavriHlasku,
            onOverZnovu = viewModel::overZnovu,
            onNacti = viewModel::nacti,
            onZpetDoProdeje = viewModel::zpetDoProdeje,
            onNastaveniProdejce = onNastaveniProdejce,
            cas = AkceCasu(
                onNastavitCas = { viewModel.nastavitCas(kontext) },
                onHodinySpravne = viewModel::hodinySpravne,
                onVstup = viewModel::zmenVstupCasu,
                onPotvrdit = viewModel::potvrdCas,
                onZavrit = viewModel::zavriDialogCasu,
            ),
        )
    }
    QrObsah(uiState, akce)
    // rozhodnutí o zařízení (K1 a volba Z) překryje QR obrazovku: Zaplaceno ani Zrušit pod ním nejde stisknout
    RozhodnutiZarizeniHost()
}
