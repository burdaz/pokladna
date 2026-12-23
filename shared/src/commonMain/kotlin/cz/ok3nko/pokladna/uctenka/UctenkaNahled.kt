package cz.ok3nko.pokladna.uctenka

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.uctenka.MeridloTextu
import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.printing.tucny

/**
 * Řádky náhledu: stejné pořadí a obsah jako PDF (docs/34 kap. 8). Řádky `Uctenka.radky` projdou stejným
 * rozvržením jako PDF, jen bez zalamování (šířku řeší Compose), takže náhled nikdy nemá jiné texty než PDF.
 */
internal fun radkyNahledu(u: Uctenka): List<RadekVystupu> =
    Rozvrzeni.rozvrhni(u, SIRKA_BEZ_ZALOMENI, MeridloTextu { text, _ -> text.length.toFloat() })

private const val SIRKA_BEZ_ZALOMENI = 1.0e6f

/**
 * Náhled účtenky vykreslený přímo v Compose na „papíře“ (bílá a černá bez ohledu na světlý či tmavý režim).
 * Zalamování textu dělá Compose podle šířky displeje.
 */
@Composable
fun UctenkaNahled(uctenka: Uctenka, modifier: Modifier = Modifier) {
    val radky = remember(uctenka) { radkyNahledu(uctenka) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = PAPIR,
        contentColor = INKOUST,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            radky.forEach { RadekNahledu(it) }
        }
    }
}

private val PAPIR = Color.White
private val INKOUST = Color.Black

@Composable
private fun styl(s: StylRadku): TextStyle {
    // poměr S : M : L jako na výtisku (7,5 : 9 : 12 b)
    val zaklad = when (s) {
        StylRadku.MALY, StylRadku.MALY_TUCNY -> MaterialTheme.typography.bodyMedium
        StylRadku.NORMAL, StylRadku.TUCNY -> MaterialTheme.typography.bodyLarge
        StylRadku.VELKY, StylRadku.NADPIS -> MaterialTheme.typography.titleLarge
    }
    return if (s.tucny) zaklad.copy(fontWeight = FontWeight.Bold) else zaklad
}

/**
 * Levá a pravá část na jednom řádku; nevejdou-li se vedle sebe (úzký displej, velké písmo), jde pravá pod levou a je
 * zarovnaná vpravo. Žádná část se nedělí, dokud se vejde na řádek celá (číslo dokladu se nerozlomí uprostřed).
 */
@Composable
private fun DvojiceRadek(vlevo: @Composable () -> Unit, vpravo: @Composable () -> Unit) {
    Layout(content = {
        vlevo()
        vpravo()
    }, modifier = Modifier.fillMaxWidth()) { mereni, omezeni ->
        val sirka = omezeni.maxWidth
        val mezera = MEZERA_DVOJICE.roundToPx()
        val l = mereni[0].measure(Constraints(maxWidth = sirka))
        val p = mereni[1].measure(Constraints(maxWidth = sirka))
        if (l.width + mezera + p.width <= sirka) {
            layout(sirka, maxOf(l.height, p.height)) {
                l.place(0, 0)
                p.place(sirka - p.width, 0)
            }
        } else {
            layout(sirka, l.height + p.height) {
                l.place(0, 0)
                p.place(sirka - p.width, l.height)
            }
        }
    }
}

private val MEZERA_DVOJICE = 8.dp

@Composable
private fun RadekNahledu(r: RadekVystupu) {
    when (r) {
        is RadekVystupu.Text -> Text(
            text = r.text,
            style = styl(r.styl),
            color = INKOUST,
            textAlign = when (r.zarovnani) {
                Zarovnani.VLEVO -> TextAlign.Start
                Zarovnani.STRED -> TextAlign.Center
                Zarovnani.VPRAVO -> TextAlign.End
            },
            modifier = Modifier.fillMaxWidth(),
        )

        is RadekVystupu.Dvojice -> DvojiceRadek(
            vlevo = { Text(text = r.vlevo, style = styl(r.styl), color = INKOUST) },
            vpravo = { Text(text = r.vpravo, style = styl(r.styl), color = INKOUST, textAlign = TextAlign.End) },
        )

        is RadekVystupu.Cara -> Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HorizontalDivider(color = INKOUST, thickness = if (r.dvojita) 2.dp else 1.dp)
            if (r.dvojita) HorizontalDivider(color = INKOUST, thickness = 2.dp)
        }
    }
}
