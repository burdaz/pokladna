package cz.ok3nko.pokladna.staveet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.certifikat.PruhKlicCertifikatu
import cz.ok3nko.pokladna.oznameni.OznameniPruh
import cz.ok3nko.pokladna.oznameni.rememberOznameni
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun StavEetRoute(
    onZpet: () -> Unit,
    onImportovatCertifikat: () -> Unit,
    onOdmitnute: () -> Unit,
    onCekajici: () -> Unit,
    viewModel: StavEetViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.priNavratuDoPopredi() }
    val kontext = platformniKontext()
    val akce = remember(viewModel, kontext) {
        StavEetAkce(
            onZpet,
            viewModel::odeslatNyni,
            viewModel::zkusitZnovu,
            onImportovatCertifikat,
            { viewModel.nastavitCas(kontext) },
            AkceCasu(
                onNastavitCas = { viewModel.nastavitCas(kontext) },
                onHodinySpravne = viewModel::hodinySpravne,
                onVstup = viewModel::zmenVstupCasu,
                onPotvrdit = viewModel::potvrdCas,
                onZavrit = viewModel::zavriDialogCasu,
            ),
            onOdmitnute,
            onCekajici,
        )
    }
    // zkouška: oznámení ani certifikát v ní nejsou (docs/45 kap. 3.3), o oprávnění se nežádá
    val zkusebni = LocalZkusebni.current
    val oznameni = if (zkusebni) null else rememberOznameni()
    StavEetObsah(
        uiState,
        akce,
        oznameni = {
            // trvalý pruh o chybějícím klíči certifikátu s akcí Importovat (po importu zmizí bez restartu)
            if (!zkusebni) PruhKlicCertifikatu(onImportovatCertifikat)
            if (oznameni != null) OznameniPruh(oznameni)
        },
    )
}
