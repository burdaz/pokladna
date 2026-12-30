@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = composable + třída akcí

package cz.ok3nko.pokladna.vratka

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
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.error_environment_closed
import cz.ok3nko.pokladna.resources.storno_confirm_cash
import cz.ok3nko.pokladna.resources.storno_confirm_transfer
import cz.ok3nko.pokladna.resources.storno_method_cash
import cz.ok3nko.pokladna.resources.storno_method_title
import cz.ok3nko.pokladna.resources.storno_method_transfer
import cz.ok3nko.pokladna.resources.storno_method_transfer_hint
import cz.ok3nko.pokladna.resources.vratka_action
import cz.ok3nko.pokladna.resources.vratka_amount_label
import cz.ok3nko.pokladna.resources.vratka_confirm_add_number
import cz.ok3nko.pokladna.resources.vratka_confirm_add_number_action
import cz.ok3nko.pokladna.resources.vratka_confirm_method
import cz.ok3nko.pokladna.resources.vratka_confirm_number
import cz.ok3nko.pokladna.resources.vratka_confirm_over_text
import cz.ok3nko.pokladna.resources.vratka_confirm_over_title
import cz.ok3nko.pokladna.resources.vratka_confirm_text
import cz.ok3nko.pokladna.resources.vratka_confirm_title
import cz.ok3nko.pokladna.resources.vratka_confirm_yes
import cz.ok3nko.pokladna.resources.vratka_err_amount
import cz.ok3nko.pokladna.resources.vratka_err_busy
import cz.ok3nko.pokladna.resources.vratka_err_data
import cz.ok3nko.pokladna.resources.vratka_err_db
import cz.ok3nko.pokladna.resources.vratka_err_device
import cz.ok3nko.pokladna.resources.vratka_err_exhausted
import cz.ok3nko.pokladna.resources.vratka_err_generic
import cz.ok3nko.pokladna.resources.vratka_err_keystore
import cz.ok3nko.pokladna.resources.vratka_err_not_configured
import cz.ok3nko.pokladna.resources.vratka_err_program
import cz.ok3nko.pokladna.resources.vratka_err_restart
import cz.ok3nko.pokladna.resources.vratka_err_storage_full
import cz.ok3nko.pokladna.resources.vratka_err_storage_full_transfer
import cz.ok3nko.pokladna.resources.vratka_err_time
import cz.ok3nko.pokladna.resources.vratka_err_verify_only
import cz.ok3nko.pokladna.resources.vratka_in_register_action
import cz.ok3nko.pokladna.resources.vratka_in_register_open_sale
import cz.ok3nko.pokladna.resources.vratka_in_register_text
import cz.ok3nko.pokladna.resources.vratka_in_register_title
import cz.ok3nko.pokladna.resources.vratka_input_cash_cents
import cz.ok3nko.pokladna.resources.vratka_input_invalid
import cz.ok3nko.pokladna.resources.vratka_input_zero
import cz.ok3nko.pokladna.resources.vratka_irreversible
import cz.ok3nko.pokladna.resources.vratka_number_hint_other_device
import cz.ok3nko.pokladna.resources.vratka_number_hint_unavailable
import cz.ok3nko.pokladna.resources.vratka_number_invalid
import cz.ok3nko.pokladna.resources.vratka_number_label
import cz.ok3nko.pokladna.resources.vratka_number_rejected
import cz.ok3nko.pokladna.resources.vratka_own_number_action
import cz.ok3nko.pokladna.resources.vratka_own_number_text
import cz.ok3nko.pokladna.resources.vratka_own_number_title
import cz.ok3nko.pokladna.resources.vratka_reason_other_device
import cz.ok3nko.pokladna.resources.vratka_reason_title
import cz.ok3nko.pokladna.resources.vratka_reason_unavailable
import cz.ok3nko.pokladna.resources.vratka_responsibility
import cz.ok3nko.pokladna.resources.vratka_saved_open
import cz.ok3nko.pokladna.resources.vratka_saved_text
import cz.ok3nko.pokladna.resources.vratka_saved_title
import cz.ok3nko.pokladna.resources.vratka_time_note
import cz.ok3nko.pokladna.resources.vratka_title
import cz.ok3nko.pokladna.resources.vratka_unclear_action
import cz.ok3nko.pokladna.resources.vratka_unclear_text
import cz.ok3nko.pokladna.resources.vratka_unclear_title
import cz.ok3nko.pokladna.resources.vratka_use_storno
import cz.ok3nko.pokladna.storno.ChybaStorna
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

