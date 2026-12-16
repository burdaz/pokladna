@file:Suppress("MatchingDeclarationName") // soubor = karta a dialog času + třída akcí

package cz.ok3nko.pokladna.cas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.prodej.AkceNastaveniCasu
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.time_card_check
import cz.ok3nko.pokladna.resources.time_card_fix
import cz.ok3nko.pokladna.resources.time_card_sale_stopped
import cz.ok3nko.pokladna.resources.time_card_title
import cz.ok3nko.pokladna.resources.time_correct
import cz.ok3nko.pokladna.resources.time_dialog_before_last
import cz.ok3nko.pokladna.resources.time_dialog_confirm
import cz.ok3nko.pokladna.resources.time_dialog_deviation
import cz.ok3nko.pokladna.resources.time_dialog_field
import cz.ok3nko.pokladna.resources.time_dialog_general
import cz.ok3nko.pokladna.resources.time_dialog_mismatch
import cz.ok3nko.pokladna.resources.time_dialog_title
import cz.ok3nko.pokladna.resources.time_dialog_today
import cz.ok3nko.pokladna.resources.time_dialog_year
import cz.ok3nko.pokladna.resources.time_dialog_year_before
import cz.ok3nko.pokladna.resources.time_msg_busy
import cz.ok3nko.pokladna.resources.time_msg_changed
import cz.ok3nko.pokladna.resources.time_msg_db
import cz.ok3nko.pokladna.resources.time_msg_error
import cz.ok3nko.pokladna.resources.time_why_also_before_last
import cz.ok3nko.pokladna.resources.time_why_also_year_before
import cz.ok3nko.pokladna.resources.time_why_before_fs
import cz.ok3nko.pokladna.resources.time_why_before_fs_plain
import cz.ok3nko.pokladna.resources.time_why_before_last
import cz.ok3nko.pokladna.resources.time_why_before_version
import cz.ok3nko.pokladna.resources.time_why_deviation
import cz.ok3nko.pokladna.resources.time_why_deviation_plain
import cz.ok3nko.pokladna.resources.time_why_unknown
import cz.ok3nko.pokladna.resources.time_why_verify_date
import cz.ok3nko.pokladna.resources.time_why_year_before
import cz.ok3nko.pokladna.resources.time_why_year_range
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Akce karty času a potvrzovacího dialogu (volá ViewModel). */
class AkceCasu(
    val onNastavitCas: () -> Unit,
    val onHodinySpravne: () -> Unit,
    val onVstup: (String) -> Unit,
    val onPotvrdit: () -> Unit,
    val onZavrit: () -> Unit,
) {
    companion object {
        val Zadne = AkceCasu({}, {}, {}, {}, {})
    }
}

/**
 * Karta času (docs/36 kap. 2.1): stručný důvod z hodnot verdiktu, „Nastavit čas“ a (jen s tokenem) „Hodiny jsou
 * správné“. Text vede k automatickému datu a času a ke kontrole hodin, nikdy k opsání času FS.
 * [zakazProdeje] přidá větu, že Hotově a QR jsou zakázané; [uvod] je věta navíc (např. u QR); [onZpet] přidá
 * tlačítko „Zpět“ (QR obrazovka).
 */
@Composable
fun KartaCasu(
    ui: PotvrzeniCasuUi,
    nastaveni: NastaveniCasuUi,
    akce: AkceCasu,
    modifier: Modifier = Modifier,
    zakazProdeje: Boolean = true,
    uvod: String? = null,
    onZpet: (() -> Unit)? = null,
) {
    val k = ui.karta ?: return
    val vedeKPotvrzeni = k.lzePotvrdit
    val text = buildList {
        uvod?.let { add(it) }
        ui.poznamka?.let { add(stringResource(textHlasky(it))) }
        add(duvodTextu(k))
        add(stringResource(if (vedeKPotvrzeni) Res.string.time_card_check else Res.string.time_card_fix))
        if (zakazProdeje) add(stringResource(Res.string.time_card_sale_stopped))
    }.joinToString(" ")
    KartaBlokace(titulek = stringResource(Res.string.time_card_title), text = text, modifier = modifier) {
        AkceNastaveniCasu(nastaveni, akce.onNastavitCas)
        if (vedeKPotvrzeni) {
            SekundarniAkce(text = stringResource(Res.string.time_correct), onClick = akce.onHodinySpravne)
        }
        if (onZpet != null) SekundarniAkce(text = stringResource(Res.string.common_back), onClick = onZpet)
    }
}

/** Věta o důvodu z typovaných hodnot verdiktu (i pravidel, která u `ODCHYLKA_OD_FS` kryje potvrzení). */
@Composable
private fun duvodTextu(k: KartaCasuUi): String =
    (listOf(zakladDuvodu(k) ?: stringResource(Res.string.time_why_unknown)) + navicKryte(k)).joinToString(" ")

