package cz.ok3nko.pokladna.uzaverka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.export.NabidkaZalohyBlok
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Napojení Uzávěrky na ViewModel; po uložení vede na Detail (`nova = true`). */
@Composable
fun UzaverkaRoute(
    onZpet: () -> Unit,
    onUlozena: (Long) -> Unit,
    onSeznam: () -> Unit,
    onStavEet: () -> Unit,
    onTrzba: (Long) -> Unit,
    onQrPlatba: (String) -> Unit,
    viewModel: UzaverkaViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // návrat na obrazovku (z QR platby, Stavu EET, Detailu tržby): obnovit součty; první zobrazení ne
    var prvniZobrazeni by rememberSaveable { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (prvniZobrazeni) prvniZobrazeni = false else viewModel.priNavratu()
    }
    LaunchedEffect(viewModel) {
        viewModel.udalosti.collect {
            when (it) {
                is UdalostUzaverky.Ulozena -> onUlozena(it.id)
            }
        }
    }
    val akce = remember(viewModel) {
        UzaverkaAkce(
            onZpet = onZpet,
            onZalozka = viewModel::zmenZalozku,
            onPocatek = viewModel::zmenPocatek,
            onKonec = viewModel::zmenKonec,
            onUzavrit = viewModel::otevriDialog,
            onPotvrdit = viewModel::potvrdUzavreni,
            onZavritDialog = viewModel::zavriDialog,
            onZavritHlasku = viewModel::zavriHlasku,
            onZkusitZnovu = viewModel::zkusitZnovu,
            onSeznam = onSeznam,
            onStavEet = onStavEet,
            onTrzba = onTrzba,
            onQrPlatba = onQrPlatba,
        )
    }
    UzaverkaObsah(uiState, akce)
}

/** Napojení seznamu uzávěrek. */
@Composable
fun UzaverkySeznamRoute(
    onZpet: () -> Unit,
    onDetail: (Long) -> Unit,
    viewModel: UzaverkySeznamViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val akce = remember(viewModel) {
        UzaverkySeznamAkce(
            onZpet = onZpet,
            onDetail = onDetail,
            onDalsi = viewModel::dalsiStranka,
            onZkusitZnovu = viewModel::zkusitZnovu,
        )
    }
    UzaverkySeznamObsah(uiState, akce)
}

/** Napojení detailu uzávěrky; [nova] = právě uložená (pruh „Uzávěrka uložena“). */
@Composable
fun DetailUzaverkyRoute(
    id: Long,
    nova: Boolean,
    onZpet: () -> Unit,
    onStavEet: () -> Unit,
    viewModel: DetailUzaverkyViewModel = koinViewModel { parametersOf(id) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val akce = remember(viewModel) {
        DetailUzaverkyAkce(onZpet = onZpet, onStavEet = onStavEet, onZkusitZnovu = viewModel::zkusitZnovu)
    }
    // nabídka zálohy jen u právě uložené uzávěrky (DetailUzaverkyObsah ji vykreslí jen při `nova`)
    // zkouška: záloha v ní není (docs/45 kap. 3.7), nabídka se ani nevytváří
    val zkusebni = LocalZkusebni.current
    DetailUzaverkyObsah(uiState, nova, akce, nabidka = { if (!zkusebni) NabidkaZalohyBlok() })
}
