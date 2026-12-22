@file:Suppress("MatchingDeclarationName") // soubor = tlačítko „Část hotově“ a jeho sheet

package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.komb_part_button
import cz.ok3nko.pokladna.resources.komb_part_cash
import cz.ok3nko.pokladna.resources.komb_part_empty
import cz.ok3nko.pokladna.resources.komb_part_over_limit
import cz.ok3nko.pokladna.resources.komb_part_rest
import cz.ok3nko.pokladna.resources.komb_part_show_qr
import cz.ok3nko.pokladna.resources.komb_part_show_qr_disabled
import cz.ok3nko.pokladna.resources.komb_part_too_high
import cz.ok3nko.pokladna.resources.komb_part_total
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.jetbrains.compose.resources.stringResource

/**
 * „Část hotově“ pod hlavními akcemi Prodeje a sheet s číselníkem (docs/50 kap. 3). Zadání drží sheet sám; Zpět ho
 * zahodí a košík zůstane. Při psaní se tlačítko jen zakazuje, aby se číselník nehýbal; kartě QR uvolní místo.
 */
@Composable
internal fun CastHotove(uiState: ProdejUiState, akce: ProdejQrAkce, podKosikem: Boolean) {
    // velké písmo a zkouška (akce pod sebou): tlačítko je v posuvné části pod košíkem, dole by na košík nezbylo místo
    val maloMista = LocalZkusebni.current || LocalDensity.current.fontScale > FONT_JEDNORADKOVA_LISTA
    if (podKosikem != maloMista || !uiState.qrZapnuto || uiState.kartaQrVidet) return
    var otevreno by rememberSaveable { mutableStateOf(false) }
    val lze = uiState.lzeCastHotove
    LaunchedEffect(lze) { if (!lze) otevreno = false }
    TextButton(
        onClick = { otevreno = true },
        enabled = lze,
        modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.dotykMin),
    ) {
        Text(text = stringResource(Res.string.komb_part_button), style = MaterialTheme.typography.labelLarge)
    }
    if (otevreno && lze) {
        CastHotoveSheet(
            celkem = uiState.celkem,
            onZpet = { otevreno = false },
            onQr = {
                otevreno = false
                akce.onQrSCasti(it)
            },
        )
    }
}

/** Zbytek na QR, nebo proč rozpad zatím nejde; prázdné zadání je výzva, ne chyba. */
@Composable
private fun StavRozpadu(rozpad: Rozpad) {
    val chyba = MaterialTheme.colorScheme.error
    val (text, barva) = when (rozpad) {
        is Rozpad.Platny -> {
            val zbytek = stringResource(Res.string.komb_part_rest, formatKc(rozpad.qr))
            Text(text = zbytek, style = MaterialTheme.typography.titleMedium)
            return
        }

        Rozpad.Prazdny -> Res.string.komb_part_empty to MaterialTheme.colorScheme.onSurface

        Rozpad.HotoveNeniMensi -> Res.string.komb_part_too_high to chyba

        Rozpad.QrNadLimit -> Res.string.komb_part_over_limit to chyba
    }
    Text(text = stringResource(text), style = MaterialTheme.typography.bodyMedium, color = barva)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CastHotoveSheet(celkem: Halere, onZpet: () -> Unit, onQr: (Halere) -> Unit) {
    var vstup by rememberSaveable { mutableStateOf("") }
    val rozpad = overRozpad(vstup, celkem)
    val platny = rozpad as? Rozpad.Platny
    ModalBottomSheet(
        onDismissRequest = onZpet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            val nadpis = MaterialTheme.typography.titleMedium
            Text(stringResource(Res.string.komb_part_total, formatKc(celkem)), style = nadpis)
            val zadano = Halere((vstup.toLongOrNull() ?: 0L) * HALERU_V_KC)
            Text(
                text = stringResource(Res.string.komb_part_cash, formatKc(zadano)),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
            StavRozpadu(rozpad)
            CiselnikCasti { znak ->
                vstup = if (znak == SMAZAT) {
                    vstup.dropLast(1)
                } else {
                    (vstup + znak).trimStart('0').take(MAX_CISLIC_CASTI)
                }
            }
            PrimaryActionButton(
                text = platny?.let { stringResource(Res.string.komb_part_show_qr, formatKc(it.qr)) }
                    ?: stringResource(Res.string.komb_part_show_qr_disabled),
                onClick = { platny?.let { onQr(it.hotove) } },
                enabled = platny != null,
            )
            TextButton(
                onClick = onZpet,
                modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.dotykMin),
            ) { Text(stringResource(Res.string.common_back)) }
        }
    }
}

@Composable
private fun CiselnikCasti(onZnak: (String) -> Unit) {
    val rozmery = PokladnaTheme.rozmery
    val radky = listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("00", "0", SMAZAT))
    Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2)) {
        radky.forEach { radek ->
            Row(horizontalArrangement = Arrangement.spacedBy(rozmery.mezera / 2)) {
                radek.forEach { znak ->
                    OutlinedButton(
                        onClick = { onZnak(znak) },
                        modifier = Modifier.weight(1f).heightIn(min = rozmery.tlacitkoVyska),
                    ) {
                        Text(text = znak, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

private const val SMAZAT = "⌫"
private const val MAX_CISLIC_CASTI = 7
