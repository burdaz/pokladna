package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.printing.rememberBluetooth
import cz.ok3nko.pokladna.qr.ZachytitZpet
import org.koin.compose.viewmodel.koinViewModel

/** Napojení Nastavení › Tiskárna na ViewModel a stav Bluetooth. */
@Composable
fun TiskarnaRoute(onZpet: () -> Unit, viewModel: TiskarnaViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bluetooth = rememberBluetooth()
    val otevreny = uiState.vyber.otevreny
    val zapnuty = bluetooth.stav == StavBluetoothUi.ZAPNUTY
    // zapnutí ze stahovací lišty návrat na obrazovku nevyvolá
    LaunchedEffect(otevreny) { if (otevreny) bluetooth.obnov() }
    // chyba o vypnutém Bluetooth nebo chybějícím oprávnění se zavře, jakmile pomine; tisk se sám nespustí
    LaunchedEffect(bluetooth.stav) { viewModel.poZmeneBluetooth(bluetooth.stav) }
    LaunchedEffect(otevreny, zapnuty) {
        if (otevreny && zapnuty) viewModel.nactiSparovane()
    }
    // návrat z nastavení telefonu: mohla přibýt spárovaná tiskárna
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.obnov()
        if (viewModel.uiState.value.vyber.otevreny && bluetooth.stav == StavBluetoothUi.ZAPNUTY) {
            viewModel.nactiSparovane()
        }
    }
    val akce = remember(viewModel) {
        AkceTiskarny(
            onOtevritVyber = viewModel::otevriVyber,
            onZavritVyber = viewModel::zavriVyber,
            onZobrazitVse = viewModel::zobrazVse,
            onHledat = viewModel::hledej,
            onVybrat = viewModel::vyber,
            onPotvrditKandidata = viewModel::potvrdKandidata,
            onZrusitKandidata = viewModel::zrusKandidata,
            onZkusebniTisk = viewModel::zkusebniTisk,
            onZrusitTisk = viewModel::zrusTisk,
            onOdpoved = viewModel::odpovez,
            onOdpovedZnacky = viewModel::odpovezZnacky,
            onZrychlit = viewModel::zrychlit,
            onRychlyText = viewModel::rychlyTisk,
            onSDiakritikou = viewModel::sDiakritikou,
            onZapomenout = viewModel::chciZapomenout,
            onPotvrditZapomenuti = viewModel::zapomen,
            onNezapominat = viewModel::nezapominat,
            pokrocile = AkcePokrocile(
                onPrepnout = viewModel::prepniPokrocile,
                onPole = viewModel::zmenPole,
                onUlozitPole = viewModel::ulozPole,
                onSirka = viewModel::predvolbaSirky,
                onRezim = viewModel::nastavRezim,
                onPrikaz = viewModel::nastavPrikaz,
                onPreskakovat = viewModel::nastavPreskakovani,
                onSOdezvou = viewModel::nastavZapisSOdezvou,
            ),
        )
    }
    // výběr nahrazuje obsah obrazovky: systémové Zpět zavře jen jej
    if (otevreny) ZachytitZpet(viewModel::zavriVyber)
    TiskarnaObsah(uiState = uiState, bluetooth = bluetooth, onZpet = onZpet, akce = akce)
}
