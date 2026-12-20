package cz.ok3nko.pokladna.obnova

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.restore_cert_body
import cz.ok3nko.pokladna.resources.restore_cert_body_unknown
import cz.ok3nko.pokladna.resources.restore_cert_import
import cz.ok3nko.pokladna.resources.restore_cert_later
import cz.ok3nko.pokladna.resources.restore_cert_title
import cz.ok3nko.pokladna.zarizeni.RozhodnutiZarizeniHost
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Dialog volby Z je potlačený jen na trase obnovy: za běhu výměny (DB se otevře dřív, než správce ohlásí výsledek)
 * a se zobrazeným výsledkem (`Hotovo`).
 */
fun jeDialogPotlacen(naTraseObnovy: Boolean, obnova: StavObnovy): Boolean =
    naTraseObnovy && (obnova is StavObnovy.Obnovuje || obnova is StavObnovy.Hotovo)

/**
 * Překryv nad grafem tras (docs/43 kap. 2.3 kroky 8–9): dialog rozhodnutí o zařízení se ukáže, až když obsluha potvrdí
 * výsledek obnovy ([StavObnovy.Hotovo] ho do té doby potlačuje; po smrti procesu nebo opuštění se ukáže běžně), a po
 * volbě čísla zařízení výzva k importu certifikátu.
 */
@Composable
fun ObnovaHostitel(
    onCertifikat: () -> Unit,
    naTraseObnovy: Boolean,
    spravce: SpravceObnovy = koinInject(),
    viewModel: CertifikatPoObnoveViewModel = koinViewModel(),
) {
    val stav by spravce.stav.collectAsStateWithLifecycle()
    val krok by viewModel.krok.collectAsStateWithLifecycle()
    // dialog se potlačuje jen dokud je výsledek obnovy skutečně na obrazovce (trasa Obnova); po zániku Activity
    // (zásobník tras je jinde) by potlačení nechalo prodej stát bez dialogu
    if (!jeDialogPotlacen(naTraseObnovy, stav)) RozhodnutiZarizeniHost()
    if (krok != KrokCertifikatu.ZADNY) {
        val telo = if (krok == KrokCertifikatu.VYZVA_NEZJISTENO) {
            Res.string.restore_cert_body_unknown
        } else {
            Res.string.restore_cert_body
        }
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text(stringResource(Res.string.restore_cert_title)) },
            text = { Text(stringResource(telo)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.zavrit()
                        onCertifikat()
                    },
                ) { Text(stringResource(Res.string.restore_cert_import)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::zavrit) { Text(stringResource(Res.string.restore_cert_later)) }
            },
        )
    }
}
