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
import cz.ok3nko.pokladna.resources.printer_bt_restricted
import cz.ok3nko.pokladna.resources.printer_bt_settings_failed
import cz.ok3nko.pokladna.resources.printer_connecting
import cz.ok3nko.pokladna.resources.printer_duration
import cz.ok3nko.pokladna.resources.printer_err_bt_off
import cz.ok3nko.pokladna.resources.printer_err_bt_unsupported
import cz.ok3nko.pokladna.resources.printer_err_busy_register
import cz.ok3nko.pokladna.resources.printer_err_busy_trial
import cz.ok3nko.pokladna.resources.printer_err_cancelled
import cz.ok3nko.pokladna.resources.printer_err_incompatible
import cz.ok3nko.pokladna.resources.printer_err_incompatible_ios
import cz.ok3nko.pokladna.resources.printer_err_interrupted
import cz.ok3nko.pokladna.resources.printer_err_none
import cz.ok3nko.pokladna.resources.printer_err_other
import cz.ok3nko.pokladna.resources.printer_err_permission
import cz.ok3nko.pokladna.resources.printer_err_permission_ios
import cz.ok3nko.pokladna.resources.printer_err_platform
import cz.ok3nko.pokladna.resources.printer_err_unreachable
import cz.ok3nko.pokladna.resources.printer_err_unverified
import cz.ok3nko.pokladna.resources.printer_finishing
import cz.ok3nko.pokladna.resources.printer_keep_open
import cz.ok3nko.pokladna.resources.printer_marks_hint
import cz.ok3nko.pokladna.resources.printer_marks_no
import cz.ok3nko.pokladna.resources.printer_marks_question
import cz.ok3nko.pokladna.resources.printer_marks_unreadable
import cz.ok3nko.pokladna.resources.printer_marks_yes
import cz.ok3nko.pokladna.resources.printer_question
import cz.ok3nko.pokladna.resources.printer_retry
import cz.ok3nko.pokladna.resources.printer_sending
import cz.ok3nko.pokladna.resources.printer_unconfirmed_end
import cz.ok3nko.pokladna.resources.printer_waiting_confirm
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun PrubehTisku(tisk: TiskUi, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    when (tisk) {
        TiskUi.Nic -> Unit

        TiskUi.Pripojovani -> PrubehUkazatel(stringResource(Res.string.printer_connecting), null, akce.onZrusitTisk)

        is TiskUi.Odesilani -> PrubehUkazatel(
            stringResource(Res.string.printer_sending),
            tisk.radek.toFloat() / tisk.radku.coerceAtLeast(1),
            akce.onZrusitTisk,
        )

        // data už odešla: zrušit jde jen čekání na potvrzení tiskárny
        is TiskUi.Dotisk -> if (tisk.cekaNaPotvrzeni) {
            PrubehUkazatel(stringResource(Res.string.printer_waiting_confirm), null, akce.onZrusitTisk)
        } else {
            PrubehUkazatel(stringResource(Res.string.printer_finishing), null, null)
        }

        TiskUi.CiziUloha -> StavovyPruh(UrovenStavu.INFO, MistoZkousky.TISKARNA_TISK_JINY.text())

        is TiskUi.Otazka -> Otazka(tisk.dobaMs, tisk.nepotvrzenyKonec, akce.onOdpoved)

        is TiskUi.OtazkaZnacek -> OtazkaZnacek(tisk.nepotvrzenyKonec, akce.onOdpovedZnacky)

        is TiskUi.Chyba -> ChybaZkousky(tisk.druh, bluetooth, akce)
    }
}

/** Ukazatel běžícího tisku; [podil] `null` = neurčitý, [onZrusit] `null` = zrušit už nejde. */
@Composable
internal fun PrubehUkazatel(text: String, podil: Float?, onZrusit: (() -> Unit)?) {
    Text(text, style = MaterialTheme.typography.titleMedium)
    if (podil == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(progress = { podil }, modifier = Modifier.fillMaxWidth())
    }
    Text(stringResource(Res.string.printer_keep_open), style = MaterialTheme.typography.bodyLarge)
    if (onZrusit != null) SekundarniAkce(stringResource(Res.string.common_cancel), onZrusit)
}

