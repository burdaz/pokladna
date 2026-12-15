@file:Suppress("MatchingDeclarationName") // obrazovka = composable + pomocná třída akcí

package cz.ok3nko.pokladna.potvrzeni

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.prodej.textBlokaceSPoznamkou
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_send_now
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.confirm_eet_accepted_test
import cz.ok3nko.pokladna.resources.confirm_eet_confirmed
import cz.ok3nko.pokladna.resources.confirm_eet_loading
import cz.ok3nko.pokladna.resources.confirm_eet_not_found
import cz.ok3nko.pokladna.resources.confirm_eet_over_24h
import cz.ok3nko.pokladna.resources.confirm_eet_over_48h
import cz.ok3nko.pokladna.resources.confirm_eet_queued
import cz.ok3nko.pokladna.resources.confirm_eet_queued_next
import cz.ok3nko.pokladna.resources.confirm_eet_rejected
import cz.ok3nko.pokladna.resources.confirm_eet_rejected_deadline
import cz.ok3nko.pokladna.resources.confirm_eet_rejected_no_code
import cz.ok3nko.pokladna.resources.confirm_eet_sending
import cz.ok3nko.pokladna.resources.confirm_eet_title
import cz.ok3nko.pokladna.resources.confirm_new_sale
import cz.ok3nko.pokladna.resources.confirm_new_sale_timer
import cz.ok3nko.pokladna.resources.confirm_receipt_no
import cz.ok3nko.pokladna.resources.confirm_receipt_soon
import cz.ok3nko.pokladna.resources.confirm_rejected_no_retry
import cz.ok3nko.pokladna.resources.confirm_sold
import cz.ok3nko.pokladna.resources.confirm_warnings_unavailable
import cz.ok3nko.pokladna.resources.eet_status_title
import cz.ok3nko.pokladna.resources.warn_before_min_date
import cz.ok3nko.pokladna.resources.warn_far_year
import cz.ok3nko.pokladna.resources.warn_finished_late
import cz.ok3nko.pokladna.resources.warn_fs_ahead
import cz.ok3nko.pokladna.resources.warn_fs_date
import cz.ok3nko.pokladna.resources.warn_original_rejected
import cz.ok3nko.pokladna.resources.warn_time_deviation
import cz.ok3nko.pokladna.ui.components.CastkaText
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

class PotvrzeniAkce(
    val onNovyProdej: () -> Unit,
    val onOdeslatNyni: () -> Unit,
    val onUvolnit: (Blokace) -> Unit,
    val onStavEet: () -> Unit,
) {
    companion object {
        val Zadne = PotvrzeniAkce({}, {}, {}, {})
    }
}

private fun UrovenRadku.naStav() = when (this) {
    UrovenRadku.NEUTRALNI -> UrovenStavu.INFO
    UrovenRadku.ZELENA -> UrovenStavu.OK
    UrovenRadku.ZLUTA -> UrovenStavu.VAROVANI
    UrovenRadku.CERVENA -> UrovenStavu.CHYBA
}

/** Bezstavový obsah Potvrzení: Prodáno, doklad, řádek EET, varování, Nový prodej (docs/33 kap. 5.2). */
@Composable
fun PotvrzeniObsah(uiState: PotvrzeniUiState, akce: PotvrzeniAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(text = "✔ " + stringResource(Res.string.confirm_sold), style = MaterialTheme.typography.headlineMedium)
            uiState.celkem?.let { CastkaText(it, modifier = Modifier.fillMaxWidth()) }
            uiState.trzba?.let {
                Text(
                    text = stringResource(Res.string.confirm_receipt_no, it.poradCis, formatCas(it.datTrzby)),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            RadekEetKarta(uiState, akce)
            uiState.trzba?.varovani.orEmpty().forEach { StavovyPruh(UrovenStavu.INFO, textVarovaniProdeje(it)) }
            if (uiState.dohledana) {
                StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.confirm_warnings_unavailable))
            }
            uiState.varovaniFs.forEach { StavovyPruh(UrovenStavu.INFO, textVarovaniFs(it.kod, it.text)) }
            OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.confirm_receipt_soon))
            }
        }
        PrimaryActionButton(
            text = uiState.zbyvaS?.let { stringResource(Res.string.confirm_new_sale_timer, it) }
                ?: stringResource(Res.string.confirm_new_sale),
            onClick = akce.onNovyProdej,
        )
    }
}

