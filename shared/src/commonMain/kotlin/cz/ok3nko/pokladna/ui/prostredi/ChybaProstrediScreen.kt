package cz.ok3nko.pokladna.ui.prostredi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.oaplikaci.NahlasitChybuTlacitko
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.env_block_code
import cz.ok3nko.pokladna.resources.env_block_deadline
import cz.ok3nko.pokladna.resources.env_block_keep_data
import cz.ok3nko.pokladna.resources.env_block_keep_data_install
import cz.ok3nko.pokladna.resources.env_block_share_failed
import cz.ok3nko.pokladna.resources.env_block_share_log
import cz.ok3nko.pokladna.resources.env_block_text
import cz.ok3nko.pokladna.resources.env_block_text_dev_install
import cz.ok3nko.pokladna.resources.env_block_text_not_iphone
import cz.ok3nko.pokladna.resources.env_block_text_unknown_install
import cz.ok3nko.pokladna.resources.env_block_title
import cz.ok3nko.pokladna.resources.env_block_update
import cz.ok3nko.pokladna.resources.report_log_note
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Napojení chybové obrazovky pojistky prostředí na ViewModel (jen v grafu Zablokovano). */
@Composable
internal fun ChybaProstrediRoute(viewModel: ChybaProstrediViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ChybaProstrediObsah(uiState = uiState, onSdiletLog = viewModel::sdilejLog)
}

/**
 * Texty chybové obrazovky závislé na důvodu; [zachovejteData] = bod „neodinstalovávejte“,
 * [vyzvaKAktualizaci] = bod „aktualizujte z obchodu“.
 */
internal data class TextyBlokace(
    val text: StringResource,
    val zachovejteData: StringResource,
    val vyzvaKAktualizaci: Boolean,
)

private fun textyInstalace(text: StringResource) =
    TextyBlokace(text, Res.string.env_block_keep_data_install, vyzvaKAktualizaci = false)

/** Chybné sestavení (P1–P8) radí aktualizaci, blokace podle instalace (P9–P12, docs/54 kap. 4.3) ne. */
internal fun textyBlokace(duvod: DuvodBlokace): TextyBlokace = when (duvod) {
    DuvodBlokace.CHYBA_CTENI,
    DuvodBlokace.TYP_NEZJISTEN,
    DuvodBlokace.ID_NEZJISTENO,
    DuvodBlokace.CIZI_ID,
    DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID,
    DuvodBlokace.VYDANI_BINARKA_LADICI_ID,
    DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE,
    DuvodBlokace.JINY_PROCES,
    -> TextyBlokace(Res.string.env_block_text, Res.string.env_block_keep_data, vyzvaKAktualizaci = true)

    DuvodBlokace.PRODUKCE_NA_SIMULATORU,
    DuvodBlokace.PRODUKCE_NA_MACU,
    -> textyInstalace(Res.string.env_block_text_not_iphone)

    DuvodBlokace.VYVOJOVA_INSTALACE -> textyInstalace(Res.string.env_block_text_dev_install)

    DuvodBlokace.INSTALACE_NEZJISTENA -> textyInstalace(Res.string.env_block_text_unknown_install)
}

/**
 * Bezstavový obsah chybové obrazovky (docs/27 kap. 2.5, P2 A): co se stalo, nemazat data, aktualizovat,
 * lhůta běží, kód a sdílení logu. Záměrně bez tlačítka k obejití a bez typu binárky a ID aplikace.
 */
@Composable
internal fun ChybaProstrediObsah(
    uiState: ChybaProstrediUiState,
    onSdiletLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    val texty = textyBlokace(uiState.duvod)
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Text(
            text = stringResource(Res.string.env_block_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error,
        )
        Text(text = stringResource(texty.text), style = MaterialTheme.typography.bodyLarge)
        Bod(stringResource(texty.zachovejteData), zvyraznit = true)
        if (texty.vyzvaKAktualizaci) Bod(stringResource(Res.string.env_block_update))
        Bod(stringResource(Res.string.env_block_deadline), zvyraznit = true)
        Text(
            text = stringResource(Res.string.env_block_code, uiState.kod),
            style = MaterialTheme.typography.titleMedium,
        )
        NahlasitChybuTlacitko()
        if (uiState.sdileniDostupne) {
            SekundarniAkce(
                text = stringResource(Res.string.env_block_share_log),
                onClick = onSdiletLog,
                enabled = !uiState.sdileniBezi,
            )
            Text(text = stringResource(Res.string.report_log_note), style = MaterialTheme.typography.bodyMedium)
        }
        if (uiState.chybaSdileni) {
            Text(
                text = stringResource(Res.string.env_block_share_failed),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun Bod(text: String, zvyraznit: Boolean = false) {
    Text(
        text = "•  $text",
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (zvyraznit) FontWeight.Bold else null,
    )
}
