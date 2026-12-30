package cz.ok3nko.pokladna.nastaveni

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.StavTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniKarta
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.about_row_hint
import cz.ok3nko.pokladna.resources.about_title
import cz.ok3nko.pokladna.resources.cert_row_expired
import cz.ok3nko.pokladna.resources.cert_row_hint
import cz.ok3nko.pokladna.resources.cert_row_key_missing
import cz.ok3nko.pokladna.resources.cert_row_soon
import cz.ok3nko.pokladna.resources.cert_row_title
import cz.ok3nko.pokladna.resources.cert_row_valid
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.data_row_hint
import cz.ok3nko.pokladna.resources.data_row_title
import cz.ok3nko.pokladna.resources.data_row_values
import cz.ok3nko.pokladna.resources.nav_diagnostics
import cz.ok3nko.pokladna.resources.presets_row_hint
import cz.ok3nko.pokladna.resources.presets_row_title
import cz.ok3nko.pokladna.resources.printer_row_hint
import cz.ok3nko.pokladna.resources.printer_title
import cz.ok3nko.pokladna.resources.receipt_text_row_hint
import cz.ok3nko.pokladna.resources.receipt_text_row_title
import cz.ok3nko.pokladna.resources.seller_row_hint
import cz.ok3nko.pokladna.resources.seller_row_title
import cz.ok3nko.pokladna.resources.settings_return_limit_err_invalid
import cz.ok3nko.pokladna.resources.settings_return_limit_err_locked
import cz.ok3nko.pokladna.resources.settings_return_limit_err_range
import cz.ok3nko.pokladna.resources.settings_return_limit_err_save
import cz.ok3nko.pokladna.resources.settings_return_limit_hint
import cz.ok3nko.pokladna.resources.settings_return_limit_label
import cz.ok3nko.pokladna.resources.settings_return_limit_save
import cz.ok3nko.pokladna.resources.settings_return_limit_title
import cz.ok3nko.pokladna.resources.settings_title
import cz.ok3nko.pokladna.resources.zk_entry_title
import cz.ok3nko.pokladna.resources.zk_settings_hint
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.datumACas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.jetbrains.compose.resources.stringResource

/** Bezstavový obsah obrazovky Nastavení (preview, testy): Předvolby a v debugu Diagnostika. */
@Composable
fun NastaveniObsah(
    uiState: NastaveniUiState,
    onZpet: () -> Unit,
    onPredvolby: () -> Unit,
    onOtevritDiagnostiku: () -> Unit,
    modifier: Modifier = Modifier,
    onProdejce: () -> Unit = {},
    onUctenka: () -> Unit = {},
    onCertifikat: () -> Unit = {},
    onUdajePokladny: () -> Unit = {},
    onOAplikaci: () -> Unit = {},
    testSpojeni: StavTestu = StavTestu.Nespusteno,
    akceTestu: AkceTestu = AkceTestu.Zadne,
    akceLimitu: AkceLimitu = AkceLimitu.Zadne,
    oznameni: @Composable () -> Unit = {},
    /** Karta o dosílání tržeb a přepínač displeje (jen iPhone, docs/52 kap. 4.6); na Androidu prázdné. */
    pozadi: @Composable () -> Unit = {},
    /** Zkušební režim (docs/45 kap. 3.5); `null` = nenabízí se. */
    onZkouska: (() -> Unit)? = null,
    /** Nastavení › Tiskárna (i ve zkoušce); `null` = platforma netiskne. */
    onTiskarna: (() -> Unit)? = null,
) {
    val rozmery = PokladnaTheme.rozmery
    val zkusebni = LocalZkusebni.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(titulek = stringResource(Res.string.settings_title), onZpet = onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            RadekNastaveni(
                titulek = stringResource(Res.string.presets_row_title),
                popis = stringResource(Res.string.presets_row_hint),
                onClick = onPredvolby,
            )
            if (!zkusebni) RadkyPokladny(uiState, onProdejce, onUctenka, onUdajePokladny, onCertifikat)
            RadekTiskarny(onTiskarna)
            oznameni()
            pozadi()
            LimitVratky(uiState, akceLimitu)
            // test spojení ověřovacím módem (U10b): PG i PRODUKCE (tam do fáze 5 „zavřeno“)
            if (!zkusebni) TestSpojeniKarta(testSpojeni, akceTestu)
            onZkouska?.let {
                RadekNastaveni(
                    titulek = stringResource(Res.string.zk_entry_title),
                    popis = stringResource(Res.string.zk_settings_hint),
                    onClick = it,
                )
            }
            RadekNastaveni(
                titulek = stringResource(Res.string.about_title),
                popis = stringResource(Res.string.about_row_hint),
                onClick = onOAplikaci,
            )
        }
        // hlavní akce dole v zóně palce
        if (uiState.diagnostikaDostupna) {
            PrimaryActionButton(
                text = stringResource(Res.string.nav_diagnostics),
                onClick = onOtevritDiagnostiku,
            )
        }
    }
}

@Composable
private fun RadekTiskarny(onClick: (() -> Unit)?) {
    if (onClick == null) return
    RadekNastaveni(
        titulek = stringResource(Res.string.printer_title),
        popis = stringResource(Res.string.printer_row_hint),
        onClick = onClick,
    )
}

/**
 * Údaje prodejce, pokladny a certifikát. Ve zkoušce (docs/45 kap. 3.3) nejsou: pokladna je ukázková a prodejce na
 * zkušebním výtisku je vždy „UKÁZKA“.
 */
