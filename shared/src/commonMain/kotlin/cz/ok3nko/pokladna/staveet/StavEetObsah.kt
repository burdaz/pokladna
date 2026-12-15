@file:Suppress("MatchingDeclarationName") // obrazovka = composable + pomocná třída akcí

package cz.ok3nko.pokladna.staveet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.jadro.BarvaChipu
import cz.ok3nko.pokladna.prodej.textBlokaceSPoznamkou
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.cert_import_action
import cz.ok3nko.pokladna.resources.chip_checking
import cz.ok3nko.pokladna.resources.common_send_now
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.eet_action_blocked
import cz.ok3nko.pokladna.resources.eet_action_cannot_release
import cz.ok3nko.pokladna.resources.eet_action_error
import cz.ok3nko.pokladna.resources.eet_action_inactive
import cz.ok3nko.pokladna.resources.eet_action_locked
import cz.ok3nko.pokladna.resources.eet_action_nothing
import cz.ok3nko.pokladna.resources.eet_action_released
import cz.ok3nko.pokladna.resources.eet_action_sent
import cz.ok3nko.pokladna.resources.eet_auto_retry
import cz.ok3nko.pokladna.resources.eet_block_title
import cz.ok3nko.pokladna.resources.eet_counts
import cz.ok3nko.pokladna.resources.eet_last_accepted
import cz.ok3nko.pokladna.resources.eet_last_accepted_none
import cz.ok3nko.pokladna.resources.eet_status_title
import cz.ok3nko.pokladna.resources.eet_time_deviation
import cz.ok3nko.pokladna.resources.eet_time_unverified
import cz.ok3nko.pokladna.resources.eet_update_app
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.components.textChipu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

class StavEetAkce(
    val onZpet: () -> Unit,
    val onOdeslatNyni: () -> Unit,
    val onZkusitZnovu: (Blokace) -> Unit,
    val onImportovatCertifikat: () -> Unit,
) {
    companion object {
        val Zadne = StavEetAkce({}, {}, {}, {})
    }
}

/** Minimální Stav EET (docs/33 kap. 5.4): věta, počty, hodiny, blokace s akcemi, Odeslat nyní. */
@Composable
fun StavEetObsah(uiState: StavEetUiState, akce: StavEetAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.eet_status_title), akce.onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            val f = uiState.fronta
            if (f == null) {
                StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.chip_checking))
            } else {
                StavovyPruh(
                    when (uiState.chip.barva) {
                        BarvaChipu.NEUTRALNI -> UrovenStavu.INFO
                        BarvaChipu.ZELENA -> UrovenStavu.OK
                        BarvaChipu.ZLUTA -> UrovenStavu.VAROVANI
                        BarvaChipu.CERVENA -> UrovenStavu.CHYBA
                    },
                    textChipu(uiState.chip, uiState.test),
                )
                Text(
                    text = stringResource(Res.string.eet_counts, f.cekajici, f.odmitnute, f.po24h, f.vBudoucnosti),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = f.posledniPrijeti?.let { stringResource(Res.string.eet_last_accepted, formatCas(it)) }
                        ?: stringResource(Res.string.eet_last_accepted_none),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            CasKarta(uiState)
            uiState.blokace.forEach { b -> BlokaceKarta(b, akce) }
            uiState.akce.vysledek?.let {
                Text(text = stringResource(textVysledku(it)), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (uiState.odeslatNyni) {
            PrimaryActionButton(stringResource(Res.string.common_send_now), akce.onOdeslatNyni)
        }
    }
}

@Composable
private fun CasKarta(uiState: StavEetUiState) {
    val c = uiState.cas ?: return
    val text = if (c.pasmo == PasmoCasu.NEOVERENO) {
        stringResource(Res.string.eet_time_unverified)
    } else {
        stringResource(Res.string.eet_time_deviation, (c.odchylkaS ?: 0L).let { if (it < 0) -it else it })
    }
    Text(text = text, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun BlokaceKarta(b: RadekBlokace, akce: StavEetAkce) {
    KartaBlokace(
        titulek = stringResource(Res.string.eet_block_title),
        text = textBlokaceSPoznamkou(b.blokace) +
            (b.podpisAutomatPo?.let { " " + stringResource(Res.string.eet_auto_retry, formatCas(it)) } ?: ""),
    ) {
        b.akce.forEach { a ->
            when (a) {
                AkceBlokace.IMPORTOVAT_CERTIFIKAT ->
                    SekundarniAkce(stringResource(Res.string.cert_import_action), akce.onImportovatCertifikat)

                AkceBlokace.ZKUSIT_ZNOVU ->
                    SekundarniAkce(stringResource(Res.string.common_try_again), { akce.onZkusitZnovu(b.blokace) })

                AkceBlokace.AKTUALIZOVAT_APLIKACI ->
                    Text(stringResource(Res.string.eet_update_app), style = MaterialTheme.typography.bodyMedium)

                AkceBlokace.SDILET_LOG -> SdiletLogTlacitko()
            }
        }
    }
}

private fun textVysledku(v: VysledekAkce) = when (v) {
    VysledekAkce.ODESLANO -> Res.string.eet_action_sent
    VysledekAkce.BLOKOVANO -> Res.string.eet_action_blocked
    VysledekAkce.NEAKTIVNI -> Res.string.eet_action_inactive
    VysledekAkce.CEKA_NA_ODEMCENI -> Res.string.eet_action_locked
    VysledekAkce.CHYBA -> Res.string.eet_action_error
    VysledekAkce.ZASAH_OK -> Res.string.eet_action_released
    VysledekAkce.NELZE_UVOLNIT -> Res.string.eet_action_cannot_release
    VysledekAkce.NENI_CO -> Res.string.eet_action_nothing
}