@Composable
private fun zakladDuvodu(k: KartaCasuUi): String? {
    val rok = k.rok
    val aktualniRok = k.aktualniRok
    return when (k.duvod) {
        DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS -> odchylkaText(k)

        DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM ->
            k.casPoslednihoZaznamu?.let { stringResource(Res.string.time_why_before_last, datumACas(it)) }

        // čas FS se neukazuje (nesmí se opisovat), jen odchylka
        DuvodNeverohodnehoCasu.PRED_CASEM_FS -> odchylkaFs(k)

        DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH ->
            aktualniRok?.let { stringResource(Res.string.time_why_year_range, it) }

        DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE -> stringResource(Res.string.time_why_before_version)

        DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM ->
            if (aktualniRok != null && rok != null) {
                stringResource(Res.string.time_why_year_before, aktualniRok, rok)
            } else {
                null
            }

        DuvodNeverohodnehoCasu.OVERIT_DATUM -> stringResource(Res.string.time_why_verify_date)
    }
}

/** `ODCHYLKA_OD_FS` nese i údaje pravidel 3 a 5, která potvrzení kryje (čas posledního záznamu, rok). */
@Composable
private fun navicKryte(k: KartaCasuUi): List<String> {
    if (k.duvod != DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS) return emptyList()
    val posledni = k.casPoslednihoZaznamu
    val rok = k.rok
    return buildList {
        if (DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM in k.kryje && posledni != null) {
            add(stringResource(Res.string.time_why_also_before_last, datumACas(posledni)))
        }
        if (DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM in k.kryje && rok != null) {
            add(stringResource(Res.string.time_why_also_year_before, rok))
        }
    }
}

@Composable
private fun odchylkaText(k: KartaCasuUi): String {
    val ocekavany = k.ocekavanyCas
    if (ocekavany == null || k.aktualniCas == 0L) return stringResource(Res.string.time_why_deviation_plain)
    val minut = (kotlin.math.abs(k.aktualniCas - ocekavany) / SEKUND_V_MINUTE).toInt()
    return stringResource(Res.string.time_why_deviation, minut)
}

/** Pravidlo 4: telefon je před posledním známým časem FS; ukáže se jen o kolik (čas FS se neopisuje). */
@Composable
private fun odchylkaFs(k: KartaCasuUi): String {
    val fs = k.casFs
    if (fs == null || k.aktualniCas == 0L) return stringResource(Res.string.time_why_before_fs_plain)
    val minut = (kotlin.math.abs(fs - k.aktualniCas) / SEKUND_V_MINUTE).toInt()
    return stringResource(Res.string.time_why_before_fs, minut)
}

private fun datumACas(epochS: Long): String = "${formatDatum(epochS)} ${formatCas(epochS)}"

internal fun textHlasky(h: HlaskaCasu) = when (h) {
    HlaskaCasu.OBSAZENO -> Res.string.time_msg_busy
    HlaskaCasu.STAV_ZMENEN -> Res.string.time_msg_changed
    HlaskaCasu.DB -> Res.string.time_msg_db
    HlaskaCasu.CHYBA -> Res.string.time_msg_error
}

/**
 * Potvrzení času bez PINu (docs/36 kap. 3.2): věta podle důvodu, datum telefonu, pole pro opsání. Výchozí fokus je na
 * „Zrušit“; „Potvrdit čas“ je jiné tlačítko v jiné poloze (vpravo) a aktivní jen při přesné shodě data.
 */
@Composable
fun DialogPotvrzeniCasu(d: DialogCasu, akce: AkceCasu) {
    val fokusZrusit = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = akce.onZavrit,
        title = { Text(stringResource(Res.string.time_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                Text(vetaDialogu(d), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(Res.string.time_dialog_today, d.datum),
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedTextField(
                    value = d.vstup,
                    onValueChange = akce.onVstup,
                    label = { Text(stringResource(Res.string.time_dialog_field)) },
                    singleLine = true,
                    enabled = !d.bezi,
                    isError = d.nesouhlasi,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (d.nesouhlasi) {
                    Text(
                        text = stringResource(Res.string.time_dialog_mismatch),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                d.hlaska?.let {
                    Text(
                        text = stringResource(textHlasky(it)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = akce.onPotvrdit,
                enabled = d.lzePotvrdit,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.time_dialog_confirm)) }
        },
        dismissButton = {
            // fokus se žádá až uvnitř okna dialogu, kde je `FocusRequester` už připojený
            LaunchedEffect(Unit) { fokusZrusit.requestFocus() }
            TextButton(
                onClick = akce.onZavrit,
                enabled = !d.bezi,
                modifier = Modifier
                    .focusRequester(fokusZrusit)
                    .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun vetaDialogu(d: DialogCasu): String = when (d.duvod) {
    DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS -> stringResource(Res.string.time_dialog_deviation)

    DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM ->
        d.casPoslednihoZaznamu?.let { stringResource(Res.string.time_dialog_before_last, datumACas(it)) }
            ?: stringResource(Res.string.time_dialog_general)

    DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM ->
        if (d.aktualniRok != null && d.rok != null) {
            stringResource(Res.string.time_dialog_year_before, d.aktualniRok, d.rok)
        } else {
            stringResource(Res.string.time_dialog_general)
        }

    DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH ->
        (d.rok ?: d.aktualniRok)?.let { stringResource(Res.string.time_dialog_year, it) }
            ?: stringResource(Res.string.time_dialog_general)

    DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE,
    DuvodNeverohodnehoCasu.PRED_CASEM_FS,
    DuvodNeverohodnehoCasu.OVERIT_DATUM,
    -> stringResource(Res.string.time_dialog_general)
}

private const val SEKUND_V_MINUTE = 60L