class VratkaAkce(
    val onZpet: () -> Unit,
    val onVstup: (String) -> Unit,
    val onZpusob: (ZpusobVraceni) -> Unit,
    val onDuvod: (DuvodBezVazby) -> Unit,
    val onCislo: (String) -> Unit,
    val onVratit: () -> Unit,
    val onZavriDialog: () -> Unit,
    val onDoplnitCislo: () -> Unit,
    val onPotvrd: () -> Unit,
    val onOverZnovu: () -> Unit,
    val onZavriHlasku: () -> Unit,
    val onBezCisla: () -> Unit,
    val onOtevriUlozene: () -> Unit,
    /** Pole čísla dostalo fokus po „Doplnit číslo dokladu“ (zruší jednorázový příznak). */
    val onFokusVyrizen: () -> Unit,
    /** Návrat do Historie (výsledek `PRODEJ_V_POKLADNE`: storno vede přes Historii). */
    val onHistorie: () -> Unit,
    /** Detail tržby prodeje (výsledek `PRODEJ_V_POKLADNE` s tržbou). */
    val onDetailProdeje: (Long) -> Unit,
    val cas: AkceCasu = AkceCasu.Zadne,
) {
    companion object {
        val Zadne = VratkaAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Bezstavový obsah „Vratka bez prodeje“ (docs/36 kap. 4.2 bod 7, 6.4): odpovědnost, částka, způsob, důvod, volitelné
 * číslo původního dokladu, hlášky a dole „Vrátit X Kč“. Nad měkkým limitem jiný potvrzovací dialog.
 */
@Composable
fun VratkaObsah(stav: VratkaUiState, akce: VratkaAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(
            titulek = stringResource(Res.string.vratka_title),
            // během ukládání se z obrazovky neodchází (výsledek by se ztratil z dohledu)
            onZpet = if (stav.ukladam) null else akce.onZpet,
        )
        if (stav.ulozeno != null) {
            KartaBlokace(
                titulek = stringResource(Res.string.vratka_saved_title),
                text = stringResource(Res.string.vratka_saved_text),
                uroven = UrovenStavu.OK,
            ) { PrimaryActionButton(stringResource(Res.string.vratka_saved_open), akce.onOtevriUlozene) }
        } else {
            Formular(stav, akce)
        }
    }
    stav.dialog?.let { DialogPotvrzeni(it, stav, akce) }
    stav.cas.dialog?.let { DialogPotvrzeniCasu(it, akce.cas) }
}

@Composable
private fun ColumnScope.Formular(stav: VratkaUiState, akce: VratkaAkce) {
    val rozmery = PokladnaTheme.rozmery
    val zakazano = stav.ukladam || stav.nejasny
    val posun = rememberScrollState()
    val fokusCisla = remember { FocusRequester() }
    // výsledek (karta, pruh) je nahoře a formulář se k němu odroluje: dole pod polem čísla by zůstal mimo obrazovku
    LaunchedEffect(stav.nejasny, stav.chyba, stav.vyjimka) { if (stav.maVysledek) posun.animateScrollTo(0) }
    // „Doplnit číslo dokladu“: fokus do pole čísla (jednorázový příznak)
    LaunchedEffect(stav.fokusCisla) {
        if (stav.fokusCisla) {
            fokusCisla.requestFocus()
            akce.onFokusVyrizen()
        }
    }
    Column(
        modifier = Modifier.weight(1f).verticalScroll(posun),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Hlasky(stav, akce)
        Text(stringResource(Res.string.vratka_use_storno), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(Res.string.vratka_responsibility),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(stringResource(Res.string.vratka_irreversible), style = MaterialTheme.typography.bodyLarge)
        PoleCastky(stav, akce, !zakazano)
        VolbaZpusobu(stav, akce, !zakazano)
        VolbaDuvodu(stav, akce, !zakazano)
        PoleCisla(stav, akce, !zakazano, fokusCisla)
    }
    PrimaryActionButton(
        // bez platné částky jen „Vrátit“ (ne „Vrátit 0 Kč“)
        text = stav.castka?.let { stringResource(Res.string.vratka_action, formatKc(it)) }
            ?: stringResource(Res.string.vratka_confirm_yes),
        onClick = akce.onVratit,
        enabled = stav.lzeVratit,
    )
    SekundarniAkce(stringResource(Res.string.common_cancel), akce.onZpet, enabled = !stav.ukladam)
}

@Composable
private fun PoleCastky(stav: VratkaUiState, akce: VratkaAkce, povoleno: Boolean) {
    val chyba = stav.chybaCastky
    OutlinedTextField(
        value = stav.vstup,
        onValueChange = akce.onVstup,
        label = { Text(stringResource(Res.string.vratka_amount_label)) },
        isError = chyba != null,
        supportingText = chyba?.let { { Text(stringResource(textCastky(it))) } },
        singleLine = true,
        enabled = povoleno,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun textCastky(c: ChybaCastky) = when (c) {
    ChybaCastky.NULA -> Res.string.vratka_input_zero
    ChybaCastky.NEPLATNA -> Res.string.vratka_input_invalid
    ChybaCastky.HALERE_HOTOVE -> Res.string.vratka_input_cash_cents
}

@Composable
private fun VolbaZpusobu(stav: VratkaUiState, akce: VratkaAkce, povoleno: Boolean) {
    Text(stringResource(Res.string.storno_method_title), style = MaterialTheme.typography.titleMedium)
    Column(modifier = Modifier.selectableGroup()) {
        Moznost(
            text = stringResource(Res.string.storno_method_cash),
            vybrano = stav.zpusob == ZpusobVraceni.HOTOVE,
            povoleno = povoleno,
            onClick = { akce.onZpusob(ZpusobVraceni.HOTOVE) },
        )
        Moznost(
            text = stringResource(Res.string.storno_method_transfer),
            vybrano = stav.zpusob == ZpusobVraceni.PREVOD,
            povoleno = povoleno,
            onClick = { akce.onZpusob(ZpusobVraceni.PREVOD) },
        )
    }
    if (stav.zpusob == ZpusobVraceni.PREVOD) {
        Text(stringResource(Res.string.storno_method_transfer_hint), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun VolbaDuvodu(stav: VratkaUiState, akce: VratkaAkce, povoleno: Boolean) {
    Text(stringResource(Res.string.vratka_reason_title), style = MaterialTheme.typography.titleMedium)
    Column(modifier = Modifier.selectableGroup()) {
        Moznost(
            text = stringResource(Res.string.vratka_reason_other_device),
            vybrano = stav.duvod == DuvodBezVazby.JINE_ZARIZENI,
            povoleno = povoleno,
            onClick = { akce.onDuvod(DuvodBezVazby.JINE_ZARIZENI) },
        )
        Moznost(
            text = stringResource(Res.string.vratka_reason_unavailable),
            vybrano = stav.duvod == DuvodBezVazby.PRODEJ_NEDOSTUPNY,
            povoleno = povoleno,
            onClick = { akce.onDuvod(DuvodBezVazby.PRODEJ_NEDOSTUPNY) },
        )
    }
}

@Composable
private fun PoleCisla(stav: VratkaUiState, akce: VratkaAkce, povoleno: Boolean, fokus: FocusRequester) {
    val napoveda = if (stav.duvod == DuvodBezVazby.PRODEJ_NEDOSTUPNY) {
        Res.string.vratka_number_hint_unavailable
    } else {
        Res.string.vratka_number_hint_other_device
    }
    val odmitnuto = stav.vyjimka == VyjimkaVratky.CISLO_ODMITNUTO
    OutlinedTextField(
        value = stav.cislo,
        onValueChange = akce.onCislo,
        label = { Text(stringResource(Res.string.vratka_number_label)) },
        isError = stav.chybaCisla,
        supportingText = {
            Text(
                stringResource(
                    when {
                        odmitnuto -> Res.string.vratka_number_rejected
                        stav.chybaCisla -> Res.string.vratka_number_invalid
                        else -> napoveda
                    },
                ),
            )
        },
        singleLine = true,
        enabled = povoleno,
        modifier = Modifier.fillMaxWidth().focusRequester(fokus),
    )
}

@Composable
private fun Moznost(text: String, vybrano: Boolean, povoleno: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .selectable(selected = vybrano, enabled = povoleno, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        RadioButton(selected = vybrano, onClick = null, enabled = povoleno)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Hlasky(stav: VratkaUiState, akce: VratkaAkce) {
    if (stav.nejasny) {
        KartaBlokace(
            titulek = stringResource(Res.string.vratka_unclear_title),
            text = stringResource(Res.string.vratka_unclear_text),
        ) { PrimaryActionButton(stringResource(Res.string.vratka_unclear_action), akce.onOverZnovu) }
    }
    when (stav.vyjimka) {
        VyjimkaVratky.PRODEJ_V_POKLADNE -> KartaBlokace(
            titulek = stringResource(Res.string.vratka_in_register_title),
            text = stringResource(Res.string.vratka_in_register_text),
        ) {
            val prodej = stav.prodejKDetailu
            if (prodej != null) {
                PlnaAkce(stringResource(Res.string.vratka_in_register_open_sale), { akce.onDetailProdeje(prodej) })
            } else {
                PlnaAkce(stringResource(Res.string.vratka_in_register_action), akce.onHistorie)
            }
        }

        VyjimkaVratky.CISLO_TETO_POKLADNY -> KartaBlokace(
            titulek = stringResource(Res.string.vratka_own_number_title),
            text = stringResource(Res.string.vratka_own_number_text),
        ) {
            PlnaAkce(stringResource(Res.string.vratka_in_register_action), akce.onHistorie)
            PlnaAkce(stringResource(Res.string.vratka_own_number_action), akce.onBezCisla)
        }

        // chyba je i v poli čísla, ale to je ve formuláři pod fold: pruh nahoře
        VyjimkaVratky.CISLO_ODMITNUTO ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.vratka_number_rejected))

        null -> Unit
    }
    val chyba = stav.chyba ?: return
    // `NeverohodnyCas`: karta času z U2b (údaje, „Nastavit čas“, „Hodiny jsou správné“)
    if (chyba == ChybaStorna.CAS && stav.cas.karta != null) {
        KartaCasu(
            ui = stav.cas,
            nastaveni = stav.nastaveniCasu,
            akce = akce.cas,
            zakazProdeje = false,
            uvod = stringResource(Res.string.vratka_time_note),
            onZpet = akce.onZavriHlasku,
        )
        return
    }
    KartaBlokace(titulek = stringResource(Res.string.vratka_title), text = stringResource(textChybyVratky(chyba))) {
        SekundarniAkce(stringResource(Res.string.common_understood), akce.onZavriHlasku)
        if (chyba == ChybaStorna.DB_NEDOSTUPNA || chyba == ChybaStorna.CHYBA || chyba == ChybaStorna.CHYBA_PROGRAMU) {
            SdiletLogTlacitko()
        }
    }
}

/**
 * Texty chyb vratky (neutrální, ne „storno“). `else` = chyba programu a výsledky, které `vratkaBezVazby` nevrací
 * (storno s vazbou, doplněk, součet položek; viz `naChybuVratky`).
 */
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování enumu na texty
internal fun textChybyVratky(c: ChybaStorna) = when (c) {
    ChybaStorna.OBSAZENO -> Res.string.vratka_err_busy
    ChybaStorna.CASTKA_MIMO_ROZSAH -> Res.string.vratka_err_amount
    ChybaStorna.NEPLATNA_DATA -> Res.string.vratka_err_data
    ChybaStorna.CAS -> Res.string.vratka_err_time
    ChybaStorna.ZARIZENI_CEKA -> Res.string.vratka_err_device
    ChybaStorna.TREZOR -> Res.string.vratka_err_keystore
    ChybaStorna.RESTART_RADY -> Res.string.vratka_err_restart
    ChybaStorna.RADA_VYCERPANA -> Res.string.vratka_err_exhausted
    ChybaStorna.NENAKONFIGUROVANO -> Res.string.vratka_err_not_configured
    ChybaStorna.JEN_OVERENI -> Res.string.vratka_err_verify_only
    ChybaStorna.PROSTREDI_NEPOVOLENO -> Res.string.error_environment_closed
    ChybaStorna.DB_NEDOSTUPNA -> Res.string.vratka_err_db
    ChybaStorna.CHYBA -> Res.string.vratka_err_generic
    ChybaStorna.PLNE_ULOZISTE -> Res.string.vratka_err_storage_full
    ChybaStorna.PLNE_ULOZISTE_PREVOD -> Res.string.vratka_err_storage_full_transfer
    else -> Res.string.vratka_err_program
}

/**
 * Potvrzovací dialog bez PINu. Pod limitem „Vrátit X Kč (způsob)?“; nad limitem „Opravdu vrátit X Kč bez prodeje?“
 * s připomenutím skutečně vrácených peněz a nabídkou doplnit číslo dokladu. Výchozí fokus na „Zrušit“ (vlevo).
 */
@Composable
@Suppress("LongMethod") // jeden dialog se dvěma variantami textu (pod limitem / nad limitem)
private fun DialogPotvrzeni(d: DialogVratky, stav: VratkaUiState, akce: VratkaAkce) {
    val fokusZrusit = remember { FocusRequester() }
    val zpusob = stringResource(
        if (d.zpusob == ZpusobVraceni.HOTOVE) Res.string.storno_confirm_cash else Res.string.storno_confirm_transfer,
    )
    val castka = formatKc(d.castka)
    AlertDialog(
        onDismissRequest = akce.onZavriDialog,
        title = {
            Text(
                if (d.nadLimit) {
                    stringResource(Res.string.vratka_confirm_over_title, castka)
                } else {
                    stringResource(Res.string.vratka_confirm_title)
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
            ) {
                if (d.nadLimit) {
                    Text(
                        stringResource(Res.string.vratka_confirm_over_text, formatKc(stav.limit)),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(stringResource(Res.string.vratka_responsibility), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(Res.string.vratka_confirm_method, zpusob),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (d.cislo == null) {
                        Text(
                            stringResource(Res.string.vratka_confirm_add_number),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        Text(
                            stringResource(Res.string.vratka_confirm_number, d.cislo),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                } else {
                    Text(
                        stringResource(Res.string.vratka_confirm_text, castka, zpusob),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (d.zpusob == ZpusobVraceni.PREVOD) {
                    Text(
                        stringResource(Res.string.storno_method_transfer_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                TextButton(
                    onClick = akce.onPotvrd,
                    modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                ) { Text(stringResource(Res.string.vratka_confirm_yes)) }
                if (d.nadLimit && d.cislo == null) {
                    TextButton(
                        onClick = akce.onDoplnitCislo,
                        modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                    ) { Text(stringResource(Res.string.vratka_confirm_add_number_action)) }
                }
            }
        },
        dismissButton = {
            // fokus se žádá až uvnitř okna dialogu, kde je `FocusRequester` už připojený
            LaunchedEffect(Unit) { fokusZrusit.requestFocus() }
            TextButton(
                onClick = akce.onZavriDialog,
                modifier = Modifier.focusRequester(fokusZrusit).heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}
