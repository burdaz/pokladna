@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = třída akcí + composable a jejich bloky

package cz.ok3nko.pokladna.obnova

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.zaloha.VarovaniNahledu
import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.restore_action
import cz.ok3nko.pokladna.resources.restore_age_days
import cz.ok3nko.pokladna.resources.restore_age_hours
import cz.ok3nko.pokladna.resources.restore_age_minutes
import cz.ok3nko.pokladna.resources.restore_back
import cz.ok3nko.pokladna.resources.restore_cancel
import cz.ok3nko.pokladna.resources.restore_checking
import cz.ok3nko.pokladna.resources.restore_confirm_data
import cz.ok3nko.pokladna.resources.restore_device_hint
import cz.ok3nko.pokladna.resources.restore_done_body
import cz.ok3nko.pokladna.resources.restore_done_choose
import cz.ok3nko.pokladna.resources.restore_done_continue
import cz.ok3nko.pokladna.resources.restore_done_dropped
import cz.ok3nko.pokladna.resources.restore_done_next
import cz.ok3nko.pokladna.resources.restore_done_next_playground
import cz.ok3nko.pokladna.resources.restore_done_paid_qr
import cz.ok3nko.pokladna.resources.restore_done_title
import cz.ok3nko.pokladna.resources.restore_done_vzhled_dropped
import cz.ok3nko.pokladna.resources.restore_intro
import cz.ok3nko.pokladna.resources.restore_key_missing
import cz.ok3nko.pokladna.resources.restore_pick
import cz.ok3nko.pokladna.resources.restore_pick_again
import cz.ok3nko.pokladna.resources.restore_running
import cz.ok3nko.pokladna.resources.restore_sending_note
import cz.ok3nko.pokladna.resources.restore_time_body
import cz.ok3nko.pokladna.resources.restore_time_confirmed
import cz.ok3nko.pokladna.resources.restore_time_no
import cz.ok3nko.pokladna.resources.restore_time_reload
import cz.ok3nko.pokladna.resources.restore_time_title
import cz.ok3nko.pokladna.resources.restore_time_wrong
import cz.ok3nko.pokladna.resources.restore_time_yes
import cz.ok3nko.pokladna.resources.restore_title
import cz.ok3nko.pokladna.resources.restore_warning_iban_from
import cz.ok3nko.pokladna.resources.restore_warning_iban_removed
import cz.ok3nko.pokladna.resources.restore_warning_iban_to
import cz.ok3nko.pokladna.resources.restore_warning_iban_unread
import cz.ok3nko.pokladna.resources.restore_warning_old_phone
import cz.ok3nko.pokladna.resources.restore_warning_qr
import cz.ok3nko.pokladna.resources.restore_warning_sales_after
import cz.ok3nko.pokladna.resources.restore_warning_times
import cz.ok3nko.pokladna.resources.restore_warning_title
import cz.ok3nko.pokladna.resources.restore_warning_vault
import cz.ok3nko.pokladna.resources.restore_warning_waiting
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Akce obrazovky obnovy. */
class ObnovaAkce(
    val onVybrat: () -> Unit,
    val onZpet: () -> Unit,
    val onUdajeSpravne: (Boolean) -> Unit,
    val onCas: (Boolean) -> Unit,
    val onObnovit: () -> Unit,
    val onZrusit: () -> Unit,
    val onPokracovat: () -> Unit,
) {
    companion object {
        val Zadne = ObnovaAkce({}, {}, {}, {}, {}, {}, {})
    }
}

/** „19. 12. 2026 18:05“ (pražský čas). */
internal fun datumACas(epochS: Long): String = formatDatum(epochS) + " " + formatCas(epochS)

