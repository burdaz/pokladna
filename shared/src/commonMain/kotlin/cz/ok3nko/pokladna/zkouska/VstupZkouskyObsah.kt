package cz.ok3nko.pokladna.zkouska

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.oznameni.OznameniDoplnek
import cz.ok3nko.pokladna.oznameni.OznameniStav
import cz.ok3nko.pokladna.oznameni.rememberOznameni
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.notif_allow
import cz.ok3nko.pokladna.resources.restore_ask_body
import cz.ok3nko.pokladna.resources.start_loading
import cz.ok3nko.pokladna.resources.zk_cross_backup
import cz.ok3nko.pokladna.resources.zk_cross_live
import cz.ok3nko.pokladna.resources.zk_cross_title
import cz.ok3nko.pokladna.resources.zk_cross_try
import cz.ok3nko.pokladna.resources.zk_cross_try_note
import cz.ok3nko.pokladna.resources.zk_entry_agree
import cz.ok3nko.pokladna.resources.zk_entry_background
import cz.ok3nko.pokladna.resources.zk_entry_blocked_evidence
import cz.ok3nko.pokladna.resources.zk_entry_blocked_qr
import cz.ok3nko.pokladna.resources.zk_entry_blocked_qr_unknown
import cz.ok3nko.pokladna.resources.zk_entry_blocked_sale
import cz.ok3nko.pokladna.resources.zk_entry_deferred_db
import cz.ok3nko.pokladna.resources.zk_entry_err_marker
import cz.ok3nko.pokladna.resources.zk_entry_err_process
import cz.ok3nko.pokladna.resources.zk_entry_err_start
import cz.ok3nko.pokladna.resources.zk_entry_no_real_data
import cz.ok3nko.pokladna.resources.zk_entry_notif_off
import cz.ok3nko.pokladna.resources.zk_entry_notif_off_open
import cz.ok3nko.pokladna.resources.zk_entry_open_eet
import cz.ok3nko.pokladna.resources.zk_entry_open_qr
import cz.ok3nko.pokladna.resources.zk_entry_open_sale
import cz.ok3nko.pokladna.resources.zk_entry_start
import cz.ok3nko.pokladna.resources.zk_entry_start_anyway
import cz.ok3nko.pokladna.resources.zk_entry_stuck
import cz.ok3nko.pokladna.resources.zk_entry_text
import cz.ok3nko.pokladna.resources.zk_entry_title
import cz.ok3nko.pokladna.resources.zk_entry_waiting
import cz.ok3nko.pokladna.resources.zk_entry_waiting_open
import cz.ok3nko.pokladna.resources.zk_entry_while_live
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Rozcestník první obrazovky (docs/45 kap. 3.5) před odpovědností a založením ostré databáze. [onZkusit] vede na
 * vstup do zkoušky; nahrazuje otázku na zálohu z docs/43 kap. 2.2 tam, kde je zkouška dostupná.
 */
@Composable
fun RozcestnikObsah(onNaostro: () -> Unit, onZaloha: () -> Unit, onZkusit: () -> Unit, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Text(
            stringResource(Res.string.zk_cross_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        PlnaAkce(stringResource(Res.string.zk_cross_live), onNaostro)
        SekundarniAkce(stringResource(Res.string.zk_cross_backup), onZaloha)
        Text(stringResource(Res.string.restore_ask_body), style = MaterialTheme.typography.bodyMedium)
        SekundarniAkce(stringResource(Res.string.zk_cross_try), onZkusit)
        Text(stringResource(Res.string.zk_cross_try_note), style = MaterialTheme.typography.bodyMedium)
    }
}

class VstupZkouskyAkce(
    val onZpet: () -> Unit,
    val onSouhlas: (Boolean) -> Unit,
    val onSpustit: () -> Unit,
    val onStavEet: () -> Unit,
    val onQr: (String) -> Unit,
    val onProdej: () -> Unit,
) {
    companion object {
        val Zadne = VstupZkouskyAkce({}, {}, {}, {}, {}, {})
    }
}

/** Napojení vstupu do zkoušky; navigace přichází z NavHostu. */
@Composable
internal fun VstupZkouskyRoute(
    onZpet: () -> Unit,
    onStavEet: () -> Unit,
    onQr: (String) -> Unit,
    onProdej: () -> Unit,
    viewModel: VstupZkouskyViewModel = koinViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val kontext = platformniKontext()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.obnov() }
    val oznameni = rememberOznameni()
    VstupZkouskyObsah(
        ui = ui,
        akce = VstupZkouskyAkce(
            onZpet = onZpet,
            onSouhlas = viewModel::souhlas,
            onSpustit = { viewModel.spust(kontext) },
            onStavEet = onStavEet,
            onQr = onQr,
            onProdej = onProdej,
        ),
        oznameni = { VypnutaOznameni(oznameni, ui.vProcesu) },
    )
}

