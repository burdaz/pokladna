package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.printer_advanced
import cz.ok3nko.pokladna.resources.printer_advanced_hint
import cz.ok3nko.pokladna.resources.printer_field_block
import cz.ok3nko.pokladna.resources.printer_field_block_hint
import cz.ok3nko.pokladna.resources.printer_field_chars
import cz.ok3nko.pokladna.resources.printer_field_chars_hint
import cz.ok3nko.pokladna.resources.printer_field_delay
import cz.ok3nko.pokladna.resources.printer_field_delay_hint
import cz.ok3nko.pokladna.resources.printer_field_width
import cz.ok3nko.pokladna.resources.printer_field_width_hint
import cz.ok3nko.pokladna.resources.printer_fields_save
import cz.ok3nko.pokladna.resources.printer_mode_label
import cz.ok3nko.pokladna.resources.printer_mode_raster_option
import cz.ok3nko.pokladna.resources.printer_mode_text_option
import cz.ok3nko.pokladna.resources.printer_preset_58
import cz.ok3nko.pokladna.resources.printer_preset_80
import cz.ok3nko.pokladna.resources.printer_raster_24
import cz.ok3nko.pokladna.resources.printer_raster_8
import cz.ok3nko.pokladna.resources.printer_raster_gs
import cz.ok3nko.pokladna.resources.printer_raster_label
import cz.ok3nko.pokladna.resources.printer_raster_slow_transfer
import cz.ok3nko.pokladna.resources.printer_skip_blank
import cz.ok3nko.pokladna.resources.printer_unit_mismatch_advanced
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Sbalené „Pokročilé“; [povoleno] = neběží tisk. */
@Composable
internal fun Pokrocile(stav: PokrocileUi?, profil: ProfilTiskarny, povoleno: Boolean, akce: AkcePokrocile) {
    SekundarniAkce(
        text = stringResource(Res.string.printer_advanced) + if (stav == null) " ▾" else " ▴",
        onClick = akce.onPrepnout,
    )
    if (stav == null) return
    Text(stringResource(Res.string.printer_advanced_hint), style = MaterialTheme.typography.bodyMedium)
    Volby {
        Volba(Res.string.printer_preset_58, profil.sirkaBodu == ProfilTiskarny.SIRKA_58, povoleno) {
            akce.onSirka(false)
        }
        Volba(Res.string.printer_preset_80, profil.sirkaBodu == ProfilTiskarny.SIRKA_80, povoleno) {
            akce.onSirka(true)
        }
    }
    PoleProfilu.entries.forEach { Pole(it, stav, povoleno, akce) }
    SekundarniAkce(stringResource(Res.string.printer_fields_save), akce.onUlozitPole, enabled = povoleno)
    Text(stringResource(Res.string.printer_mode_label), style = MaterialTheme.typography.titleMedium)
    Volby {
        Volba(Res.string.printer_mode_raster_option, profil.rezim == RezimTisku.RASTR, povoleno) {
            akce.onRezim(RezimTisku.RASTR)
        }
        Volba(Res.string.printer_mode_text_option, profil.rezim == RezimTisku.TEXT_BEZ_DIAKRITIKY, povoleno) {
            akce.onRezim(RezimTisku.TEXT_BEZ_DIAKRITIKY)
        }
    }
    PrikazRastruVolby(profil, stav.pomalyPrenos, povoleno, akce)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .toggleable(
                value = profil.preskakovatPrazdne,
                enabled = povoleno,
                role = Role.Switch,
                onValueChange = akce.onPreskakovat,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        Text(
            stringResource(Res.string.printer_skip_blank),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = profil.preskakovatPrazdne, onCheckedChange = null, enabled = povoleno)
    }
    if (profil.posunEscJ == PosunEscJ.NESEDI) {
        Text(stringResource(Res.string.printer_unit_mismatch_advanced), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Volba příkazu rastru; [pomalyPrenos] = přepnutí právě zpomalilo přenos (docs/47 kap. 13.4, O4). */
@Composable
private fun PrikazRastruVolby(profil: ProfilTiskarny, pomalyPrenos: Boolean, povoleno: Boolean, akce: AkcePokrocile) {
    Text(stringResource(Res.string.printer_raster_label), style = MaterialTheme.typography.titleMedium)
    Volby {
        PrikazRastru.entries.forEach { prikaz ->
            val text = when (prikaz) {
                PrikazRastru.GS_V_0 -> Res.string.printer_raster_gs
                PrikazRastru.ESC_HVEZDICKA_24 -> Res.string.printer_raster_24
                PrikazRastru.ESC_HVEZDICKA_8 -> Res.string.printer_raster_8
            }
            Volba(text, profil.prikazRastru == prikaz, povoleno) { akce.onPrikaz(prikaz) }
        }
    }
    if (pomalyPrenos) {
        Text(
            stringResource(
                Res.string.printer_raster_slow_transfer,
                ProfilTiskarny.PAKET_HVEZDICKA,
                ProfilTiskarny.PRODLEVA_HVEZDICKA,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Volby(obsah: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) { obsah() }
}

@Composable
private fun Volba(
    text: org.jetbrains.compose.resources.StringResource,
    vybrano: Boolean,
    povoleno: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = vybrano,
        onClick = onClick,
        enabled = povoleno,
        label = { Text(stringResource(text), style = MaterialTheme.typography.labelLarge) },
        modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
    )
}

@Composable
private fun Pole(pole: PoleProfilu, stav: PokrocileUi, povoleno: Boolean, akce: AkcePokrocile) {
    val (popisek, napoveda) = when (pole) {
        PoleProfilu.SIRKA -> Res.string.printer_field_width to Res.string.printer_field_width_hint
        PoleProfilu.ZNAKU -> Res.string.printer_field_chars to Res.string.printer_field_chars_hint
        PoleProfilu.BLOK -> Res.string.printer_field_block to Res.string.printer_field_block_hint
        PoleProfilu.PRODLEVA -> Res.string.printer_field_delay to Res.string.printer_field_delay_hint
    }
    OutlinedTextField(
        value = stav.texty[pole].orEmpty(),
        onValueChange = { akce.onPole(pole, it) },
        label = { Text(stringResource(popisek)) },
        supportingText = { Text(stringResource(napoveda)) },
        isError = pole in stav.chyby,
        enabled = povoleno,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
