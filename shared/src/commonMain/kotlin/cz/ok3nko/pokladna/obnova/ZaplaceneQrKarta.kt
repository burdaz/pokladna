package cz.ok3nko.pokladna.obnova

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.restore_qr_body
import cz.ok3nko.pokladna.resources.restore_qr_confirm
import cz.ok3nko.pokladna.resources.restore_qr_declined
import cz.ok3nko.pokladna.resources.restore_qr_declined_body
import cz.ok3nko.pokladna.resources.restore_qr_declined_no
import cz.ok3nko.pokladna.resources.restore_qr_declined_title
import cz.ok3nko.pokladna.resources.restore_qr_declined_yes
import cz.ok3nko.pokladna.resources.restore_qr_err
import cz.ok3nko.pokladna.resources.restore_qr_err_blocked
import cz.ok3nko.pokladna.resources.restore_qr_err_busy
import cz.ok3nko.pokladna.resources.restore_qr_err_done
import cz.ok3nko.pokladna.resources.restore_qr_err_open_qr
import cz.ok3nko.pokladna.resources.restore_qr_err_save
import cz.ok3nko.pokladna.resources.restore_qr_err_save_storage_full
import cz.ok3nko.pokladna.resources.restore_qr_err_storage_full
import cz.ok3nko.pokladna.resources.restore_qr_err_time
import cz.ok3nko.pokladna.resources.restore_qr_err_unverified
import cz.ok3nko.pokladna.resources.restore_qr_title
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Karty QR plateb zaplacených před obnovou (nad prodejem); bez nich se nic nevykreslí. */
@Composable
fun ZaplaceneQrKarty(viewModel: ZaplaceneQrViewModel = koinViewModel()) {
    val ui by viewModel.stav.collectAsStateWithLifecycle()
    ZaplaceneQrObsah(ui, viewModel::zaevidovat, viewModel::odmitnout)
}

/** Bezstavový obsah karet (testy, ukázky). */
@Composable
fun ZaplaceneQrObsah(
    ui: ZaplaceneQrUi,
    onZaevidovat: (ZaplacenaQr) -> Unit,
    onOdmitnout: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // číslo čekající na potvrzení „Platba nepřišla“ (jen číslo, žádné údaje; přežije otočení)
    var dotaz by rememberSaveable { mutableStateOf<String?>(null) }
    // bez karet a hlášky nic nevykreslit: i prázdný uzel by v Prodeji přidal mezeru a ubral místo nad částkou
    if (ui.polozky.isNotEmpty() || ui.hlaska != null) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
            ui.polozky.forEach { Karta(it, ui.prace != null, onZaevidovat) { dotaz = it.poradCis } }
            ui.hlaska?.let { StavovyPruh(UrovenStavu.CHYBA, stringResource(textHlasky(it))) }
        }
    }
    dotaz?.let { cislo ->
        AlertDialog(
            onDismissRequest = { dotaz = null },
            title = { Text(stringResource(Res.string.restore_qr_declined_title)) },
            text = { Text(stringResource(Res.string.restore_qr_declined_body, cislo)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dotaz = null
                        onOdmitnout(cislo)
                    },
                ) {
                    Text(stringResource(Res.string.restore_qr_declined_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { dotaz = null }) { Text(stringResource(Res.string.restore_qr_declined_no)) }
            },
        )
    }
}

@Composable
private fun Karta(
    q: ZaplacenaQr,
    zaneprazdneno: Boolean,
    onZaevidovat: (ZaplacenaQr) -> Unit,
    onOdmitnout: () -> Unit,
) {
    val rozmery = PokladnaTheme.rozmery
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(
                stringResource(Res.string.restore_qr_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(Res.string.restore_qr_body, q.poradCis, formatKc(q.castka), datumACas(q.cas)),
                style = MaterialTheme.typography.bodyMedium,
            )
            val potvrdit = stringResource(Res.string.restore_qr_confirm)
            PlnaAkce(potvrdit, { onZaevidovat(q) }, enabled = !zaneprazdneno)
            SekundarniAkce(stringResource(Res.string.restore_qr_declined), onOdmitnout, enabled = !zaneprazdneno)
        }
    }
}

internal fun textHlasky(h: HlaskaQrPoObnove) = when (h) {
    HlaskaQrPoObnove.ZASTAVEN -> Res.string.restore_qr_err_blocked
    HlaskaQrPoObnove.CAS -> Res.string.restore_qr_err_time
    HlaskaQrPoObnove.CHYBA -> Res.string.restore_qr_err
    HlaskaQrPoObnove.PLNE_ULOZISTE -> Res.string.restore_qr_err_storage_full
    HlaskaQrPoObnove.OBSAZENO -> Res.string.restore_qr_err_busy
    HlaskaQrPoObnove.VYRIZENO -> Res.string.restore_qr_err_done
    HlaskaQrPoObnove.OTEVRENA_QR -> Res.string.restore_qr_err_open_qr
    HlaskaQrPoObnove.NEOVERENO -> Res.string.restore_qr_err_unverified
    HlaskaQrPoObnove.CHYBA_ULOZENI -> Res.string.restore_qr_err_save
    HlaskaQrPoObnove.CHYBA_ULOZENI_PLNE_ULOZISTE -> Res.string.restore_qr_err_save_storage_full
}