/**
 * Pruh v ostré části není během zkoušky vidět: bez oznámení by se obsluha o neodeslané tržbě nedozvěděla. Na iPhonu
 * ([vProcesu]) problém ukáže pruh zkoušky, oznámení chybí jen se zavřenou aplikací.
 */
@Composable
private fun VypnutaOznameni(o: OznameniStav, vProcesu: Boolean) {
    if (!o.vypnuta) return
    StavovyPruh(
        UrovenStavu.VAROVANI,
        stringResource(if (vProcesu) Res.string.zk_entry_notif_off_open else Res.string.zk_entry_notif_off),
        akce = stringResource(Res.string.notif_allow),
        onAkce = o::zmenit,
    )
    OznameniDoplnek(o)
}

@Composable
fun VstupZkouskyObsah(
    ui: VstupZkouskyUi,
    akce: VstupZkouskyAkce,
    modifier: Modifier = Modifier,
    oznameni: @Composable () -> Unit = {},
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.zk_entry_title), akce.onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(stringResource(Res.string.zk_entry_text), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(Res.string.zk_entry_no_real_data), style = MaterialTheme.typography.bodyLarge)
            when (val p = ui.posudek) {
                PosudekVstupu.Zjistuji -> Text(stringResource(Res.string.start_loading))
                is PosudekVstupu.Zakazano -> Zakaz(p.duvod, akce)
                is PosudekVstupu.Povoleno -> Spusteni(ui, p, akce, oznameni)
            }
        }
    }
}

@Composable
private fun Zakaz(duvod: ZakazVstupu, akce: VstupZkouskyAkce) {
    val text = when (duvod) {
        is ZakazVstupu.OtevrenaQr, ZakazVstupu.NedoresenaQr -> Res.string.zk_entry_blocked_qr
        ZakazVstupu.QrNezjistena -> Res.string.zk_entry_blocked_qr_unknown
        ZakazVstupu.ProdejNejasny -> Res.string.zk_entry_blocked_sale
        ZakazVstupu.EvidenceNebezi -> Res.string.zk_entry_blocked_evidence
    }
    StavovyPruh(UrovenStavu.CHYBA, stringResource(text))
    when (duvod) {
        is ZakazVstupu.OtevrenaQr ->
            PlnaAkce(stringResource(Res.string.zk_entry_open_qr), onClick = { akce.onQr(duvod.poradCis) })

        ZakazVstupu.EvidenceNebezi -> Unit

        else -> PlnaAkce(stringResource(Res.string.zk_entry_open_sale), akce.onProdej)
    }
}

@Composable
private fun Spusteni(
    ui: VstupZkouskyUi,
    p: PosudekVstupu.Povoleno,
    akce: VstupZkouskyAkce,
    oznameni: @Composable () -> Unit,
) {
    if (p.zalozena) Text(stringResource(Res.string.zk_entry_while_live), style = MaterialTheme.typography.bodyLarge)
    if (p.ceka > 0) {
        val text = if (ui.vProcesu) Res.plurals.zk_entry_waiting_open else Res.plurals.zk_entry_waiting
        StavovyPruh(UrovenStavu.INFO, pluralStringResource(text, p.ceka, p.ceka))
        if (ui.pozadiOmezene) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.zk_entry_background))
    }
    if (p.neodesila > 0) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.zk_entry_stuck, p.neodesila))
    if (p.odlozeneDb) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.zk_entry_deferred_db))
    if (p.varovat) PlnaAkce(stringResource(Res.string.zk_entry_open_eet), akce.onStavEet)
    if (p.ceka > 0 || p.varovat) oznameni()
    Souhlas(ui.souhlas, akce.onSouhlas)
    ui.chyba?.let { StavovyPruh(UrovenStavu.CHYBA, stringResource(textChyby(it))) }
    if (p.varovat) {
        SekundarniAkce(stringResource(Res.string.zk_entry_start_anyway), akce.onSpustit, enabled = ui.lzeSpustit)
    } else {
        PlnaAkce(stringResource(Res.string.zk_entry_start), akce.onSpustit, enabled = ui.lzeSpustit)
    }
}

@Composable
private fun Souhlas(ano: Boolean, onSouhlas: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable { onSouhlas(!ano) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = ano, onCheckedChange = onSouhlas)
        Text(stringResource(Res.string.zk_entry_agree), style = MaterialTheme.typography.bodyLarge)
    }
}

private fun textChyby(v: VysledekOtevreni) = when (v) {
    VysledekOtevreni.PROCES_BEZI -> Res.string.zk_entry_err_process
    VysledekOtevreni.ZNACKA_NEZAPSANA -> Res.string.zk_entry_err_marker
    VysledekOtevreni.NESPUSTENO, VysledekOtevreni.OTEVRENA -> Res.string.zk_entry_err_start
}
