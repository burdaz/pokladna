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
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.DialogPotvrzeniCasu
import cz.ok3nko.pokladna.cas.KartaCasu
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.jadro.BarvaChipu
import cz.ok3nko.pokladna.jadro.cekajiciPres24h
import cz.ok3nko.pokladna.prodej.AkceNastaveniCasu
import cz.ok3nko.pokladna.prodej.textBlokaceSPoznamkou
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.chip_unknown
import cz.ok3nko.pokladna.resources.common_send_now
import cz.ok3nko.pokladna.resources.eet_action_backoff
import cz.ok3nko.pokladna.resources.eet_action_blocked
import cz.ok3nko.pokladna.resources.eet_action_cannot_release
import cz.ok3nko.pokladna.resources.eet_action_done
import cz.ok3nko.pokladna.resources.eet_action_error
import cz.ok3nko.pokladna.resources.eet_action_inactive
import cz.ok3nko.pokladna.resources.eet_action_limit
import cz.ok3nko.pokladna.resources.eet_action_locked
import cz.ok3nko.pokladna.resources.eet_action_nothing
import cz.ok3nko.pokladna.resources.eet_action_rejected
import cz.ok3nko.pokladna.resources.eet_action_released
import cz.ok3nko.pokladna.resources.eet_block_title
import cz.ok3nko.pokladna.resources.eet_counts
import cz.ok3nko.pokladna.resources.eet_last_accepted
import cz.ok3nko.pokladna.resources.eet_last_accepted_none
import cz.ok3nko.pokladna.resources.eet_open_rejected
import cz.ok3nko.pokladna.resources.eet_status_title
import cz.ok3nko.pokladna.resources.eet_time_deviation
import cz.ok3nko.pokladna.resources.eet_time_unverified
import cz.ok3nko.pokladna.resources.zk_eet_explain_live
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
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.stringResource

class StavEetAkce(
    val onZpet: () -> Unit,
    val onOdeslatNyni: () -> Unit,
    val onZkusitZnovu: (Blokace) -> Unit,
    val onImportovatCertifikat: () -> Unit,
    val onNastavitCas: () -> Unit,
    /** Karta času s „Hodiny jsou správné“ a potvrzovací dialog bez PINu. */
    val cas: AkceCasu = AkceCasu.Zadne,
    /** Odmítnuté tržby → Historie s filtrem Odmítnuto (docs/36 kap. 2.3, REQ 7). */
    val onOdmitnute: () -> Unit = {},
) {
    companion object {
        val Zadne = StavEetAkce({}, {}, {}, {}, {})
    }
}

/** Minimální Stav EET (docs/33 kap. 5.4): věta, počty, hodiny, blokace s akcemi, Odeslat nyní. */
@Composable
fun StavEetObsah(
    uiState: StavEetUiState,
    akce: StavEetAkce,
    modifier: Modifier = Modifier,
    oznameni: @Composable () -> Unit = {},
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.eet_status_title), akce.onZpet)
        if (LocalZkusebni.current) {
            VysvetleniZkousky()
            return@Column
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            val f = uiState.fronta
            if (f == null) {
                StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.chip_unknown))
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
                    text = stringResource(
                        Res.string.eet_counts,
                        f.cekajici,
                        f.odmitnute,
                        f.cekajiciPres24h(),
                        f.vBudoucnosti,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (f.odmitnute > 0) {
                    SekundarniAkce(stringResource(Res.string.eet_open_rejected, f.odmitnute), akce.onOdmitnute)
                }
                Text(
                    text = f.posledniPrijeti?.let { stringResource(Res.string.eet_last_accepted, formatCas(it)) }
                        ?: stringResource(Res.string.eet_last_accepted_none),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            KartaCasu(uiState.potvrzeniCasu, uiState.nastaveniCasu, akce.cas, zakazProdeje = false)
            CasKarta(uiState, akce)
            uiState.blokace.forEach { b -> BlokaceKarta(b, akce) }
            uiState.akce.vysledek?.let {
                Text(text = stringResource(textVysledku(it)), style = MaterialTheme.typography.bodyMedium)
            }
            oznameni()
        }
        if (uiState.odeslatNyni) {
            PrimaryActionButton(stringResource(Res.string.common_send_now), akce.onOdeslatNyni)
        }
    }
    uiState.potvrzeniCasu.dialog?.let { DialogPotvrzeniCasu(it, akce.cas) }
}

@Composable
private fun CasKarta(uiState: StavEetUiState, akce: StavEetAkce) {
    val c = uiState.cas ?: return
    val text = if (c.pasmo == PasmoCasu.NEOVERENO) {
        stringResource(Res.string.eet_time_unverified)
    } else {
        stringResource(Res.string.eet_time_deviation, (c.odchylkaS ?: 0L).let { if (it < 0) -it else it })
    }
    Text(text = text, style = MaterialTheme.typography.bodyLarge)
    // odchylka z varování a kritického pásma se řeší nastavením času telefonu
    // (s kartou času je tlačítko „Nastavit čas“ už v ní)
    if ((c.pasmo == PasmoCasu.VAROVANI || c.pasmo == PasmoCasu.KRITICKE) && !uiState.potvrzeniCasu.blokuje) {
        AkceNastaveniCasu(uiState.nastaveniCasu, akce.onNastavitCas)
    }
}

@Composable
private fun BlokaceKarta(b: RadekBlokace, akce: StavEetAkce) {
    KartaBlokace(
        titulek = stringResource(Res.string.eet_block_title),
        text = textBlokaceSPoznamkou(b.blokace, b.podpisAutomatPo),
    ) {
        AkceBlokaceSada(b.blokace, akce.onImportovatCertifikat, akce.onZkusitZnovu)
    }
}

private fun textVysledku(v: VysledekAkce) = when (v) {
    VysledekAkce.HOTOVO -> Res.string.eet_action_done
    VysledekAkce.BACKOFF -> Res.string.eet_action_backoff
    VysledekAkce.KONEC_PO_ODMITNUTI -> Res.string.eet_action_rejected
    VysledekAkce.LIMIT -> Res.string.eet_action_limit
    VysledekAkce.BLOKOVANO -> Res.string.eet_action_blocked
    VysledekAkce.NEAKTIVNI -> Res.string.eet_action_inactive
    VysledekAkce.CEKA_NA_ODEMCENI -> Res.string.eet_action_locked
    VysledekAkce.CHYBA -> Res.string.eet_action_error
    VysledekAkce.ZASAH_OK -> Res.string.eet_action_released
    VysledekAkce.NELZE_UVOLNIT -> Res.string.eet_action_cannot_release
    VysledekAkce.NENI_CO -> Res.string.eet_action_nothing
}

/**
 * Stav EET ve zkoušce (docs/45 kap. 3.3): jen vysvětlení, co by znamenaly stavy v ostrém provozu. Žádné počty fronty,
 * ukázkové kódy ani falešné stavy (nic se neodesílá, takže není co sledovat).
 */
@Composable
private fun VysvetleniZkousky() {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        StavovyPruh(UrovenStavu.INFO, MistoZkousky.CHIP_FRONTY.text())
        Text(MistoZkousky.STAV_EET_ODSTAVEC.text(), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(Res.string.zk_eet_explain_live), style = MaterialTheme.typography.bodyLarge)
    }
}
