@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = composable + třída akcí

package cz.ok3nko.pokladna.storno

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.DialogPotvrzeniCasu
import cz.ok3nko.pokladna.cas.KartaCasu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.historie.ChybaHistorie
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.detail_eet_loading
import cz.ok3nko.pokladna.resources.detail_error
import cz.ok3nko.pokladna.resources.detail_not_found
import cz.ok3nko.pokladna.resources.detail_storno_rejected_warning
import cz.ok3nko.pokladna.resources.error_environment_closed
import cz.ok3nko.pokladna.resources.history_waiting_db
import cz.ok3nko.pokladna.resources.storno_action
import cz.ok3nko.pokladna.resources.storno_amount_label
import cz.ok3nko.pokladna.resources.storno_busy
import cz.ok3nko.pokladna.resources.storno_close
import cz.ok3nko.pokladna.resources.storno_combined_hint
import cz.ok3nko.pokladna.resources.storno_confirm_cash
import cz.ok3nko.pokladna.resources.storno_confirm_text
import cz.ok3nko.pokladna.resources.storno_confirm_title
import cz.ok3nko.pokladna.resources.storno_confirm_transfer
import cz.ok3nko.pokladna.resources.storno_confirm_yes
import cz.ok3nko.pokladna.resources.storno_err_amount
import cz.ok3nko.pokladna.resources.storno_err_data
import cz.ok3nko.pokladna.resources.storno_err_db
import cz.ok3nko.pokladna.resources.storno_err_device
import cz.ok3nko.pokladna.resources.storno_err_exhausted
import cz.ok3nko.pokladna.resources.storno_err_generic
import cz.ok3nko.pokladna.resources.storno_err_invalid_input
import cz.ok3nko.pokladna.resources.storno_err_keystore
import cz.ok3nko.pokladna.resources.storno_err_not_configured
import cz.ok3nko.pokladna.resources.storno_err_not_sale
import cz.ok3nko.pokladna.resources.storno_err_original_missing
import cz.ok3nko.pokladna.resources.storno_err_over
import cz.ok3nko.pokladna.resources.storno_err_program
import cz.ok3nko.pokladna.resources.storno_err_restart
import cz.ok3nko.pokladna.resources.storno_err_storage_full
import cz.ok3nko.pokladna.resources.storno_err_storage_full_transfer
import cz.ok3nko.pokladna.resources.storno_err_sum
import cz.ok3nko.pokladna.resources.storno_err_supplement
import cz.ok3nko.pokladna.resources.storno_err_time
import cz.ok3nko.pokladna.resources.storno_err_verify_only
import cz.ok3nko.pokladna.resources.storno_input_cash_cents
import cz.ok3nko.pokladna.resources.storno_input_invalid
import cz.ok3nko.pokladna.resources.storno_input_over
import cz.ok3nko.pokladna.resources.storno_input_over_part
import cz.ok3nko.pokladna.resources.storno_input_zero
import cz.ok3nko.pokladna.resources.storno_irreversible
import cz.ok3nko.pokladna.resources.storno_method_cash
import cz.ok3nko.pokladna.resources.storno_method_cash_hint
import cz.ok3nko.pokladna.resources.storno_method_title
import cz.ok3nko.pokladna.resources.storno_method_transfer
import cz.ok3nko.pokladna.resources.storno_method_transfer_hint
import cz.ok3nko.pokladna.resources.storno_none_left
import cz.ok3nko.pokladna.resources.storno_remaining
import cz.ok3nko.pokladna.resources.storno_saved_open
import cz.ok3nko.pokladna.resources.storno_saved_text
import cz.ok3nko.pokladna.resources.storno_saved_title
import cz.ok3nko.pokladna.resources.storno_time_note
import cz.ok3nko.pokladna.resources.storno_title
import cz.ok3nko.pokladna.resources.storno_title_loading
import cz.ok3nko.pokladna.resources.storno_unclear_action
import cz.ok3nko.pokladna.resources.storno_unclear_text
import cz.ok3nko.pokladna.resources.storno_unclear_title
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class StornoAkce(
    val onZpet: () -> Unit,
    val onVstup: (String) -> Unit,
    val onZpusob: (ZpusobVraceni) -> Unit,
    val onVratit: () -> Unit,
    val onZavriDialog: () -> Unit,
    val onPotvrd: () -> Unit,
    val onOverZnovu: () -> Unit,
    val onZavriHlasku: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    /** Karta času po `NeverohodnyCas` a potvrzovací dialog času bez PINu. */
    val cas: AkceCasu = AkceCasu.Zadne,
    /** „Otevřít potvrzení“ u storna, které vzniklo jinde. */
    val onOtevriUlozene: () -> Unit = {},
) {
    companion object {
        val Zadne = StornoAkce({}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Bezstavový obsah Storna (docs/36 kap. 4.2, 6.4): hlavička, „Nelze vzít zpět“, zbývá vrátit, částka, způsob vrácení,
 * hlášky a dole „Vrátit X Kč“ (64 dp) a „Zrušit“ (56 dp). Potvrzení dialogem s výchozím fokusem na „Zrušit“.
 */
@Composable
fun StornoObsah(stav: StornoUiState, akce: StornoAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(
            titulek = stav.poradCis?.let { stringResource(Res.string.storno_title, it) }
                ?: stringResource(Res.string.storno_title_loading),
            // během ukládání se z obrazovky neodchází (výsledek by se ztratil z dohledu)
            onZpet = if (stav.ukladam) null else akce.onZpet,
        )
        when {
            stav.ulozeno != null -> KartaKrokUlozeno(akce)
            stav.nacitani -> Text(stringResource(Res.string.detail_eet_loading))
            stav.chybaNacteni != null -> ChybaNacteni(stav.chybaNacteni, akce)
            stav.stornovatelnost != Stornovatelnost.MOZNE -> NelzeStornovat(stav, akce)
            else -> Formular(stav, akce)
        }
    }
    stav.dialog?.let { DialogPotvrzeni(it, akce) }
    stav.cas.dialog?.let { DialogPotvrzeniCasu(it, akce.cas) }
}

/** Storno vzniklo jinde (např. po návratu na obrazovku): nic se nespouští znovu, jen se otevře jeho potvrzení. */
@Composable
private fun KartaKrokUlozeno(akce: StornoAkce) {
    KartaBlokace(
        titulek = stringResource(Res.string.storno_saved_title),
        text = stringResource(Res.string.storno_saved_text),
        uroven = UrovenStavu.OK,
    ) {
        PrimaryActionButton(stringResource(Res.string.storno_saved_open), akce.onOtevriUlozene)
    }
}

@Composable
private fun ChybaNacteni(chyba: ChybaHistorie, akce: StornoAkce) {
    Text(
        text = stringResource(
            when (chyba) {
                ChybaHistorie.CEKA_NA_DB -> Res.string.history_waiting_db
                ChybaHistorie.NENALEZENO -> Res.string.detail_not_found
                ChybaHistorie.CHYBA -> Res.string.detail_error
            },
        ),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (chyba == ChybaHistorie.CHYBA) SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
}

@Composable
private fun NelzeStornovat(stav: StornoUiState, akce: StornoAkce) {
    val text = if (stav.stornovatelnost == Stornovatelnost.NENI_PRODEJ) {
        Res.string.storno_err_not_sale
    } else {
        Res.string.storno_none_left
    }
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    SekundarniAkce(stringResource(Res.string.storno_close), akce.onZpet)
}

@Composable
private fun ColumnScope.Formular(stav: StornoUiState, akce: StornoAkce) {
    val rozmery = PokladnaTheme.rozmery
    val posun = rememberScrollState()
    // výsledek (karta) je nahoře a formulář se k němu odroluje: dole pod volbou způsobu by zůstal mimo obrazovku
    LaunchedEffect(stav.nejasny, stav.chyba) { if (stav.nejasny || stav.chyba != null) posun.animateScrollTo(0) }
    Column(
        modifier = Modifier.weight(1f).verticalScroll(posun),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Hlasky(stav, akce)
        if (stav.odmitnuta) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.detail_storno_rejected_warning))
        Text(
            stringResource(Res.string.storno_irreversible),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            stringResource(Res.string.storno_remaining, formatKc(stav.zbytek)),
            style = MaterialTheme.typography.titleLarge,
        )
        stav.kombinovana?.let {
            StavovyPruh(
                UrovenStavu.INFO,
                stringResource(Res.string.storno_combined_hint, formatKc(it.hotove), formatKc(it.prevod)),
            )
        }
        PoleCastky(stav, akce)
        VolbaZpusobu(stav, akce)
    }
    PrimaryActionButton(
        text = stringResource(Res.string.storno_action, formatKc(stav.zadani.castka ?: stav.zbytek)),
        onClick = akce.onVratit,
        enabled = stav.lzeVratit,
    )
    SekundarniAkce(stringResource(Res.string.common_cancel), akce.onZpet, enabled = !stav.ukladam)
}

@Composable
private fun PoleCastky(stav: StornoUiState, akce: StornoAkce) {
    val chyba = stav.zadani.chyba
    OutlinedTextField(
        value = stav.vstup,
        onValueChange = akce.onVstup,
        label = { Text(stringResource(Res.string.storno_amount_label)) },
        isError = chyba != null,
        supportingText = chyba?.let { { Text(textZadani(it, stav)) } },
        singleLine = true,
        enabled = !stav.ukladam && !stav.nejasny,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Zbývá vrátit ze zvolené části kombinované platby (hotové, nebo QR). */
private fun zbytekCasti(stav: StornoUiState): Halere =
    stav.kombinovana?.let { if (stav.zpusob == ZpusobVraceni.HOTOVE) it.hotove else it.prevod } ?: stav.zbytek

@Composable
private fun textZadani(c: ChybaZadani, stav: StornoUiState): String = when (c) {
    ChybaZadani.NULA -> stringResource(Res.string.storno_input_zero)
    ChybaZadani.NEPLATNA -> stringResource(Res.string.storno_input_invalid)
    ChybaZadani.PREVYSUJE -> stringResource(Res.string.storno_input_over, formatKc(stav.zbytek))
    ChybaZadani.PREVYSUJE_CAST -> stringResource(Res.string.storno_input_over_part, formatKc(zbytekCasti(stav)))
    ChybaZadani.HALERE_HOTOVE -> stringResource(Res.string.storno_input_cash_cents)
}

@Composable
private fun VolbaZpusobu(stav: StornoUiState, akce: StornoAkce) {
    Text(stringResource(Res.string.storno_method_title), style = MaterialTheme.typography.titleMedium)
    Column(modifier = Modifier.selectableGroup()) {
        MoznostZpusobu(
            text = stringResource(Res.string.storno_method_cash),
            vybrano = stav.zpusob == ZpusobVraceni.HOTOVE,
            enabled = !stav.ukladam && !stav.nejasny,
            onClick = { akce.onZpusob(ZpusobVraceni.HOTOVE) },
        )
        MoznostZpusobu(
            text = stringResource(Res.string.storno_method_transfer),
            vybrano = stav.zpusob == ZpusobVraceni.PREVOD,
            enabled = !stav.ukladam && !stav.nejasny,
            onClick = { akce.onZpusob(ZpusobVraceni.PREVOD) },
        )
    }
    Text(
        text = stringResource(
            if (stav.zpusob == ZpusobVraceni.PREVOD) {
                Res.string.storno_method_transfer_hint
            } else {
                Res.string.storno_method_cash_hint
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun MoznostZpusobu(text: String, vybrano: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .selectable(selected = vybrano, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        RadioButton(selected = vybrano, onClick = null, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Hlasky(stav: StornoUiState, akce: StornoAkce) {
    if (stav.nejasny) {
        KartaBlokace(
            titulek = stringResource(Res.string.storno_unclear_title),
            text = stringResource(Res.string.storno_unclear_text),
        ) {
            PrimaryActionButton(stringResource(Res.string.storno_unclear_action), akce.onOverZnovu)
        }
    }
    val chyba = stav.chyba ?: return
    // `NeverohodnyCas`: karta času z U2b (údaje, „Nastavit čas“, „Hodiny jsou správné“)
    if (chyba == ChybaStorna.CAS && stav.cas.karta != null) {
        KartaCasu(
            ui = stav.cas,
            nastaveni = stav.nastaveniCasu,
            akce = akce.cas,
            zakazProdeje = false,
            uvod = stringResource(Res.string.storno_time_note),
            onZpet = akce.onZavriHlasku,
        )
        return
    }
    KartaBlokace(titulek = stringResource(Res.string.storno_title_loading), text = stringResource(textChyby(chyba))) {
        SekundarniAkce(stringResource(Res.string.common_understood), akce.onZavriHlasku)
        if (chyba == ChybaStorna.DB_NEDOSTUPNA || chyba == ChybaStorna.CHYBA || chyba == ChybaStorna.CHYBA_PROGRAMU) {
            SdiletLogTlacitko()
        }
    }
}

@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování enumu na texty
internal fun textChyby(c: ChybaStorna): StringResource = when (c) {
    ChybaStorna.OBSAZENO -> Res.string.storno_busy
    ChybaStorna.PUVODNI_NEEXISTUJE -> Res.string.storno_err_original_missing
    ChybaStorna.NENI_PRODEJ -> Res.string.storno_err_not_sale
    ChybaStorna.PREVYSUJE_ZBYTEK -> Res.string.storno_err_over
    ChybaStorna.CASTKA_MIMO_ROZSAH -> Res.string.storno_err_amount
    ChybaStorna.DOPLNEK -> Res.string.storno_err_supplement
    ChybaStorna.SOUCET_POLOZEK -> Res.string.storno_err_sum
    ChybaStorna.NEPLATNY_VSTUP -> Res.string.storno_err_invalid_input
    ChybaStorna.NEPLATNA_DATA -> Res.string.storno_err_data
    ChybaStorna.CAS -> Res.string.storno_err_time
    ChybaStorna.ZARIZENI_CEKA -> Res.string.storno_err_device
    ChybaStorna.TREZOR -> Res.string.storno_err_keystore
    ChybaStorna.RESTART_RADY -> Res.string.storno_err_restart
    ChybaStorna.RADA_VYCERPANA -> Res.string.storno_err_exhausted
    ChybaStorna.NENAKONFIGUROVANO -> Res.string.storno_err_not_configured
    ChybaStorna.JEN_OVERENI -> Res.string.storno_err_verify_only
    ChybaStorna.PROSTREDI_NEPOVOLENO -> Res.string.error_environment_closed
    ChybaStorna.DB_NEDOSTUPNA -> Res.string.storno_err_db
    ChybaStorna.CHYBA -> Res.string.storno_err_generic
    ChybaStorna.PLNE_ULOZISTE -> Res.string.storno_err_storage_full
    ChybaStorna.PLNE_ULOZISTE_PREVOD -> Res.string.storno_err_storage_full_transfer
    ChybaStorna.CHYBA_PROGRAMU -> Res.string.storno_err_program
}

/** Potvrzovací dialog: věta s částkou a způsobem, „Nelze vzít zpět“, výchozí fokus na „Zrušit“ (vlevo). */
@Composable
private fun DialogPotvrzeni(d: DialogStorna, akce: StornoAkce) {
    val fokusZrusit = remember { FocusRequester() }
    val zpusob = stringResource(
        if (d.zpusob == ZpusobVraceni.HOTOVE) Res.string.storno_confirm_cash else Res.string.storno_confirm_transfer,
    )
    AlertDialog(
        onDismissRequest = akce.onZavriDialog,
        title = { Text(stringResource(Res.string.storno_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
                Text(
                    stringResource(Res.string.storno_confirm_text, formatKc(d.castka), zpusob),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (d.zpusob == ZpusobVraceni.PREVOD) {
                    Text(
                        stringResource(Res.string.storno_method_transfer_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = akce.onPotvrd,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.storno_confirm_yes)) }
        },
        dismissButton = {
            // fokus se žádá až uvnitř okna dialogu, kde je `FocusRequester` už připojený
            LaunchedEffect(Unit) { fokusZrusit.requestFocus() }
            TextButton(
                onClick = akce.onZavriDialog,
                modifier = Modifier
                    .focusRequester(fokusZrusit)
                    .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}
