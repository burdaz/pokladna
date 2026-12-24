package cz.ok3nko.pokladna.nastaveni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.StavTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniViewModel
import cz.ok3nko.pokladna.overeni.akceTestuSOpravou
import cz.ok3nko.pokladna.oznameni.rememberOznameni
import cz.ok3nko.pokladna.pozadi.PozadiNastaveni
import cz.ok3nko.pokladna.pozadi.PozadiViewModel
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.viewmodel.koinViewModel

/** Napojení obrazovky Nastavení na ViewModel; navigace přichází lambdou z NavHostu. */
@Composable
fun NastaveniRoute(
    onZpet: () -> Unit,
    onPredvolby: () -> Unit,
    onProdejce: () -> Unit,
    onUctenka: () -> Unit,
    onOtevritDiagnostiku: () -> Unit,
    onUdajePokladny: () -> Unit,
    onCertifikat: () -> Unit,
    onOAplikaci: () -> Unit,
    onZkouska: (() -> Unit)?,
    onTiskarna: (() -> Unit)? = null,
    viewModel: NastaveniViewModel = koinViewModel(),
    // zkouška: test spojení v ní není, jeho ViewModel se ani nevytváří (docs/45 kap. 3.3)
    test: TestSpojeniViewModel? = if (LocalZkusebni.current) null else koinViewModel(),
    pozadiVm: PozadiViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pozadiStav by pozadiVm.uiState.collectAsStateWithLifecycle()
    val bezTestu = remember { MutableStateFlow<StavTestu>(StavTestu.Nespusteno) }
    val stavTestu by (test?.stav ?: bezTestu)
        .collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.nactiPrehled() }
    val akceTestu = remember(test, onUdajePokladny, onCertifikat) {
        test?.let { akceTestuSOpravou(it, onUdajePokladny, onCertifikat) } ?: AkceTestu.Zadne
    }
    // zkouška: oznámení v ní nejsou (docs/45 kap. 3.3), stav se nečte, o oprávnění se nežádá ani se neotvírá nastavení
    val oznameni = if (LocalZkusebni.current) null else rememberOznameni()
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
        onUctenka = onUctenka,
        onCertifikat = akceTestu.onCertifikat,
        onUdajePokladny = akceTestu.onUdajePokladny,
        onOAplikaci = onOAplikaci,
        testSpojeni = stavTestu,
        akceTestu = akceTestu,
        akceLimitu = akceLimitu,
        oznameni = { if (oznameni != null) RadekOznameni(oznameni) },
        pozadi = { PozadiNastaveni(pozadiStav, pozadiVm::nastavNezhasinani) },
        onZkouska = onZkouska,
        onTiskarna = onTiskarna,
    )
}
