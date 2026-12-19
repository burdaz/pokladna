@file:OptIn(ExperimentalMaterial3Api::class)
@file:Suppress("MatchingDeclarationName") // komponenta menu = akce + composable

package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.export.exportDatDostupny
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.menu_closure
import cz.ok3nko.pokladna.resources.menu_export
import cz.ok3nko.pokladna.resources.menu_history
import cz.ok3nko.pokladna.resources.menu_open
import cz.ok3nko.pokladna.resources.menu_settings
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

class MenuProdejeAkce(
    val onZavrit: () -> Unit,
    val onHistorie: () -> Unit,
    val onUzaverka: () -> Unit,
    val onNastaveni: () -> Unit,
    val onExport: () -> Unit = {},
) {
    companion object {
        val Zadne = MenuProdejeAkce({}, {}, {}, {})
    }
}

/**
 * Menu Prodeje (☰, docs/40 kap. 2): bottom sheet s velkými řádky Historie, Uzávěrka, Export dat, Nastavení. V režimu
 * `JEN_OVERENI` ([jenOvereni]) se Uzávěrka ani Export dat nenabízí; Export dat také ne tam, kde chybí implementace
 * souborů ([exportDostupny], iOS). Komponenta nemá stav; otevření a zavření řídí volající (Prodej).
 */
@Composable
fun MenuProdeje(
    jenOvereni: Boolean,
    akce: MenuProdejeAkce,
    modifier: Modifier = Modifier,
    exportDostupny: Boolean = exportDatDostupny(),
) {
    ModalBottomSheet(onDismissRequest = akce.onZavrit, modifier = modifier) {
        Column(modifier = Modifier.navigationBarsPadding().padding(bottom = PokladnaTheme.rozmery.okraj)) {
            RadekMenu(stringResource(Res.string.menu_history), akce.onHistorie)
            if (!jenOvereni) RadekMenu(stringResource(Res.string.menu_closure), akce.onUzaverka)
            if (!jenOvereni && exportDostupny) RadekMenu(stringResource(Res.string.menu_export), akce.onExport)
            RadekMenu(stringResource(Res.string.menu_settings), akce.onNastaveni)
        }
    }
}

@Composable
private fun RadekMenu(text: String, onClick: () -> Unit) {
    val vyska = PokladnaTheme.rozmery.hlavniAkceVyska
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = vyska)) {
        Column(
            modifier = Modifier.padding(horizontal = PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }
}

/** Tlačítko ☰ (≥ 56 dp), které otevírá menu. */
@Composable
fun MenuTlacitko(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val popis = stringResource(Res.string.menu_open)
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .widthIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .semantics { contentDescription = popis },
    ) {
        Text(text = "☰", style = MaterialTheme.typography.headlineSmall)
    }
}
