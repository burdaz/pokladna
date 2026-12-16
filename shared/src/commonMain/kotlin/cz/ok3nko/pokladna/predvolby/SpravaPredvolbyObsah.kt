@file:Suppress("MatchingDeclarationName") // obrazovka = pomocné composable + třída akcí

package cz.ok3nko.pokladna.predvolby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.presets_add
import cz.ok3nko.pokladna.resources.presets_archive
import cz.ok3nko.pokladna.resources.presets_archive_text
import cz.ok3nko.pokladna.resources.presets_archive_title
import cz.ok3nko.pokladna.resources.presets_archived_hint
import cz.ok3nko.pokladna.resources.presets_archived_toggle
import cz.ok3nko.pokladna.resources.presets_edit
import cz.ok3nko.pokladna.resources.presets_editor_add_title
import cz.ok3nko.pokladna.resources.presets_editor_edit_title
import cz.ok3nko.pokladna.resources.presets_empty_text
import cz.ok3nko.pokladna.resources.presets_empty_title
import cz.ok3nko.pokladna.resources.presets_error_db
import cz.ok3nko.pokladna.resources.presets_error_generic
import cz.ok3nko.pokladna.resources.presets_error_missing
import cz.ok3nko.pokladna.resources.presets_error_name
import cz.ok3nko.pokladna.resources.presets_error_price
import cz.ok3nko.pokladna.resources.presets_error_title
import cz.ok3nko.pokladna.resources.presets_error_too_many
import cz.ok3nko.pokladna.resources.presets_error_verify_only
import cz.ok3nko.pokladna.resources.presets_field_name
import cz.ok3nko.pokladna.resources.presets_field_price
import cz.ok3nko.pokladna.resources.presets_field_price_suffix
import cz.ok3nko.pokladna.resources.presets_loading
import cz.ok3nko.pokladna.resources.presets_move_down
import cz.ok3nko.pokladna.resources.presets_move_up
import cz.ok3nko.pokladna.resources.presets_price_locked
import cz.ok3nko.pokladna.resources.presets_restore
import cz.ok3nko.pokladna.resources.presets_save
import cz.ok3nko.pokladna.resources.presets_title
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Akce obrazovky Předvolby (volá ViewModel; Zpět přichází z NavHostu). */
class SpravaPredvolbyAkce(
    val onZpet: () -> Unit,
    val onNacti: () -> Unit,
    val onPridat: () -> Unit,
    val onUpravit: (PredvolbaRadek) -> Unit,
    val onNahoru: (PredvolbaRadek) -> Unit,
    val onDolu: (PredvolbaRadek) -> Unit,
    val onArchivovat: (PredvolbaRadek) -> Unit,
    val onObnovit: (PredvolbaRadek) -> Unit,
    val onPrepnoutArchivovane: () -> Unit,
    val onNazev: (String) -> Unit,
    val onCena: (String) -> Unit,
    val onUlozit: () -> Unit,
    val onZavritEditor: () -> Unit,
    val onPotvrditArchivaci: () -> Unit,
    val onZrusitArchivaci: () -> Unit,
) {
    companion object {
        val Zadne = SpravaPredvolbyAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Bezstavový obsah obrazovky Předvolby (preview, testy). Hlavní akce „Přidat“ je dole v zóně palce. */
@Composable
fun SpravaPredvolbyObsah(uiState: SpravaPredvolbyUiState, akce: SpravaPredvolbyAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(titulek = stringResource(Res.string.presets_title), onZpet = akce.onZpet)
        // LazyColumn: seznam může mít stovky předvoleb (limit jádra 200), kreslí se jen viditelné řádky
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            when (uiState.nacteni) {
                NacteniPredvoleb.NACITA -> item(key = "nacita") {
                    Text(
                        text = stringResource(Res.string.presets_loading),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                NacteniPredvoleb.CHYBA -> item(key = "chyba") {
                    KartaBlokace(
                        titulek = stringResource(Res.string.presets_error_title),
                        text = uiState.chyba?.let { textChyby(it) } ?: stringResource(Res.string.presets_error_generic),
                    ) { SekundarniAkce(stringResource(Res.string.common_try_again), akce.onNacti) }
                }

                NacteniPredvoleb.HOTOVO -> seznam(uiState, akce)
            }
        }
        if (uiState.nacteni == NacteniPredvoleb.HOTOVO) {
            PrimaryActionButton(
                text = stringResource(Res.string.presets_add),
                onClick = akce.onPridat,
                enabled = !uiState.bezi,
            )
        }
    }
    uiState.editor?.let { Editor(it, uiState.bezi, akce) }
    uiState.kArchivaci?.let { ArchivaceDialog(it, uiState.bezi, akce) }
}

private fun LazyListScope.seznam(uiState: SpravaPredvolbyUiState, akce: SpravaPredvolbyAkce) {
    uiState.chyba?.let { chyba ->
        item(key = "pruh") {
            StavovyPruh(
                uroven = UrovenStavu.CHYBA,
                text = textChyby(chyba),
                akce = stringResource(Res.string.common_try_again),
                onAkce = akce.onNacti,
            )
        }
    }
    if (uiState.aktivni.isEmpty()) {
        item(key = "prazdno") {
            KartaBlokace(
                titulek = stringResource(Res.string.presets_empty_title),
                text = stringResource(Res.string.presets_empty_text),
                uroven = UrovenStavu.INFO,
            )
        }
    }
    itemsIndexed(uiState.aktivni, key = { _, r -> "a${r.id}" }) { i, r ->
        RadekAktivni(
            r = r,
            prvni = i == 0,
            posledni = i == uiState.aktivni.lastIndex,
            povoleno = !uiState.bezi,
            akce = akce,
        )
    }
    if (uiState.archivovane.isNotEmpty()) {
        item(key = "prepinac") {
            TextButton(
                onClick = akce.onPrepnoutArchivovane,
                modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) {
                val sipka = if (uiState.archivovaneRozbaleno) "▲" else "▼"
                Text(
                    text = "$sipka ${stringResource(Res.string.presets_archived_toggle, uiState.archivovane.size)}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        if (uiState.archivovaneRozbaleno) {
            item(key = "napoveda") {
                Text(
                    text = stringResource(Res.string.presets_archived_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(uiState.archivovane, key = { "x${it.id}" }) { r -> RadekArchivovany(r, !uiState.bezi, akce) }
        }
    }
}

@Composable
private fun RadekAktivni(
    r: PredvolbaRadek,
    prvni: Boolean,
    posledni: Boolean,
    povoleno: Boolean,
    akce: SpravaPredvolbyAkce,
) {
    val rozmery = PokladnaTheme.rozmery
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(start = rozmery.mezera, top = rozmery.mezera / 2)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = r.nazev, style = MaterialTheme.typography.titleMedium)
                    Text(text = formatKc(r.cena), style = MaterialTheme.typography.titleLarge)
                }
                val nahoru = stringResource(Res.string.presets_move_up, r.nazev)
                val dolu = stringResource(Res.string.presets_move_down, r.nazev)
                TlacitkoPosunu("▲", nahoru, !prvni && povoleno) { akce.onNahoru(r) }
                TlacitkoPosunu("▼", dolu, !posledni && povoleno) { akce.onDolu(r) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(rozmery.mezera / 2)) {
                OutlinedButton(
                    onClick = { akce.onUpravit(r) },
                    enabled = povoleno,
                    modifier = Modifier.heightIn(min = rozmery.tlacitkoVyska),
                ) { Text(text = stringResource(Res.string.presets_edit), style = MaterialTheme.typography.labelLarge) }
                TextButton(
                    onClick = { akce.onArchivovat(r) },
                    enabled = povoleno,
                    modifier = Modifier.heightIn(min = rozmery.tlacitkoVyska),
                ) {
                    Text(text = stringResource(Res.string.presets_archive), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Posun o jedno místo: cíl 64 dp (ovládání jednou rukou); stav se neříká jen barvou, šipka je text. */
@Composable
private fun TlacitkoPosunu(znak: String, popis: String, povoleno: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = povoleno,
        modifier = Modifier.size(PokladnaTheme.rozmery.hlavniAkceVyska).semantics { contentDescription = popis },
    ) {
        Text(text = znak, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun RadekArchivovany(r: PredvolbaRadek, povoleno: Boolean, akce: SpravaPredvolbyAkce) {
    val rozmery = PokladnaTheme.rozmery
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, tonalElevation = 1.dp) {
        Row(
            modifier = Modifier.padding(start = rozmery.mezera),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = r.nazev, style = MaterialTheme.typography.titleMedium)
                Text(text = formatKc(r.cena), style = MaterialTheme.typography.bodyLarge)
            }
            OutlinedButton(
                onClick = { akce.onObnovit(r) },
                enabled = povoleno,
                modifier = Modifier.padding(rozmery.mezera / 2).heightIn(min = rozmery.tlacitkoVyska),
            ) { Text(text = stringResource(Res.string.presets_restore), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(e: EditorPredvolby, bezi: Boolean, akce: SpravaPredvolbyAkce) {
    val rozmery = PokladnaTheme.rozmery
    ModalBottomSheet(onDismissRequest = akce.onZavritEditor) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(
                text = stringResource(
                    if (e.id == null) Res.string.presets_editor_add_title else Res.string.presets_editor_edit_title,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = e.nazev,
                onValueChange = akce.onNazev,
                label = { Text(stringResource(Res.string.presets_field_name)) },
                isError = e.chybaNazvu,
                supportingText = if (e.chybaNazvu) {
                    { Text(stringResource(Res.string.presets_error_name)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val zamcena = e.cenaZamcena
            OutlinedTextField(
                value = if (zamcena) formatKc(e.puvodniCena ?: Halere(0)) else e.cenaKc,
                onValueChange = akce.onCena,
                readOnly = zamcena,
                label = { Text(stringResource(Res.string.presets_field_price)) },
                suffix = if (zamcena) null else ({ Text(stringResource(Res.string.presets_field_price_suffix)) }),
                isError = e.chybaCeny,
                supportingText = when {
                    e.chybaCeny -> ({ Text(stringResource(Res.string.presets_error_price)) })
                    zamcena -> ({ Text(stringResource(Res.string.presets_price_locked)) })
                    else -> null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            e.chyba?.let {
                StavovyPruh(uroven = UrovenStavu.CHYBA, text = textChyby(it))
            }
            PrimaryActionButton(
                text = stringResource(Res.string.presets_save),
                onClick = akce.onUlozit,
                enabled = !bezi,
            )
            SekundarniAkce(stringResource(Res.string.common_cancel), akce.onZavritEditor)
        }
    }
}

@Composable
private fun ArchivaceDialog(r: PredvolbaRadek, bezi: Boolean, akce: SpravaPredvolbyAkce) {
    AlertDialog(
        onDismissRequest = akce.onZrusitArchivaci,
        title = { Text(stringResource(Res.string.presets_archive_title)) },
        text = { Text(stringResource(Res.string.presets_archive_text, r.nazev)) },
        confirmButton = {
            TextButton(
                onClick = akce.onPotvrditArchivaci,
                enabled = !bezi,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.presets_archive), style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            TextButton(
                onClick = akce.onZrusitArchivaci,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel), style = MaterialTheme.typography.labelLarge) }
        },
    )
}

@Composable
private fun textChyby(c: ChybaPredvoleb): String = stringResource(
    when (c) {
        ChybaPredvoleb.DB_NEDOSTUPNA -> Res.string.presets_error_db
        ChybaPredvoleb.CHYBA -> Res.string.presets_error_generic
        ChybaPredvoleb.PRILIS_MNOHO -> Res.string.presets_error_too_many
        ChybaPredvoleb.NEEXISTUJE -> Res.string.presets_error_missing
        ChybaPredvoleb.JEN_OVERENI -> Res.string.presets_error_verify_only
    },
)