/** Obrazovka obnovy ze zálohy (docs/43 kap. 2.8): výběr, náhled, průběh a výsledek. */
@Composable
fun ObnovaObsah(ui: ObnovaUi, akce: ObnovaAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(modifier = modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = rozmery.okraj)) {
        // za běhu výměny se z obrazovky odejít nedá
        val zpet = if (ui.stav is StavObnovy.Obnovuje) null else akce.onZpet
        ObrazovkaHlavicka(stringResource(Res.string.restore_title), zpet)
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            when (val s = ui.stav) {
                StavObnovy.Klid -> Vyber(akce)

                is StavObnovy.Cte -> Prubeh(Res.string.restore_checking, akce.onZrusit)

                is StavObnovy.Nahled -> NahledObsah(s, ui, akce)

                StavObnovy.Obnovuje -> Prubeh(Res.string.restore_running, null)

                is StavObnovy.Hotovo -> Hotovo(s, akce)

                is StavObnovy.Chyba -> {
                    StavovyPruh(UrovenStavu.CHYBA, stringResource(textChyby(s.chyba.druh), *argumentyChyby(s.chyba)))
                    Vyber(akce, znovu = true)
                }
            }
        }
    }
}

@Composable
private fun Vyber(akce: ObnovaAkce, znovu: Boolean = false) {
    if (!znovu) {
        Text(stringResource(Res.string.restore_intro), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(Res.string.restore_key_missing), style = MaterialTheme.typography.bodyMedium)
    }
    PlnaAkce(stringResource(if (znovu) Res.string.restore_pick_again else Res.string.restore_pick), akce.onVybrat)
    SekundarniAkce(stringResource(Res.string.restore_back), akce.onZpet)
}

@Composable
private fun Prubeh(text: StringResource, onZrusit: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        CircularProgressIndicator()
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
    if (onZrusit != null) SekundarniAkce(stringResource(Res.string.restore_cancel), onZrusit)
}

@Composable
private fun NahledObsah(s: StavObnovy.Nahled, ui: ObnovaUi, akce: ObnovaAkce) {
    val n = s.nahled
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) { NahledZalohy(n) }
    }
    Zmeny(n)
    Varovani(n, ui.soucasnyIban, ui.ibanNenacten)
    if (n.casTelefonuDoUvahy) OtazkaCasu(n, s.cas, akce)
    // v playgroundu se číslo zařízení nevolí
    if (jeProdukce(n.prostredi)) {
        Text(stringResource(Res.string.restore_device_hint), style = MaterialTheme.typography.bodyMedium)
    }
    RadekZaskrtnuti(stringResource(Res.string.restore_confirm_data), ui.udajeSpravne, akce.onUdajeSpravne)
    PlnaAkce(stringResource(Res.string.restore_action), akce.onObnovit, enabled = ui.lzeObnovit)
    SekundarniAkce(stringResource(Res.string.restore_cancel), akce.onZrusit)
}

@Composable
private fun OtazkaCasu(n: NahledUi, odpoved: OdpovedCasu, akce: ObnovaAkce) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Text(
                stringResource(Res.string.restore_time_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(Res.string.restore_time_body, datumACas(n.vytvoreno), datumACas(n.casTelefonu)),
                style = MaterialTheme.typography.bodyMedium,
            )
            when (odpoved) {
                OdpovedCasu.NEZODPOVEZENO -> {
                    PlnaAkce(stringResource(Res.string.restore_time_yes), { akce.onCas(true) })
                    SekundarniAkce(stringResource(Res.string.restore_time_no), { akce.onCas(false) })
                }

                OdpovedCasu.ANO -> Text(stringResource(Res.string.restore_time_confirmed))

                OdpovedCasu.NE -> {
                    Text(stringResource(Res.string.restore_time_wrong))
                    SekundarniAkce(stringResource(Res.string.restore_time_reload), akce.onZrusit)
                }
            }
        }
    }
}

