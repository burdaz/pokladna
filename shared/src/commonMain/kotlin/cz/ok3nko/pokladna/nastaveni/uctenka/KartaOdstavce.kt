package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.receipt_text_align_center
import cz.ok3nko.pokladna.resources.receipt_text_align_left
import cz.ok3nko.pokladna.resources.receipt_text_align_right
import cz.ok3nko.pokladna.resources.receipt_text_bold
import cz.ok3nko.pokladna.resources.receipt_text_bold_desc
import cz.ok3nko.pokladna.resources.receipt_text_card_title
import cz.ok3nko.pokladna.resources.receipt_text_delete
import cz.ok3nko.pokladna.resources.receipt_text_err_char
import cz.ok3nko.pokladna.resources.receipt_text_err_char_code
import cz.ok3nko.pokladna.resources.receipt_text_err_combining
import cz.ok3nko.pokladna.resources.receipt_text_err_long
import cz.ok3nko.pokladna.resources.receipt_text_field_counter
import cz.ok3nko.pokladna.resources.receipt_text_field_label
import cz.ok3nko.pokladna.resources.receipt_text_size_l
import cz.ok3nko.pokladna.resources.receipt_text_size_l_desc
import cz.ok3nko.pokladna.resources.receipt_text_size_label
import cz.ok3nko.pokladna.resources.receipt_text_size_m
import cz.ok3nko.pokladna.resources.receipt_text_size_m_desc
import cz.ok3nko.pokladna.resources.receipt_text_size_s
import cz.ok3nko.pokladna.resources.receipt_text_size_s_desc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val POLE_MIN_RADKU = 2
private const val POLE_MAX_RADKU = 8
private val VELIKOST_PREPINACE = 56.dp

/**
 * Karta jednoho odstavce (docs/51 kap. 8.2): víceřádkové pole, velikost S | M | L, tučné, zarovnání, Smazat a počítadlo
 * znaků. Všechny ovládací prvky mají aspoň 56 dp; stav se nikdy neukazuje jen barvou (chyba má i text).
 */