@Composable
private fun RadekEetKarta(uiState: PotvrzeniUiState, akce: PotvrzeniAkce) {
    val r = uiState.eet
    val text = textRadku(r)
    KartaBlokace(titulek = stringResource(Res.string.confirm_eet_title), text = text, uroven = r.uroven.naStav()) {
        if (r is RadekEet.Odmitnuta && r.znovuNeprojde) {
            Text(stringResource(Res.string.confirm_rejected_no_retry), style = MaterialTheme.typography.bodyMedium)
        }
        if (r is RadekEet.ZablokovanoFrontou) {
            SekundarniAkce(
                text = stringResource(Res.string.common_try_again),
                onClick = { akce.onUvolnit(r.blokace) },
                enabled = r.blokace != Blokace.PROSTREDI_NEPOVOLENO && !uiState.akce.bezi,
            )
        }
        if (uiState.odeslatNyniDostupne) {
            SekundarniAkce(text = stringResource(Res.string.common_send_now), onClick = akce.onOdeslatNyni)
        }
        if (r.uroven == UrovenRadku.CERVENA || r.uroven == UrovenRadku.ZLUTA) {
            SekundarniAkce(text = stringResource(Res.string.eet_status_title), onClick = akce.onStavEet)
        }
    }
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování řádků EET na texty
private fun textRadku(r: RadekEet): String = when (r) {
    RadekEet.Nacitam -> stringResource(Res.string.confirm_eet_loading)

    is RadekEet.ZablokovanoFrontou -> textBlokaceSPoznamkou(r.blokace)

    RadekEet.Neodeslano48h -> stringResource(Res.string.confirm_eet_over_48h)

    RadekEet.Neodeslano24h -> stringResource(Res.string.confirm_eet_over_24h)

    RadekEet.OdesilaSe -> stringResource(Res.string.confirm_eet_sending)

    RadekEet.CekaBezPokusu -> stringResource(Res.string.confirm_eet_queued)

    is RadekEet.Ceka -> r.dalsiPokusPo?.let { stringResource(Res.string.confirm_eet_queued_next, formatCas(it)) }
        ?: stringResource(Res.string.confirm_eet_queued)

    is RadekEet.Potvrzena ->
        if (r.test) {
            stringResource(Res.string.confirm_eet_accepted_test)
        } else {
            stringResource(Res.string.confirm_eet_confirmed, r.pok.take(POK_ZNAKU))
        }

    is RadekEet.Odmitnuta -> {
        val zaklad = r.kod?.let { stringResource(Res.string.confirm_eet_rejected, it) }
            ?: stringResource(Res.string.confirm_eet_rejected_no_code)
        zaklad + " " + stringResource(Res.string.confirm_eet_rejected_deadline)
    }

    RadekEet.Neexistuje -> stringResource(Res.string.confirm_eet_not_found)
}

@Composable
private fun textVarovaniProdeje(v: VarovaniProdeje): String = when (v) {
    is VarovaniProdeje.OdlehlyRokVTrezoru -> stringResource(Res.string.warn_far_year, v.rok)
    VarovaniProdeje.PredMinimalnimDatem -> stringResource(Res.string.warn_before_min_date)
    is VarovaniProdeje.DokoncenoPozde -> stringResource(Res.string.warn_finished_late)
    VarovaniProdeje.PuvodniOdmitnuta -> stringResource(Res.string.warn_original_rejected)
    is VarovaniProdeje.OdchylkaCasu -> stringResource(Res.string.warn_time_deviation)
}

/** Varování FS: kód 4 = čas tržby napřed (signál hodin), jinak jen prostý text FS; kód 5 není chyba hodin (D8). */
@Composable
private fun textVarovaniFs(kod: Int, text: String): String = when (kod) {
    FS_CAS_NAPRED -> stringResource(Res.string.warn_fs_ahead)
    FS_DATUM -> stringResource(Res.string.warn_fs_date)
    else -> text.take(MAX_TEXT_FS)
}

private const val POK_ZNAKU = 4
private const val FS_CAS_NAPRED = 4
private const val FS_DATUM = 5
private const val MAX_TEXT_FS = 200