/** Ověření jednotky `ESC J` před zrychlením (docs/47 kap. 13.4, O3). */
@Composable
private fun OtazkaZnacek(nepotvrzenyKonec: Boolean, onOdpoved: (OdpovedZnacek) -> Unit) {
    if (nepotvrzenyKonec) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.printer_unconfirmed_end))
    Text(stringResource(Res.string.printer_marks_question), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(Res.string.printer_marks_hint), style = MaterialTheme.typography.bodyMedium)
    PrimaryActionButton(stringResource(Res.string.printer_marks_yes), { onOdpoved(OdpovedZnacek.STEJNE) })
    SekundarniAkce(stringResource(Res.string.printer_marks_no), { onOdpoved(OdpovedZnacek.RUZNE) })
    SekundarniAkce(stringResource(Res.string.printer_marks_unreadable), { onOdpoved(OdpovedZnacek.NECITELNE) })
}

@Composable
private fun Otazka(dobaMs: Long, nepotvrzenyKonec: Boolean, onOdpoved: (OdpovedTisku) -> Unit) {
    if (nepotvrzenyKonec) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.printer_unconfirmed_end))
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
    StavovyPruh(if (zrusen) UrovenStavu.INFO else UrovenStavu.CHYBA, textChyby(druh, bluetooth.ios))
    when {
        druh == ChybaTisku.CHYBI_OPRAVNENI -> Opravneni(bluetooth)
        druh == ChybaTisku.BT_VYPNUTY -> ZapnoutBluetooth(bluetooth)
    }
    if (bluetooth.nastaveniSelhalo) {
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.printer_bt_settings_failed))
    }
    SekundarniAkce(stringResource(Res.string.printer_retry), akce.onZkusebniTisk)
}

/** Text chyby tisku; sdílí ho obrazovka Účtenka. Věty o vydání mají ve zkoušce vlastní znění. */
@Composable
@Suppress("CyclomaticComplexMethod") // úplný výčet ChybaTisku
internal fun textChyby(druh: ChybaTisku, ios: Boolean): String = stringResource(
    when (druh) {
        ChybaTisku.BEZ_TISKARNY -> Res.string.printer_err_none

        ChybaTisku.NEOVERENO -> Res.string.printer_err_unverified

        ChybaTisku.CHYBI_OPRAVNENI ->
            if (ios) Res.string.printer_err_permission_ios else Res.string.printer_err_permission

        ChybaTisku.BT_VYPNUTY -> Res.string.printer_err_bt_off

        ChybaTisku.BT_NEPODPOROVAN -> Res.string.printer_err_bt_unsupported

        ChybaTisku.BT_OMEZENY -> Res.string.printer_bt_restricted

        ChybaTisku.NEPODPOROVANO_PLATFORMOU -> Res.string.printer_err_platform

        ChybaTisku.TISKNE_JINDE ->
            if (LocalZkusebni.current) Res.string.printer_err_busy_register else Res.string.printer_err_busy_trial

        ChybaTisku.NEDOSTUPNA -> Res.string.printer_err_unreachable

        ChybaTisku.NEKOMPATIBILNI ->
            if (ios) Res.string.printer_err_incompatible_ios else Res.string.printer_err_incompatible

        ChybaTisku.ZAPIS_VYDANI -> MistoZkousky.TISK_CHYBA_VYDANI.klic(LocalZkusebni.current)

        ChybaTisku.SOUBEH -> MistoZkousky.TISK_CHYBA_SOUBEH.klic(LocalZkusebni.current)

        ChybaTisku.LIMIT -> MistoZkousky.TISK_CHYBA_LIMIT.klic(LocalZkusebni.current)

        ChybaTisku.PRILIS_DLOUHA -> MistoZkousky.TISK_CHYBA_DLOUHA.klic(LocalZkusebni.current)

        ChybaTisku.PRERUSENO -> Res.string.printer_err_interrupted

        ChybaTisku.ZRUSENO -> Res.string.printer_err_cancelled

        ChybaTisku.JINA -> Res.string.printer_err_other
    },
)

private const val MS_V_S = 1000f