@Composable
private fun RadekZaskrtnuti(text: String, zaskrtnuto: Boolean, onZmena: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable { onZmena(!zaskrtnuto) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = zaskrtnuto, onCheckedChange = onZmena)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Varovani(n: NahledUi, soucasnyIban: String?, ibanNenacten: Boolean) {
    val rozmery = PokladnaTheme.rozmery
    Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
        Text(
            stringResource(Res.string.restore_warning_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        if (n.cekajici != null) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.restore_warning_waiting))
        }
        if (VarovaniNahledu.PRODEJE_PO_ZALOZE in n.varovani) {
            StavovyPruh(
                UrovenStavu.VAROVANI,
                stringResource(Res.string.restore_warning_sales_after, datumACas(n.vytvoreno)),
            )
        }
        if (VarovaniNahledu.STARY_TELEFON in n.varovani) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.restore_warning_old_phone))
        }
        val qr = n.qr
        if (VarovaniNahledu.QR_PROPADNE in n.varovani && qr != null) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.restore_warning_qr, qr.poradCis))
        }
        n.varovaniCasu?.let {
            StavovyPruh(
                UrovenStavu.VAROVANI,
                stringResource(Res.string.restore_warning_times, it.pocet, datumACas(it.nejpozdeji)),
            )
        }
        if (n.trezorNedostupny) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.restore_warning_vault))
        ZmenaUctu(soucasnyIban, n.prodejce?.iban)
        if (jeZtrataUctu(soucasnyIban, n.prodejce?.iban)) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.restore_warning_iban_removed))
        }
        if (ibanNenacten) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.restore_warning_iban_unread))
    }
}

/** Varování „Číslo účtu se změní z … na …“: jen jsou-li oba IBAN neprázdné a různé; IBAN po 4 znacích, tučně. */
@Composable
private fun ZmenaUctu(soucasny: String?, ze: String?) {
    if (soucasny == null || ze == null || !jeZmenaUctu(soucasny, ze)) return
    val od = stringResource(Res.string.restore_warning_iban_from)
    val na = stringResource(Res.string.restore_warning_iban_to)
    val tucne = SpanStyle(fontWeight = FontWeight.Bold)
    val text = buildAnnotatedString {
        append(od)
        withStyle(tucne) { append(ibanPoCtyrech(soucasny)) }
        append(na)
        withStyle(tucne) { append(ibanPoCtyrech(ze)) }
        append(".")
    }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            modifier = Modifier.padding(PokladnaTheme.rozmery.mezera),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun stari(sekundy: Long): String {
    val minuty = sekundy / SEKUND_V_MINUTE
    return when {
        minuty >= MINUT_VE_DNI * 2 -> stringResource(Res.string.restore_age_days, minuty / MINUT_VE_DNI)
        minuty >= MINUT_V_HODINE -> stringResource(Res.string.restore_age_hours, minuty / MINUT_V_HODINE)
        else -> stringResource(Res.string.restore_age_minutes, minuty)
    }
}

private const val SEKUND_V_MINUTE = 60L
private const val MINUT_V_HODINE = 60L
private const val MINUT_VE_DNI = 24 * 60L

@Composable
private fun Hotovo(s: StavObnovy.Hotovo, akce: ObnovaAkce) {
    val v = s.vysledek
    StavovyPruh(UrovenStavu.OK, stringResource(Res.string.restore_done_title))
    Text(
        stringResource(Res.string.restore_done_body, s.cekajici, v.prerusenychPokusu, v.propadlychQr),
        style = MaterialTheme.typography.bodyLarge,
    )
    Text(stringResource(Res.string.restore_sending_note), style = MaterialTheme.typography.bodyMedium)
    if (v.zaplaceneQr.isNotEmpty()) {
        val text = stringResource(Res.string.restore_done_paid_qr, v.zaplaceneQr.size)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
    if (v.zahozenychKlicu > 0) {
        val text = stringResource(Res.string.restore_done_dropped, v.zahozenychKlicu)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
    if (v.zahozenyVzhled > 0) {
        Text(stringResource(Res.string.restore_done_vzhled_dropped), style = MaterialTheme.typography.bodyLarge)
    }
    if (s.produkce) {
        Text(stringResource(Res.string.restore_done_next), style = MaterialTheme.typography.bodyLarge)
        PlnaAkce(stringResource(Res.string.restore_done_choose), akce.onPokracovat)
    } else {
        // playground: číslo zařízení se nevolí, tlačítko vede rovnou dál
        Text(stringResource(Res.string.restore_done_next_playground), style = MaterialTheme.typography.bodyLarge)
        PlnaAkce(stringResource(Res.string.restore_done_continue), akce.onPokracovat)
    }
}

/** Prostředí zálohy pro řádek náhledu. */
internal fun jeProdukce(p: EetEnvironment): Boolean = p == EetEnvironment.PRODUKCE
