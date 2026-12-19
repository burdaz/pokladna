package cz.ok3nko.pokladna.export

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
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Napojení Exportu dat na ViewModel (docs/40 kap. 4): systémový výběr umístění spouští právě jednou ve stavu
 * `VybratUmisteni`; výsledek (i zrušení) vrací do toku. URI se dál nikde neloguje ani neukládá.
 */
@Composable
fun ExportRoute(
    rok: Int?,
    onZpet: () -> Unit,
    onStavEet: () -> Unit,
    onProdej: () -> Unit,
    viewModel: ExportViewModel = koinViewModel { parametersOf(rok ?: 0) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tok by viewModel.tok.stav.collectAsStateWithLifecycle()
    val neulozeno by viewModel.tok.neulozeno.collectAsStateWithLifecycle()
    // chyba otevření systémového výběru = jako zrušení (nic se nezapsalo)
    val launcher = rememberFileSaverLauncher(
        dialogSettings = FileKitDialogSettings.createDefault(),
        onError = { viewModel.tok.umisteniVybrano(null) },
        onResult = { soubor: PlatformFile? -> viewModel.tok.umisteniVybrano(soubor?.let(::UmisteniFileKit)) },
    )
    LaunchedEffect(tok) {
        val s = tok
        if (s is StavToku.VybratUmisteni && !s.spusteno) {
            viewModel.tok.launcherSpusten()
            launcher.launch(suggestedName = nazevBezPripony(s.nazev), extension = priponaNazvu(s.nazev))
        }
    }
    // návrat na obrazovku (např. ze Stavu EET): znovu načíst roky; první zobrazení načte ViewModel sám
    var prvni by rememberSaveable { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (prvni) prvni = false else viewModel.obnov()
    }
    val akce = remember(viewModel) {
        ExportAkce(
            onZpet = onZpet,
            onUlozit = { viewModel.uloz(it, CilAkce.ULOZIT) },
            onSdilet = { viewModel.uloz(it, CilAkce.SDILET) },
            onNovy = { viewModel.vytvorNovy(it) },
            onNeuplny = { viewModel.ulozNeuplny(it) },
            onSdiletNeuplny = { viewModel.ulozNeuplny(it, CilAkce.SDILET) },
            onPokracovat = viewModel.tok::pokracuj,
            onZrusitDialog = viewModel.tok::zrusit,
            onZavritVysledek = viewModel.tok::zavri,
            onZkusitZnovu = viewModel::zkusitZnovu,
            onZkusitZnovuTok = viewModel::zkusitZnovuTok,
            onSdileniAno = { viewModel.tok.potvrdSdileni(ano = true) },
            onSdileniNe = { viewModel.tok.potvrdSdileni(ano = false) },
            onZavritNeulozeno = viewModel.tok::zavriNeulozeno,
            onStavEet = onStavEet,
            onProdej = onProdej,
            onVybratZnovu = viewModel.tok::znovuVybrat,
        )
    }
    ExportObsah(uiState, tok, neulozeno, akce, zvyraznenyRok = viewModel.rokVstup)
}
