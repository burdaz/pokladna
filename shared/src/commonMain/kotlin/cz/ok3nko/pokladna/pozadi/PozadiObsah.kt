package cz.ok3nko.pokladna.pozadi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.bg_card_restricted
import cz.ok3nko.pokladna.resources.bg_card_text
import cz.ok3nko.pokladna.resources.bg_card_title
import cz.ok3nko.pokladna.resources.display_keep_error
import cz.ok3nko.pokladna.resources.display_keep_title
import cz.ok3nko.pokladna.resources.display_keep_warning
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import org.jetbrains.compose.resources.stringResource

/**
 * Karta o dosílání tržeb na iPhonu (docs/52 kap. 4.6, Q8 A) a přepínač „Nezhasínat displej“ (kap. 4.6a, Q22 A).
 * Ve zkoušce nic (nic se neodesílá, docs/45); na Androidu [PozadiUiState.karta] i přepínač chybí.
 */
@Composable
fun PozadiNastaveni(stav: PozadiUiState, onNezhasinani: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    if (LocalZkusebni.current) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        PozadiKarta(stav)
        if (stav.nezhasinaniDostupne) PrepinacDispleje(stav, onNezhasinani)
    }
}

/** Vysvětlení pro obsluhu; při omezeném pozadí zvýrazněné varovnými barvami a s dovětkem, co zapnout. */
@Composable
fun PozadiKarta(stav: PozadiUiState, modifier: Modifier = Modifier) {
    if (!stav.karta || LocalZkusebni.current) return
    val rozmery = PokladnaTheme.rozmery
    val schema = MaterialTheme.colorScheme
    val stavy = PokladnaTheme.stavy
    val (pozadi, text) = if (stav.omezene) {
        stavy.varovaniKontejner to stavy.naVarovaniKontejner
    } else {
        schema.surfaceVariant to schema.onSurfaceVariant
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = pozadi,
        contentColor = text,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2),
        ) {
            Text(text = stringResource(Res.string.bg_card_title), style = MaterialTheme.typography.titleMedium)
            Text(text = stringResource(Res.string.bg_card_text), style = MaterialTheme.typography.bodyMedium)
            if (stav.omezene) {
                Text(
                    text = stringResource(Res.string.bg_card_restricted),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** Přepínač s trvale viditelným varováním pod ním (bez ohledu na stav přepínače, nález N1). */
@Composable
private fun PrepinacDispleje(stav: PozadiUiState, onZmena: (Boolean) -> Unit) {
    val rozmery = PokladnaTheme.rozmery
    val schema = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = schema.surfaceVariant,
        contentColor = schema.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2),
        ) {
            val titulek = stringResource(Res.string.display_keep_title)
            // celý řádek je cíl (min. 56 dp); přepínač sám je jen vizuál bez vlastní sémantiky
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = rozmery.hlavniAkceVyska)
                    .toggleable(value = stav.nezhasinaniZapnuto, role = Role.Switch, onValueChange = onZmena),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(rozmery.mezera),
            ) {
                Text(text = titulek, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = stav.nezhasinaniZapnuto,
                    onCheckedChange = null,
                    modifier = Modifier.clearAndSetSemantics {
                    },
                )
            }
            Text(text = stringResource(Res.string.display_keep_warning), style = MaterialTheme.typography.bodyMedium)
            if (stav.chybaUlozeni) {
                Text(
                    text = stringResource(Res.string.display_keep_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.error,
                )
            }
        }
    }
}
