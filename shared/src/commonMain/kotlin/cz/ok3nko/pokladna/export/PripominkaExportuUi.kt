package cz.ok3nko.pokladna.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.certifikat.PruhKlice
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.prodej.ProdejUiState
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.export_go_eet
import cz.ok3nko.pokladna.resources.reminder_export_action
import cz.ok3nko.pokladna.resources.reminder_export_snooze
import cz.ok3nko.pokladna.resources.reminder_export_text
import cz.ok3nko.pokladna.resources.reminder_export_unconfirmed
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Připomenutí se nabízí jen v ostré pokladně (ne ve zkoušce, docs/45) a tam, kde jde exportovat (ne iOS). */
internal fun pripominkaNabizena(zkusebni: Boolean, exportDostupny: Boolean): Boolean = !zkusebni && exportDostupny

/**
 * Smí se informační pruh ukázat? Ne během načítání, vedle karty (připravenost, čas, výsledek prodeje) ani vedle
 * kritického pruhu: blokace a chyby fronty, čas, odložené a poškozené databáze, chybějící klíč (docs/40 kap. 5).
 */
internal fun pripominkaNerusi(ui: ProdejUiState, klic: PruhKlice): Boolean {
    val p = ui.pripravenost ?: return false
    val karta = p.karta != null || ui.cas.karta != null
    val vysledek = ui.stavProdeje.let {
        it is StavProdeje.Selhal || it is StavProdeje.Nejasny || it is StavProdeje.Hotovo
    }
    val klicChybi = klic == PruhKlice.KLIC_CHYBI || klic == PruhKlice.BEZ_CERTIFIKATU
    return !karta && !vysledek && !klicChybi && p.pruhy.none(::jeKriticky)
}

private fun jeKriticky(pruh: PruhProdeje): Boolean = when (pruh) {
    is PruhProdeje.Fronta -> pruh.blokace != null || pruh.odmitnute > 0 || pruh.po48h > 0

    is PruhProdeje.CasVarovani,
    is PruhProdeje.CasPosledniMereni,
    is PruhProdeje.CasKriticke,
    PruhProdeje.CasPotvrzen,
    -> true

    is PruhProdeje.Upozorneni -> when (pruh.upozorneni) {
        is UpozorneniPriOtevreni.OdlozeneDb,
        is UpozorneniPriOtevreni.PoskozeniNepotvrzeno,
        UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu,
        -> true

        else -> false
    }
}

/**
 * Napojení pruhu na ViewModel: po návratu na Prodej (i z Exportu) načte znovu. Skládá se vždy (stav se tak obnovuje
 * i pod kritickou kartou), zobrazuje se jen při [zobrazit].
 */
@Composable
fun PripominkaExportuPruh(
    zobrazit: Boolean,
    onExport: (rok: Int) -> Unit,
    onStavEet: () -> Unit,
    viewModel: PripominkaExportuViewModel = koinViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.obnov() }
    val pripominka by viewModel.pripominka.collectAsStateWithLifecycle()
    val p = pripominka
    if (zobrazit && p != null) {
        PripominkaExportuObsah(p, { onExport(p.rok) }, onStavEet, { viewModel.odloz(p.rok) })
    }
}

/**
 * Bezstavový pruh (neutrální, informační): text přes celou šířku a akce pod ním, aby se při velkém písmu nic
 * neořízlo. Nepotvrzené tržby = úplný export zatím nejde, hlavní akce vede na Stav EET.
 */
@Composable
fun PripominkaExportuObsah(
    pripominka: PripominkaExportu,
    onExport: () -> Unit,
    onStavEet: () -> Unit,
    onOdlozit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    val (rok, nepotvrzene) = pripominka
    val text = if (nepotvrzene > 0) {
        pluralStringResource(Res.plurals.reminder_export_unconfirmed, nepotvrzene, rok, nepotvrzene)
    } else {
        stringResource(Res.string.reminder_export_text, rok)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.small,
    ) {
        Column(
            modifier = Modifier.padding(rozmery.mezera),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2),
        ) {
            Text(text = "ℹ $text", style = MaterialTheme.typography.bodyLarge)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(rozmery.mezera, Alignment.End),
            ) {
                Akce(stringResource(Res.string.reminder_export_snooze), onOdlozit)
                if (nepotvrzene > 0) {
                    Akce(stringResource(Res.string.export_go_eet), onStavEet)
                } else {
                    Akce(stringResource(Res.string.reminder_export_action), onExport)
                }
            }
        }
    }
}

@Composable
private fun Akce(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}