@Composable
private fun RadkyPokladny(
    uiState: NastaveniUiState,
    onProdejce: () -> Unit,
    onUctenka: () -> Unit,
    onUdajePokladny: () -> Unit,
    onCertifikat: () -> Unit,
) {
    RadekNastaveni(
        titulek = stringResource(Res.string.seller_row_title),
        popis = stringResource(Res.string.seller_row_hint),
        onClick = onProdejce,
    )
    RadekNastaveni(
        titulek = stringResource(Res.string.receipt_text_row_title),
        popis = stringResource(Res.string.receipt_text_row_hint),
        onClick = onUctenka,
    )
    RadekNastaveni(
        titulek = stringResource(Res.string.data_row_title),
        popis = uiState.prehled.udaje?.let {
            stringResource(Res.string.data_row_values, it.eicPopl, it.idJednotky, it.idPokl)
        } ?: stringResource(Res.string.data_row_hint),
        onClick = onUdajePokladny,
    )
    RadekCertifikatu(uiState.prehled, onCertifikat)
}

/** Řádek Certifikát; blížící se konec nebo prošlý certifikát mění text a barvu (docs/49 kap. 2.2). */
@Composable
private fun RadekCertifikatu(p: PrehledNastaveni, onClick: () -> Unit) {
    val konec = p.certifikatDo
    val pasmo = p.certifikatPasmo.takeIf { !p.klicChybi && konec != null }
    val popis = when {
        // záznam certifikátu bez klíče (po obnově): platnost by tvrdila, že je vše v pořádku
        p.klicChybi -> stringResource(Res.string.cert_row_key_missing)

        konec == null -> stringResource(Res.string.cert_row_hint)

        pasmo == PasmoCertifikatu.NEPOUZITELNY -> stringResource(Res.string.cert_row_expired)

        pasmo == PasmoCertifikatu.VELMI_BRZY -> stringResource(Res.string.cert_row_soon, datumACas(konec))

        pasmo == PasmoCertifikatu.BRZY -> stringResource(Res.string.cert_row_soon, formatDatum(konec))

        else -> stringResource(Res.string.cert_row_valid, formatDatum(konec))
    }
    RadekNastaveni(
        titulek = stringResource(Res.string.cert_row_title),
        popis = popis,
        onClick = onClick,
        uroven = when {
            p.klicChybi -> UrovenStavu.CHYBA
            pasmo == null -> null
            pasmo == PasmoCertifikatu.BRZY -> UrovenStavu.VAROVANI
            else -> UrovenStavu.CHYBA
        },
    )
}

/** Akce řádku limitu vratky; text v poli i ukládání řeší ViewModel. */
class AkceLimitu(
    val onZacit: () -> Unit,
    val onZmenaTextu: (String) -> Unit,
    val onUlozit: () -> Unit,
    val onZrusit: () -> Unit,
) {
    companion object {
        val Zadne = AkceLimitu({}, {}, {}, {})
    }
}

/** Řádek „Limit vratky bez dokladu“: hodnota a vysvětlení; po ťuknutí pole v celých Kč s Uložit a Zrušit. */
@Composable
private fun LimitVratky(uiState: NastaveniUiState, akce: AkceLimitu) {
    val rozmery = PokladnaTheme.rozmery
    val editace = uiState.editaceLimitu
    val titulek = stringResource(Res.string.settings_return_limit_title)
    val vysvetleni = stringResource(Res.string.settings_return_limit_hint)
    if (editace == null) {
        RadekNastaveni(
            titulek = titulek,
            popis = formatKc(uiState.limitVratky) + "\n" + vysvetleni,
            onClick = akce.onZacit,
        )
        return
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(text = titulek, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = editace.text,
                onValueChange = akce.onZmenaTextu,
                label = { Text(stringResource(Res.string.settings_return_limit_label)) },
                isError = editace.chyba != null,
                supportingText = {
                    Text(editace.chyba?.let { stringResource(textChyby(it)) } ?: vysvetleni)
                },
                singleLine = true,
                enabled = !editace.uklada,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryActionButton(
                text = stringResource(Res.string.settings_return_limit_save),
                onClick = akce.onUlozit,
                enabled = !editace.uklada,
            )
            TextButton(
                onClick = akce.onZrusit,
                enabled = !editace.uklada,
                modifier = Modifier.fillMaxWidth().heightIn(min = rozmery.hlavniAkceVyska),
            ) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    }
}

private fun textChyby(c: ChybaLimitu) = when (c) {
    ChybaLimitu.NEPLATNE -> Res.string.settings_return_limit_err_invalid
    ChybaLimitu.MIMO_ROZSAH -> Res.string.settings_return_limit_err_range
    ChybaLimitu.ULOZENI -> Res.string.settings_return_limit_err_save
    ChybaLimitu.NELZE_MENIT -> Res.string.settings_return_limit_err_locked
}

/** Řádek nastavení: titulek, popis a šipka; celý řádek je cíl (≥ 64 dp). */
@Composable
internal fun RadekNastaveni(titulek: String, popis: String, onClick: () -> Unit, uroven: UrovenStavu? = null) {
    val rozmery = PokladnaTheme.rozmery
    val schema = MaterialTheme.colorScheme
    val stavy = PokladnaTheme.stavy
    val (pozadi, text) = when (uroven) {
        UrovenStavu.VAROVANI -> stavy.varovaniKontejner to stavy.naVarovaniKontejner
        UrovenStavu.CHYBA -> schema.errorContainer to schema.onErrorContainer
        else -> schema.surfaceVariant to schema.onSurfaceVariant
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = rozmery.hlavniAkceVyska),
        color = pozadi,
        contentColor = text,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(rozmery.okraj),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titulek, style = MaterialTheme.typography.titleMedium)
                Text(text = popis, style = MaterialTheme.typography.bodyMedium)
            }
            Text(text = "›", style = MaterialTheme.typography.headlineSmall)
        }
    }
}
