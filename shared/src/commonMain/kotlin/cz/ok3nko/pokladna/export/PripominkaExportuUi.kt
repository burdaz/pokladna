package cz.ok3nko.pokladna.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.certifikat.PruhKlice
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.prodej.ProdejUiState
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.export_go_eet
import cz.ok3nko.pokladna.resources.reminder_export_action
import cz.ok3nko.pokladna.resources.reminder_export_snooze
import cz.ok3nko.pokladna.resources.reminder_export_snooze_failed
import cz.ok3nko.pokladna.resources.reminder_export_text
import cz.ok3nko.pokladna.resources.reminder_export_unconfirmed
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Připomenutí se nabízí jen v ostré pokladně (ne ve zkoušce, docs/45) a tam, kde jde exportovat (ne iOS). */
internal fun pripominkaNabizena(zkusebni: Boolean, exportDostupny: Boolean): Boolean = !zkusebni && exportDostupny

/**
 * Smí se informační pruh ukázat? Ne během načítání, s neprázdným košíkem, vedle karty (připravenost, čas, převzatá
 * hotovost, výsledek prodeje) ani vedle kritického pruhu: blokace fronty, tržby přes 48 h nebo opakovaný kód 8, čas,
 * poškozená databáze, dlouhodobě nedostupný trezor, chybějící klíč (docs/40 kap. 5), certifikát končící do 7 dnů.
 * Odmítnuté tržby, odložené databáze ani certifikát končící do 30 dnů ho neskrývají: ten stav v praxi trvá.
 */
internal fun pripominkaNerusi(ui: ProdejUiState, klic: PruhKlice): Boolean {
    val p = ui.pripravenost ?: return false
    // i připomínka převzaté hotovosti (docs/50 kap. 4.2): jde o peníze zákazníka
    val karta = p.karta != null || ui.cas.karta != null || ui.pripominkaHotovosti != null
    val vysledek = ui.stavProdeje.let {
        it is StavProdeje.Selhal || it is StavProdeje.Nejasny || it is StavProdeje.Hotovo
    }
    val klicChybi = klic == PruhKlice.KLIC_CHYBI || klic == PruhKlice.BEZ_CERTIFIKATU
    val kosik = ui.kosik.isNotEmpty() || ui.celkem.hodnota > 0
    return !kosik && !karta && !vysledek && !klicChybi && p.pruhy.none(::jeKriticky)
}

private fun jeKriticky(pruh: PruhProdeje): Boolean = when (pruh) {
    is PruhProdeje.Fronta -> pruh.blokace != null || pruh.po48h > 0 || pruh.opakovana8 > 0

    // BRZY trvá až 30 dní a není naléhavé; prošlý certifikát nese pruh blokace (docs/49 kap. 2.2)
    is PruhProdeje.Certifikat -> pruh.konec.pasmo != PasmoCertifikatu.BRZY

    PruhProdeje.Aktualizace,
    is PruhProdeje.CasVarovani,
    is PruhProdeje.CasPosledniMereni,
    is PruhProdeje.CasKriticke,
    PruhProdeje.CasPotvrzen,
    -> true

    is PruhProdeje.Upozorneni -> when (val u = pruh.upozorneni) {
        is UpozorneniPriOtevreni.PoskozeniNepotvrzeno,
        UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu,
        UpozorneniPriOtevreni.DbVZalozeTelefonu,
        -> true

        is UpozorneniPriOtevreni.TrezorNedostupny -> u.dlouhodobe

        is UpozorneniPriOtevreni.OdlozeneDb,
        is UpozorneniPriOtevreni.PrerusenePokusy,
        is UpozorneniPriOtevreni.Migrace,
        is UpozorneniPriOtevreni.NedokoncenaQr,
        is UpozorneniPriOtevreni.PropadlaQrPoRestartu,
        is UpozorneniPriOtevreni.ZaplacenaQrPoObnove,
        is UpozorneniPriOtevreni.ZnackaNezapsana,
        -> false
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
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.priNavratu() }
    val pripominka by viewModel.pripominka.collectAsStateWithLifecycle()
    val p = pripominka
    if (zobrazit && p != null) {
        PripominkaExportuObsah(p, { onExport(p.rok) }, onStavEet, { viewModel.odloz(p.rok) })
    }
}

/**
 * Bezstavový pruh (neutrální, informační). Co nejnižší: nad částkou je na 360 × 800 dp jen asi 100 dp, proto jsou
 * při běžném písmu akce vedle textu; při větším písmu pod ním, aby se text nezúžil na pár znaků. Nepotvrzené tržby
 * = úplný export zatím nejde, hlavní akce vede na Stav EET.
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
        Column(modifier = Modifier.padding(horizontal = OKRAJ_VODOROVNE, vertical = OKRAJ_SVISLE)) {
            val akce: @Composable () -> Unit = {
                val povoleno = !pripominka.odklada
                Akce(stringResource(Res.string.reminder_export_snooze), povoleno, onOdlozit)
                if (nepotvrzene > 0) {
                    Akce(stringResource(Res.string.export_go_eet), povoleno, onStavEet)
                } else {
                    Akce(stringResource(Res.string.reminder_export_action), povoleno, onExport)
                }
            }
            // Chyba odložení nahrazuje text: na dalším řádku by při větším písmu skončila pod okrajem nad částkou.
            val chyba = pripominka.chybaOdlozeni
            val zprava = if (chyba) "⚠ " + stringResource(Res.string.reminder_export_snooze_failed) else "ℹ $text"
            val rez = if (chyba) FontWeight.Bold else null
            val ohlas = if (chyba) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
            if (LocalDensity.current.fontScale <= FONT_VEDLE_SEBE) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(zprava, ohlas.weight(1f), fontWeight = rez, style = MaterialTheme.typography.bodySmall)
                    akce()
                }
            } else {
                Text(zprava, ohlas, fontWeight = rez, style = MaterialTheme.typography.bodySmall)
                FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { akce() }
            }
        }
    }
}

@Composable
private fun Akce(text: String, povoleno: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = povoleno,
        modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin),
        contentPadding = PaddingValues(horizontal = OKRAJ_VODOROVNE),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall)
    }
}

private val OKRAJ_VODOROVNE = 8.dp
private val OKRAJ_SVISLE = 4.dp
private const val FONT_VEDLE_SEBE = 1.15f
