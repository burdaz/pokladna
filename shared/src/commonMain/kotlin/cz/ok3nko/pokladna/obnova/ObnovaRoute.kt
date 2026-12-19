package cz.ok3nko.pokladna.obnova

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.export.UmisteniFileKit
import cz.ok3nko.pokladna.qr.ZachytitZpet
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import org.koin.compose.viewmodel.koinViewModel

/**
 * Napojení obrazovky obnovy: systémový výběr souboru (FileKit) předá do ViewModelu jen [UmisteniFileKit], nikdy
 * `PlatformFile`; URI ani název se nikde neloguje ani neukládá. Zpět za běhu výměny nic neudělá; po výsledku vede na
 * [onPokracovat].
 */
@Composable
fun ObnovaRoute(onZpet: () -> Unit, onPokracovat: () -> Unit, viewModel: ObnovaViewModel = koinViewModel()) {
    val ui by viewModel.stav.collectAsStateWithLifecycle()
    // bez filtru přípon: Android je převádí na MIME typy a záloha (.zip) by mohla být z některých zdrojů nevybratelná
    val vyber = rememberFilePickerLauncher(type = FileKitType.File(), onError = {}) { soubor ->
        viewModel.vybrano(soubor?.let(::UmisteniFileKit))
    }
    // potvrzení výsledku (tlačítko i Zpět) uvolní dialog volby čísla zařízení, který byl do té doby potlačený
    val pokracovat: () -> Unit = {
        viewModel.potvrdVysledek()
        onPokracovat()
    }
    val zpet: () -> Unit = {
        if (ui.stav is StavObnovy.Hotovo) {
            pokracovat()
        } else if (viewModel.zrusit()) {
            onZpet()
        }
    }
    ZachytitZpet { zpet() }
    // bez `remember`: `zpet` čte aktuální stav, zastaralá lambda by po Hotovo vedla jinam
    val akce = ObnovaAkce(
        onVybrat = { vyber.launch() },
        onZpet = { zpet() },
        onUdajeSpravne = viewModel::zmenUdajeSpravne,
        onCas = viewModel::odpovezCas,
        onObnovit = viewModel::obnov,
        onZrusit = { viewModel.zrusit() },
        onPokracovat = pokracovat,
    )
    ObnovaObsah(ui, akce)
}
