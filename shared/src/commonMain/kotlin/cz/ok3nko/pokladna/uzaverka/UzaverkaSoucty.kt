package cz.ok3nko.pokladna.uzaverka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.TrzbaKratce
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.prodej.textBlokace
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.closure_diff_ok
import cz.ok3nko.pokladna.resources.closure_diff_over
import cz.ok3nko.pokladna.resources.closure_diff_short
import cz.ok3nko.pokladna.resources.closure_eet_confirmed
import cz.ok3nko.pokladna.resources.closure_eet_unrecorded
import cz.ok3nko.pokladna.resources.closure_eet_waiting
import cz.ok3nko.pokladna.resources.closure_expired
import cz.ok3nko.pokladna.resources.closure_open_eet_status
import cz.ok3nko.pokladna.resources.closure_queue_continues
import cz.ok3nko.pokladna.resources.closure_queue_over24
import cz.ok3nko.pokladna.resources.closure_queue_over48
import cz.ok3nko.pokladna.resources.closure_queue_title
import cz.ok3nko.pokladna.resources.closure_queue_unrecorded
import cz.ok3nko.pokladna.resources.closure_queue_waiting
import cz.ok3nko.pokladna.resources.closure_returns_no_doc
import cz.ok3nko.pokladna.resources.closure_sales_count
import cz.ok3nko.pokladna.resources.closure_sales_line
import cz.ok3nko.pokladna.resources.closure_state_unrecorded
import cz.ok3nko.pokladna.resources.closure_storno_count
import cz.ok3nko.pokladna.resources.closure_storno_line
import cz.ok3nko.pokladna.resources.closure_total_line
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.textChipu
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Součty směny nebo uzávěrky (docs/40 kap. 3.2): prodeje, storna, vratky bez dokladu, celkem a propadlá čísla. */
@Composable
internal fun SouhrnBlok(s: SouhrnTrzeb, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        Text(
            text = stringResource(
                Res.string.closure_sales_line,
                pluralStringResource(Res.plurals.closure_sales_count, s.pocetProdeju, s.pocetProdeju),
                formatKc(s.prodejHotove),
                formatKc(s.prodejQr),
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(
                Res.string.closure_storno_line,
                pluralStringResource(Res.plurals.closure_storno_count, s.pocetStoren, s.pocetStoren),
                formatKc(s.stornoHotove),
                formatKc(s.stornoPrevod),
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (s.vratkyBezVazby.hodnota != 0L) {
            Text(
                text = stringResource(Res.string.closure_returns_no_doc, formatKc(s.vratkyBezVazby)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text = stringResource(
                Res.string.closure_total_line,
                formatKc(s.celkemHotove()),
                formatKc(s.celkemQr()),
                formatKc(s.celkem()),
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        PropadlaCisla(s)
    }
}

/** Propadlá čísla se ukážou i u prázdné uzávěrky (docs/40 kap. 3.7). */
@Composable
internal fun PropadlaCisla(s: SouhrnTrzeb) {
    if (s.pocetPropadlych > 0) {
        Text(
            text = pluralStringResource(Res.plurals.closure_expired, s.pocetPropadlych, s.pocetPropadlych),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** „Potvrzeno FS 21 · čeká 1 · nezaevidováno 1“: nezaevidováno > 0 červeně, čeká > 0 žlutě (+ tučně, ne jen barvou). */
@Composable
internal fun EetRadek(s: SouhrnTrzeb, modifier: Modifier = Modifier) {
    if (LocalZkusebni.current) {
        // zkouška (docs/45 kap. 3.3): nic není potvrzené ani čekající, jen „Zkušební, neodesláno: N“
        Text(
            text = MistoZkousky.UZAVERKA_EET_RADEK.text(s.nepotvrzeno()),
            style = MaterialTheme.typography.bodyLarge,
            modifier = modifier,
        )
        return
    }
    val chyba = MaterialTheme.colorScheme.error
    val varovani = PokladnaTheme.stavy.varovani
    val potvrzeno = stringResource(Res.string.closure_eet_confirmed, s.eetPotvrzeno)
    val ceka = stringResource(Res.string.closure_eet_waiting, s.eetCeka)
    val nezaev = stringResource(Res.string.closure_eet_unrecorded, s.eetOdmitnuto)
    Text(
        text = buildAnnotatedString {
            append(potvrzeno)
            append(" · ")
            val zluta = SpanStyle(color = varovani, fontWeight = FontWeight.Bold)
            withStyle(if (s.eetCeka > 0) zluta else SpanStyle()) { append(ceka) }
            append(" · ")
            val cervena = SpanStyle(color = chyba, fontWeight = FontWeight.Bold)
            withStyle(if (s.eetOdmitnuto > 0) cervena else SpanStyle()) { append(nezaev) }
        },
        style = MaterialTheme.typography.bodyLarge,
        modifier = modifier,
    )
}

/** Nepotvrzená tržba: čas, číslo, částka, stav; ťuknutí otevře detail. */
@Composable
internal fun RadekNepotvrzene(t: TrzbaKratce, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val nezaevidovano = t.stavNepotvrzene() == StavNepotvrzene.NEZAEVIDOVANO
    val stav = stringResource(
        if (nezaevidovano) {
            Res.string.closure_state_unrecorded
        } else {
            MistoZkousky.UZAVERKA_STAV_RADKU.klic(LocalZkusebni.current)
        },
    )
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = PokladnaTheme.rozmery.mezera, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${casNepotvrzene(t.datTrzby, epochSecondsNow())} ${t.poradCis}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "${formatKc(t.celkem)} · $stav",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (nezaevidovano) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            }
            Text(text = "›", style = MaterialTheme.typography.headlineSmall)
        }
    }
}

/**
 * Fronta celkem (docs/40 kap. 3.2), stav z [radkyFronty] (chip fronty): neaktivní nebo nepřepočtená fronta se
 * ukáže, nezaevidované tržby červeně, lhůty neutrálně, blokace textem + odkaz na Stav EET.
 */
@Composable
internal fun FrontaBlok(f: StavFronty, onStavEet: (() -> Unit)?, modifier: Modifier = Modifier) {
    // zkouška: fronta EET neexistuje (docs/45 kap. 3.3), „Zkušební, neodesláno“ ukazuje EetRadek
    if (LocalZkusebni.current) return
    val r = radkyFronty(f)
    if (!r.zobrazit) return
    val chyba = MaterialTheme.colorScheme.error
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.closure_queue_title), style = MaterialTheme.typography.titleSmall)
        if (r.stavOdesilani) {
            Text(
                text = textChipu(r.chip, test = false),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = if (r.chip == ChipFronty.Zjistuji) Color.Unspecified else chyba,
            )
        }
        if (r.nezaevidovano > 0) {
            Text(
                text = stringResource(Res.string.closure_queue_unrecorded, r.nezaevidovano),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = chyba,
            )
        }
        if (r.cekajici > 0) {
            Text(
                text = stringResource(Res.string.closure_queue_waiting, r.cekajici),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (r.pres24 > 0) {
            Text(stringResource(Res.string.closure_queue_over24, r.pres24), style = MaterialTheme.typography.bodyLarge)
        }
        if (r.pres48 > 0) {
            Text(stringResource(Res.string.closure_queue_over48, r.pres48), style = MaterialTheme.typography.bodyLarge)
        }
        if (r.odesilaSeDal) {
            Text(stringResource(Res.string.closure_queue_continues), style = MaterialTheme.typography.bodyMedium)
        }
        if (r.blokace != null) {
            Text(text = textBlokace(r.blokace), style = MaterialTheme.typography.bodyLarge, color = chyba)
        }
        if (onStavEet != null) SekundarniAkce(stringResource(Res.string.closure_open_eet_status), onStavEet)
    }
}

/** Rozdíl hotovosti: „Sedí“ / „Chybí 120,50 Kč“ (červeně) / „Přebývá 50 Kč“; částka včetně nenulových haléřů. */
@Composable
internal fun RozdilHotovosti(rozdil: Halere, modifier: Modifier = Modifier) {
    val chybi = stringResource(Res.string.closure_diff_short, formatKc(Halere(-rozdil.hodnota)))
    val (text, barva) = when {
        rozdil.hodnota == 0L -> stringResource(Res.string.closure_diff_ok) to PokladnaTheme.stavy.ok
        rozdil.hodnota < 0L -> chybi to MaterialTheme.colorScheme.error
        else -> stringResource(Res.string.closure_diff_over, formatKc(rozdil)) to MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = barva,
        modifier = modifier,
    )
}
