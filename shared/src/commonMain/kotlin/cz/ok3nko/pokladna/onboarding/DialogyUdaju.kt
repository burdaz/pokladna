package cz.ok3nko.pokladna.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.data_cert_offer_later
import cz.ok3nko.pokladna.resources.data_cert_offer_text
import cz.ok3nko.pokladna.resources.data_cert_offer_title
import cz.ok3nko.pokladna.resources.data_cert_offer_yes
import cz.ok3nko.pokladna.resources.data_change_confirm
import cz.ok3nko.pokladna.resources.data_change_effect
import cz.ok3nko.pokladna.resources.data_change_line
import cz.ok3nko.pokladna.resources.data_change_same_payer
import cz.ok3nko.pokladna.resources.data_change_title
import cz.ok3nko.pokladna.resources.data_change_unique
import cz.ok3nko.pokladna.resources.onb_field_eic
import cz.ok3nko.pokladna.resources.onb_field_register
import cz.ok3nko.pokladna.resources.onb_field_unit
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** „Změnit údaje pokladny?“ (docs/44 kap. 7): jen změněná pole, dopad na tržby a jedinečnost ID v jednotce. */
@Composable
internal fun DialogZmenUdaju(zmeny: List<ZmenaUdaje>, onPotvrdit: () -> Unit, onZrusit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZrusit,
        title = { Text(stringResource(Res.string.data_change_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
            ) {
                zmeny.forEach {
                    Text(
                        stringResource(Res.string.data_change_line, nazevPole(it.pole), it.stare, it.nove),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (zmeny.any { it.pole == PoleUdaju.EIC }) Text(stringResource(Res.string.data_change_same_payer))
                Text(stringResource(Res.string.data_change_effect))
                if (zmeny.any { it.pole != PoleUdaju.EIC }) Text(stringResource(Res.string.data_change_unique))
            }
        },
        confirmButton = { TextButton(onClick = onPotvrdit) { Text(stringResource(Res.string.data_change_confirm)) } },
        dismissButton = { TextButton(onClick = onZrusit) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

@Composable
private fun nazevPole(p: PoleUdaju): String = stringResource(
    when (p) {
        PoleUdaju.EIC -> Res.string.onb_field_eic
        PoleUdaju.ID_JEDNOTKY -> Res.string.onb_field_unit
        PoleUdaju.ID_POKL -> Res.string.onb_field_register
    },
)

/** Po změně EIČ: certifikát má zatím původní EIČ, nabídnout výměnu. */
@Composable
internal fun DialogNabidkyCertifikatu(onNahrat: () -> Unit, onPozdeji: () -> Unit) {
    AlertDialog(
        onDismissRequest = onPozdeji,
        title = { Text(stringResource(Res.string.data_cert_offer_title)) },
        text = { Text(stringResource(Res.string.data_cert_offer_text)) },
        confirmButton = { TextButton(onClick = onNahrat) { Text(stringResource(Res.string.data_cert_offer_yes)) } },
        dismissButton = {
            TextButton(onClick = onPozdeji) { Text(stringResource(Res.string.data_cert_offer_later)) }
        },
    )
}
