package cz.ok3nko.pokladna.staveet

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.cert_import_action
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_confirm
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.eet_update_app
import cz.ok3nko.pokladna.resources.zasah_text
import cz.ok3nko.pokladna.resources.zasah_title
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import org.jetbrains.compose.resources.stringResource

/**
 * Akce u blokace fronty ve stejném pořadí na Potvrzení i ve Stavu EET ([akceBlokace], docs/33 kap. 2.4, 2.5).
 * „Zkusit znovu“ (`uvolnitBlokaci` je globální zásah) jen po potvrzení větou o dopadu na všechny tržby.
 */
@Composable
fun AkceBlokaceSada(
    blokace: Blokace,
    onImportovatCertifikat: () -> Unit,
    onUvolnit: (Blokace) -> Unit,
    enabled: Boolean = true,
) {
    var dialog by remember { mutableStateOf(false) }
    akceBlokace(blokace).forEach { a ->
        when (a) {
            AkceBlokace.IMPORTOVAT_CERTIFIKAT ->
                SekundarniAkce(stringResource(Res.string.cert_import_action), onImportovatCertifikat)

            AkceBlokace.ZKUSIT_ZNOVU ->
                SekundarniAkce(stringResource(Res.string.common_try_again), { dialog = true }, enabled = enabled)

            AkceBlokace.AKTUALIZOVAT_APLIKACI ->
                Text(stringResource(Res.string.eet_update_app), style = MaterialTheme.typography.bodyMedium)

            AkceBlokace.SDILET_LOG -> SdiletLogTlacitko()
        }
    }
    if (dialog) {
        AlertDialog(
            onDismissRequest = { dialog = false },
            title = { Text(stringResource(Res.string.zasah_title)) },
            text = { Text(stringResource(Res.string.zasah_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialog = false
                        onUvolnit(blokace)
                    },
                ) { Text(stringResource(Res.string.common_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = false }) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }
}
