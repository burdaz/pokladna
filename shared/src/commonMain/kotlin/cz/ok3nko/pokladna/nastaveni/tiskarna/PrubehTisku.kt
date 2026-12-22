package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.printer_answer_cut
import cz.ok3nko.pokladna.resources.printer_answer_garbage
import cz.ok3nko.pokladna.resources.printer_answer_nothing
import cz.ok3nko.pokladna.resources.printer_answer_ok
import cz.ok3nko.pokladna.resources.printer_answer_stretched
import cz.ok3nko.pokladna.resources.printer_bt_on
import cz.ok3nko.pokladna.resources.printer_bt_settings_failed
import cz.ok3nko.pokladna.resources.printer_busy_other
import cz.ok3nko.pokladna.resources.printer_connecting
import cz.ok3nko.pokladna.resources.printer_duration
import cz.ok3nko.pokladna.resources.printer_err_bt_off
import cz.ok3nko.pokladna.resources.printer_err_bt_unsupported
import cz.ok3nko.pokladna.resources.printer_err_busy_register
import cz.ok3nko.pokladna.resources.printer_err_busy_trial
import cz.ok3nko.pokladna.resources.printer_err_cancelled
import cz.ok3nko.pokladna.resources.printer_err_conflict
import cz.ok3nko.pokladna.resources.printer_err_incompatible
import cz.ok3nko.pokladna.resources.printer_err_interrupted
import cz.ok3nko.pokladna.resources.printer_err_limit
import cz.ok3nko.pokladna.resources.printer_err_none
import cz.ok3nko.pokladna.resources.printer_err_other
import cz.ok3nko.pokladna.resources.printer_err_permission
import cz.ok3nko.pokladna.resources.printer_err_platform
import cz.ok3nko.pokladna.resources.printer_err_too_long
import cz.ok3nko.pokladna.resources.printer_err_unreachable
import cz.ok3nko.pokladna.resources.printer_err_unverified
import cz.ok3nko.pokladna.resources.printer_err_write_issue
import cz.ok3nko.pokladna.resources.printer_finishing
import cz.ok3nko.pokladna.resources.printer_keep_open
import cz.ok3nko.pokladna.resources.printer_question
import cz.ok3nko.pokladna.resources.printer_retry
import cz.ok3nko.pokladna.resources.printer_sending
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun PrubehTisku(tisk: TiskUi, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    when (tisk) {
        TiskUi.Nic -> Unit

        TiskUi.Pripojovani -> Prubeh(stringResource(Res.string.printer_connecting), null, akce.onZrusitTisk)

        is TiskUi.Odesilani -> Prubeh(
            stringResource(Res.string.printer_sending),
            tisk.radek.toFloat() / tisk.radku.coerceAtLeast(1),
            akce.onZrusitTisk,
        )

        // data už odešla, zrušit nejde
        TiskUi.Dotisk -> Prubeh(stringResource(Res.string.printer_finishing), null, null)

        TiskUi.CiziUloha -> StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.printer_busy_other))

        is TiskUi.Otazka -> Otazka(tisk.dobaMs, akce.onOdpoved)

        is TiskUi.Chyba -> ChybaZkousky(tisk.druh, bluetooth, akce)
    }
}

@Composable
private fun Prubeh(text: String, podil: Float?, onZrusit: (() -> Unit)?) {
    Text(text, style = MaterialTheme.typography.titleMedium)
    if (podil == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(progress = { podil }, modifier = Modifier.fillMaxWidth())
    }
    Text(stringResource(Res.string.printer_keep_open), style = MaterialTheme.typography.bodyLarge)
    if (onZrusit != null) SekundarniAkce(stringResource(Res.string.common_cancel), onZrusit)
}

@Composable
private fun Otazka(dobaMs: Long, onOdpoved: (OdpovedTisku) -> Unit) {
    Text(stringResource(Res.string.printer_question), style = MaterialTheme.typography.titleLarge)
    Text(
        stringResource(Res.string.printer_duration, (dobaMs / MS_V_S).roundToInt()),
        style = MaterialTheme.typography.bodyMedium,
    )
    PrimaryActionButton(stringResource(Res.string.printer_answer_ok), { onOdpoved(OdpovedTisku.V_PORADKU) })
    listOf(
        OdpovedTisku.NIC_NEVYJELO to Res.string.printer_answer_nothing,
        OdpovedTisku.NESMYSLY to Res.string.printer_answer_garbage,
        OdpovedTisku.USEKNUTE to Res.string.printer_answer_cut,
        OdpovedTisku.ROZTAZENE to Res.string.printer_answer_stretched,
    ).forEach { (odpoved, text) -> SekundarniAkce(stringResource(text), { onOdpoved(odpoved) }) }
}

@Composable
private fun ChybaZkousky(druh: ChybaTisku, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    val zrusen = druh == ChybaTisku.ZRUSENO
    StavovyPruh(if (zrusen) UrovenStavu.INFO else UrovenStavu.CHYBA, textChyby(druh))
    when {
        druh == ChybaTisku.CHYBI_OPRAVNENI -> Opravneni(bluetooth)
        druh == ChybaTisku.BT_VYPNUTY -> PlnaAkce(stringResource(Res.string.printer_bt_on), bluetooth::zapnout)
    }
    if (bluetooth.nastaveniSelhalo) {
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.printer_bt_settings_failed))
    }
    SekundarniAkce(stringResource(Res.string.printer_retry), akce.onZkusebniTisk)
}

@Composable
@Suppress("CyclomaticComplexMethod") // úplný výčet ChybaTisku
private fun textChyby(druh: ChybaTisku): String = stringResource(
    when (druh) {
        ChybaTisku.BEZ_TISKARNY -> Res.string.printer_err_none

        ChybaTisku.NEOVERENO -> Res.string.printer_err_unverified

        ChybaTisku.CHYBI_OPRAVNENI -> Res.string.printer_err_permission

        ChybaTisku.BT_VYPNUTY -> Res.string.printer_err_bt_off

        ChybaTisku.BT_NEPODPOROVAN -> Res.string.printer_err_bt_unsupported

        ChybaTisku.NEPODPOROVANO_PLATFORMOU -> Res.string.printer_err_platform

        ChybaTisku.TISKNE_JINDE ->
            if (LocalZkusebni.current) Res.string.printer_err_busy_register else Res.string.printer_err_busy_trial

        ChybaTisku.NEDOSTUPNA -> Res.string.printer_err_unreachable

        ChybaTisku.NEKOMPATIBILNI -> Res.string.printer_err_incompatible

        ChybaTisku.ZAPIS_VYDANI -> Res.string.printer_err_write_issue

        ChybaTisku.SOUBEH -> Res.string.printer_err_conflict

        ChybaTisku.LIMIT -> Res.string.printer_err_limit

        ChybaTisku.PRILIS_DLOUHA -> Res.string.printer_err_too_long

        ChybaTisku.PRERUSENO -> Res.string.printer_err_interrupted

        ChybaTisku.ZRUSENO -> Res.string.printer_err_cancelled

        ChybaTisku.JINA -> Res.string.printer_err_other
    },
)

private const val MS_V_S = 1000f
