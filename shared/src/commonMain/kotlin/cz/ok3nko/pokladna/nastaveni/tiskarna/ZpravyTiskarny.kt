package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.printer_change_block
import cz.ok3nko.pokladna.resources.printer_change_raster
import cz.ok3nko.pokladna.resources.printer_change_skip
import cz.ok3nko.pokladna.resources.printer_change_slower
import cz.ok3nko.pokladna.resources.printer_change_tail
import cz.ok3nko.pokladna.resources.printer_change_width
import cz.ok3nko.pokladna.resources.printer_change_write_type
import cz.ok3nko.pokladna.resources.printer_confirm_send
import cz.ok3nko.pokladna.resources.printer_confirm_text
import cz.ok3nko.pokladna.resources.printer_confirm_title
import cz.ok3nko.pokladna.resources.printer_forget_confirm
import cz.ok3nko.pokladna.resources.printer_forget_text
import cz.ok3nko.pokladna.resources.printer_forget_text_ios
import cz.ok3nko.pokladna.resources.printer_forget_title
import cz.ok3nko.pokladna.resources.printer_manual_width
import cz.ok3nko.pokladna.resources.printer_nothing_helps
import cz.ok3nko.pokladna.resources.printer_nothing_helps_text
import cz.ok3nko.pokladna.resources.printer_profile_changed
import cz.ok3nko.pokladna.resources.printer_reverted
import cz.ok3nko.pokladna.resources.printer_speed_up_failed
import cz.ok3nko.pokladna.resources.printer_text_kept
import cz.ok3nko.pokladna.resources.printer_trying
import cz.ok3nko.pokladna.resources.printer_unit_mismatch
import cz.ok3nko.pokladna.resources.printer_unnamed
import cz.ok3nko.pokladna.resources.printer_verified
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun Zprava(zprava: ZpravaTiskarny, profil: ProfilTiskarny?) {
    val (uroven, text) = when (zprava) {
        ZpravaTiskarny.Overeno -> UrovenStavu.OK to stringResource(Res.string.printer_verified)

        is ZpravaTiskarny.Zkousim ->
            UrovenStavu.INFO to stringResource(Res.string.printer_trying, textZmeny(zprava.zmena))

        ZpravaTiskarny.NicNepomuze -> UrovenStavu.CHYBA to stringResource(
            if (profil?.rezim == RezimTisku.RASTR) {
                Res.string.printer_nothing_helps
            } else {
                Res.string.printer_nothing_helps_text
            },
        )

        ZpravaTiskarny.RucniSirka -> UrovenStavu.VAROVANI to stringResource(Res.string.printer_manual_width)

        ZpravaTiskarny.Vraceno -> UrovenStavu.INFO to stringResource(Res.string.printer_reverted)

        ZpravaTiskarny.ZrychleniSelhalo -> UrovenStavu.INFO to stringResource(Res.string.printer_speed_up_failed)

        ZpravaTiskarny.ZustavaText -> UrovenStavu.INFO to stringResource(Res.string.printer_text_kept)

        ZpravaTiskarny.ProfilZmenen -> UrovenStavu.VAROVANI to stringResource(Res.string.printer_profile_changed)

        ZpravaTiskarny.JednotkaNesedi -> UrovenStavu.INFO to stringResource(Res.string.printer_unit_mismatch)
    }
    StavovyPruh(uroven, text)
}

@Composable
private fun textZmeny(z: ZmenaPruvodce): String = stringResource(
    when (z) {
        ZmenaPruvodce.TYP_ZAPISU -> Res.string.printer_change_write_type
        ZmenaPruvodce.PRIKAZ_RASTRU -> Res.string.printer_change_raster
        ZmenaPruvodce.POMALEJSI_PRENOS -> Res.string.printer_change_slower
        ZmenaPruvodce.DELSI_DOTISK -> Res.string.printer_change_tail
        ZmenaPruvodce.MENSI_BLOK -> Res.string.printer_change_block
        ZmenaPruvodce.SIRKA -> Res.string.printer_change_width
        ZmenaPruvodce.PRESKAKOVANI -> Res.string.printer_change_skip
    },
)

@Composable
internal fun Dialogy(uiState: TiskarnaUiState, akce: AkceTiskarny, ios: Boolean) {
    uiState.potvrditKandidata?.let { k ->
        val nazev = k.nazev.ifBlank { stringResource(Res.string.printer_unnamed) } + " " + k.konecAdresy
        Potvrzeni(
            titulek = stringResource(Res.string.printer_confirm_title),
            text = stringResource(Res.string.printer_confirm_text, nazev),
            ano = stringResource(Res.string.printer_confirm_send),
            onAno = akce.onPotvrditKandidata,
            onNe = akce.onZrusitKandidata,
        )
    }
    if (uiState.potvrditZapomenuti) {
        Potvrzeni(
            titulek = stringResource(Res.string.printer_forget_title),
            text = stringResource(if (ios) Res.string.printer_forget_text_ios else Res.string.printer_forget_text),
            ano = stringResource(Res.string.printer_forget_confirm),
            onAno = akce.onPotvrditZapomenuti,
            onNe = akce.onNezapominat,
        )
    }
}

@Composable
private fun Potvrzeni(titulek: String, text: String, ano: String, onAno: () -> Unit, onNe: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNe,
        title = { Text(titulek) },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onAno) { Text(ano) } },
        dismissButton = { TextButton(onClick = onNe) { Text(stringResource(Res.string.common_cancel)) } },
    )
}
