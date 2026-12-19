@file:Suppress("MatchingDeclarationName") // obrazovka = akce + composable

package cz.ok3nko.pokladna.uzaverka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.closure_list_eet_ok
import cz.ok3nko.pokladna.resources.closure_list_eet_unrecorded
import cz.ok3nko.pokladna.resources.closure_list_empty
import cz.ok3nko.pokladna.resources.closure_list_error
import cz.ok3nko.pokladna.resources.closure_list_loading
import cz.ok3nko.pokladna.resources.closure_list_more
import cz.ok3nko.pokladna.resources.closure_list_more_error
import cz.ok3nko.pokladna.resources.closure_list_row
import cz.ok3nko.pokladna.resources.closure_list_row_empty
import cz.ok3nko.pokladna.resources.closure_sales_count
import cz.ok3nko.pokladna.resources.closure_waiting_db
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class UzaverkySeznamAkce(
    val onZpet: () -> Unit,
    val onDetail: (Long) -> Unit,
    val onDalsi: () -> Unit,
    val onZkusitZnovu: () -> Unit,
) {
    companion object {
        val Zadne = UzaverkySeznamAkce({}, {}, {}, {})
    }
}

/** Seznam uzávěrek od nejnovější (docs/40 kap. 3.5). */
@Composable
fun UzaverkySeznamObsah(uiState: UzaverkySeznamUiState, akce: UzaverkySeznamAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(MistoZkousky.UZAVERKA_SEZNAM_NADPIS.text(), akce.onZpet)
        val chyba = uiState.chyba
        when {
            uiState.nacita ->
                Text(stringResource(Res.string.closure_list_loading), style = MaterialTheme.typography.bodyLarge)

            chyba != null -> {
                val ceka = chyba == ChybaUzaverek.CEKA_NA_DB
                Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
                    Text(
                        text = stringResource(
                            if (ceka) Res.string.closure_waiting_db else Res.string.closure_list_error,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!ceka) SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
                }
            }

            uiState.radky.isEmpty() ->
                Text(stringResource(Res.string.closure_list_empty), style = MaterialTheme.typography.bodyLarge)

            else -> Radky(uiState, akce)
        }
    }
}

@Composable
private fun Radky(uiState: UzaverkySeznamUiState, akce: UzaverkySeznamAkce) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(uiState.radky, key = { it.id }) { u ->
            RadekUzaverky(u) { akce.onDetail(u.id) }
            HorizontalDivider()
        }
        if (uiState.maDalsi) {
            item(key = "dalsi") {
                // konec seznamu se dostal na obrazovku: načíst další stránku (tlačítko je záloha)
                LaunchedEffect(uiState.radky.size) { akce.onDalsi() }
                Column {
                    val nacita = uiState.nacitaDalsi
                    TextButton(
                        onClick = akce.onDalsi,
                        enabled = !nacita,
                        modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                    ) {
                        Text(
                            stringResource(
                                if (nacita) Res.string.closure_list_loading else Res.string.closure_list_more,
                            ),
                        )
                    }
                    if (uiState.chybaDalsi) {
                        Text(
                            text = stringResource(Res.string.closure_list_more_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

/** „16. 12. 2026 18:05 · 23 prodejů · 5 300 Kč“ a ikona EET (✓ / ! / ✕). */
@Composable
private fun RadekUzaverky(u: Uzaverka, onClick: () -> Unit) {
    val s = u.souhrn
    val cas = formatDatum(u.vytvoreno) + " " + formatCas(u.vytvoreno)
    val text = if (s.pocetProdeju == 0) {
        stringResource(Res.string.closure_list_row_empty, cas, formatKc(s.celkem()))
    } else {
        stringResource(
            Res.string.closure_list_row,
            cas,
            pluralStringResource(Res.plurals.closure_sales_count, s.pocetProdeju, s.pocetProdeju),
            formatKc(s.celkem()),
        )
    }
    val eet = ikonaEet(u)
    val popisEet = eet?.let {
        stringResource(
            when (it) {
                "✕" -> Res.string.closure_list_eet_unrecorded
                "!" -> MistoZkousky.UZAVERKA_SEZNAM_EET.klic(LocalZkusebni.current)
                else -> Res.string.closure_list_eet_ok
            },
        )
    }
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (eet != null && popisEet != null) {
                Text(
                    text = eet,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = when (eet) {
                        "✓" -> PokladnaTheme.stavy.ok
                        "!" -> PokladnaTheme.stavy.varovani
                        else -> MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.semantics { contentDescription = popisEet },
                )
            }
        }
    }
}

/** ✕ = je nezaevidovaná tržba, ! = něco čeká, ✓ = vše potvrzeno; bez EET tržeb žádná ikona. */
internal fun ikonaEet(u: Uzaverka): String? {
    val s = u.souhrn
    return when {
        s.eetOdmitnuto > 0 -> "✕"
        s.eetCeka > 0 -> "!"
        s.eetPotvrzeno > 0 -> "✓"
        else -> null
    }
}