@Composable
internal fun KartaOdstavce(
    poradi: Int,
    odstavec: OdstavecEditoru,
    chyby: List<ChybaOdstavceUi>,
    znaku: Int,
    povolit: Boolean,
    ziskatFokus: Boolean,
    akce: AkceOdstavce,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    val schema = MaterialTheme.colorScheme
    val fokus = remember { FocusRequester() }
    LaunchedEffect(ziskatFokus) {
        if (ziskatFokus) {
            fokus.requestFocus()
            akce.onFokusPrevzat()
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = schema.surface,
        contentColor = schema.onSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            if (chyby.isEmpty()) 1.dp else 2.dp,
            if (chyby.isEmpty()) schema.outline else schema.error,
        ),
    ) {
        Column(
            modifier = Modifier.padding(rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.receipt_text_card_title, poradi),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { akce.onSmazat(odstavec.id) },
                    enabled = povolit,
                    modifier = Modifier.heightIn(min = rozmery.tlacitkoVyska),
                ) {
                    Text(
                        text = stringResource(Res.string.receipt_text_delete),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            PoleTextu(odstavec, chyby, znaku, povolit, fokus, akce.onText)
            VelikostATucne(odstavec, povolit, akce)
            ZarovnaniOdstavce(odstavec.zarovnani, povolit) { akce.onZarovnani(odstavec.id, it) }
        }
    }
}

@Composable
private fun PoleTextu(
    odstavec: OdstavecEditoru,
    chyby: List<ChybaOdstavceUi>,
    znaku: Int,
    povolit: Boolean,
    fokus: FocusRequester,
    onText: (Int, String) -> Unit,
) {
    OutlinedTextField(
        value = odstavec.text,
        onValueChange = { onText(odstavec.id, it) },
        label = { Text(stringResource(Res.string.receipt_text_field_label)) },
        isError = chyby.isNotEmpty(),
        enabled = povolit,
        minLines = POLE_MIN_RADKU,
        maxLines = POLE_MAX_RADKU,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        supportingText = {
            Column {
                chyby.forEach { Text(text = textChyby(it)) }
                Text(
                    text = stringResource(
                        Res.string.receipt_text_field_counter,
                        znaku,
                        UctenkaTextyUiState.MAX_ZNAKU_ODSTAVCE,
                    ),
                )
            }
        },
        modifier = Modifier.fillMaxWidth().focusRequester(fokus),
    )
}

@Composable
private fun textChyby(c: ChybaOdstavceUi): String = when (c) {
    is ChybaOdstavceUi.ZnakMimoSadu ->
        if (c.kod) {
            stringResource(Res.string.receipt_text_err_char_code, c.znak, c.pozice)
        } else {
            stringResource(Res.string.receipt_text_err_char, c.znak, c.pozice)
        }

    is ChybaOdstavceUi.KombinujiciZnak -> stringResource(Res.string.receipt_text_err_combining, c.pozice)

    ChybaOdstavceUi.Dlouhy -> stringResource(Res.string.receipt_text_err_long, UctenkaTextyUiState.MAX_ZNAKU_ODSTAVCE)
}

@Composable
private fun VelikostATucne(odstavec: OdstavecEditoru, povolit: Boolean, akce: AkceOdstavce) {
    val rozmery = PokladnaTheme.rozmery
    val popisek = stringResource(Res.string.receipt_text_size_label)
    Row(horizontalArrangement = Arrangement.spacedBy(rozmery.mezera), verticalAlignment = Alignment.CenterVertically) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.weight(1f).semantics { contentDescription = popisek },
        ) {
            val moznosti = velikosti()
            moznosti.forEachIndexed { i, (velikost, text, popis) ->
                val nazev = stringResource(text)
                val popisek2 = stringResource(popis)
                SegmentedButton(
                    selected = odstavec.velikost == velikost,
                    onClick = { akce.onVelikost(odstavec.id, velikost) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = moznosti.size),
                    enabled = povolit,
                    icon = {},
                    modifier = Modifier.heightIn(min = VELIKOST_PREPINACE).semantics { contentDescription = popisek2 },
                ) {
                    Text(text = nazev, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        PrepinacTucne(odstavec.tucne, povolit) { akce.onTucne(odstavec.id, it) }
    }
}

private fun velikosti(): List<Triple<VelikostTextu, StringResource, StringResource>> = listOf(
    Triple(VelikostTextu.S, Res.string.receipt_text_size_s, Res.string.receipt_text_size_s_desc),
    Triple(VelikostTextu.M, Res.string.receipt_text_size_m, Res.string.receipt_text_size_m_desc),
    Triple(VelikostTextu.L, Res.string.receipt_text_size_l, Res.string.receipt_text_size_l_desc),
)

/** Tučné: samostatný přepínač 56 × 56 dp (ne jen barvou: vybraný má plné pozadí a rámeček). */
@Composable
private fun PrepinacTucne(tucne: Boolean, povolit: Boolean, onZmena: (Boolean) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val popis = stringResource(Res.string.receipt_text_bold_desc)
    Surface(
        checked = tucne,
        onCheckedChange = onZmena,
        enabled = povolit,
        shape = MaterialTheme.shapes.small,
        color = if (tucne) schema.primaryContainer else schema.surface,
        contentColor = if (tucne) schema.onPrimaryContainer else schema.onSurface,
        border = BorderStroke(if (tucne) 2.dp else 1.dp, if (tucne) schema.primary else schema.outline),
        modifier = Modifier.size(VELIKOST_PREPINACE).semantics {
            contentDescription = popis
            role = Role.Switch
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(Res.string.receipt_text_bold),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ZarovnaniOdstavce(zarovnani: Zarovnani, povolit: Boolean, onZmena: (Zarovnani) -> Unit) {
    val moznosti = listOf(
        Zarovnani.VLEVO to Res.string.receipt_text_align_left,
        Zarovnani.STRED to Res.string.receipt_text_align_center,
        Zarovnani.VPRAVO to Res.string.receipt_text_align_right,
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        moznosti.forEachIndexed { i, (hodnota, text) ->
            SegmentedButton(
                selected = zarovnani == hodnota,
                onClick = { onZmena(hodnota) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = moznosti.size),
                enabled = povolit,
                icon = {},
                modifier = Modifier.heightIn(min = VELIKOST_PREPINACE),
            ) {
                Text(text = stringResource(text), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Akce karty odstavce (volá ViewModel); navigace je mimo. */
class AkceOdstavce(
    val onText: (Int, String) -> Unit,
    val onVelikost: (Int, VelikostTextu) -> Unit,
    val onTucne: (Int, Boolean) -> Unit,
    val onZarovnani: (Int, Zarovnani) -> Unit,
    val onSmazat: (Int) -> Unit,
    val onFokusPrevzat: () -> Unit,
) {
    companion object {
        val Zadne = AkceOdstavce({ _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> }, {}, {})
    }
}
