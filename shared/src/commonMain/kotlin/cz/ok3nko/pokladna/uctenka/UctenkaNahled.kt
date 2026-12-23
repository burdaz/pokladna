package cz.ok3nko.pokladna.uctenka

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.MeridloTextu
import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.printing.tucny
import androidx.compose.ui.graphics.Canvas as GrafikaCanvas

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
fun UctenkaNahled(uctenka: Uctenka, modifier: Modifier = Modifier, na58mm: Boolean = false) {
    val radky = remember(uctenka, na58mm) { if (na58mm) radky58mm(uctenka) else radkyNahledu(uctenka) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = PAPIR,
        contentColor = INKOUST,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        BoxWithConstraints {
            val hustota = LocalDensity.current
            // 58mm vzor: velikost písma se odvodí z šířky papíru, aby se řádek o plné kapacitě vešel bez zalomení
            val velikost: ((StylRadku) -> TextUnit)? = if (na58mm) {
                val sirka = maxWidth - OKRAJ_PAPIRU * 2
                { s -> with(hustota) { (sirka / kapacita58mm(s) / ROZMER_ZNAKU).toSp() } }
            } else {
                null
            }
            Column(modifier = Modifier.padding(OKRAJ_PAPIRU)) {
                radky.forEach { RadekNahledu(it, velikost) }
            }
        }
    }
}

private val OKRAJ_PAPIRU = 16.dp

/** Průměrná šířka znaku proporcionálního písma v násobcích výšky písma (konzervativně). */
private const val ROZMER_ZNAKU = 0.6f

/** Kolik znaků se vejde na 58mm řádek daného stylu (stejné hodnoty jako `ValidaceVzhledu`: S 40, M 32, L 22). */
private fun kapacita58mm(s: StylRadku): Float = when (s) {
    StylRadku.MALY, StylRadku.MALY_TUCNY -> KAPACITA_S
    StylRadku.NORMAL, StylRadku.TUCNY -> KAPACITA_M
    StylRadku.VELKY, StylRadku.NADPIS -> KAPACITA_L
}

/**
 * Řádky vzoru zalomené na 58 mm stejným měřidlem jako počítadlo řádků editoru (`ValidaceVzhledu`): znak stylu s
 * kapacitou N zabírá `SIRKA_58MM / N`; společný násobek kapacit (40, 32, 22) drží čísla celá, takže se nic
 * nezaokrouhluje. Počet řádků vlastního textu tak sedí s „řádků X / 16“.
 */
internal fun radky58mm(u: Uctenka): List<RadekVystupu> = Rozvrzeni.rozvrhni(
    u,
    SIRKA_58MM,
    MeridloTextu { text, styl -> text.codePointsPocet() * (SIRKA_58MM / kapacita58mm(styl)) },
)

private const val SIRKA_58MM = 1_760f
private const val KAPACITA_S = 40f
private const val KAPACITA_M = 32f
private const val KAPACITA_L = 22f

private fun String.codePointsPocet(): Int = count { !it.isLowSurrogate() }

private val PAPIR = Color.White
private val INKOUST = Color.Black

@Composable
private fun styl(s: StylRadku, velikost: ((StylRadku) -> TextUnit)? = null): TextStyle {
    // S, M a L se jen přibližně blíží výtisku (14, 16 a 22 sp proti 7,5 : 9 : 12 b); vzor na 58 mm odvozuje velikost
    // z šířky papíru (`velikost`), aby měl stejné zalomení jako výtisk
    val zaklad = when (s) {
        StylRadku.MALY, StylRadku.MALY_TUCNY -> MaterialTheme.typography.bodyMedium
        StylRadku.NORMAL, StylRadku.TUCNY -> MaterialTheme.typography.bodyLarge
        StylRadku.VELKY, StylRadku.NADPIS -> MaterialTheme.typography.titleLarge
    }
    val vlastni = velikost?.let { zaklad.copy(fontSize = it(s)) } ?: zaklad
    return if (s.tucny) vlastni.copy(fontWeight = FontWeight.Bold) else vlastni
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

/**
 * Logo na střed, přesně uložené bity (bez filtrace). Poměr stran se vždy zachová. Ve vzoru na 58 mm
 * ([naSirkuPapiru]) zabírá stejný díl šířky papíru jako na tisku (`sirka / 384`); jinde má stejný poměr k textu jako
 * na PDF (1 bod loga = 72/203 b při písmu M 9 b, v náhledu písmo M je `bodyLarge`) a na úzkém kontejneru se zmenší.
 */
@Composable
internal fun LogoNahled(logo: LogoUctenky, modifier: Modifier = Modifier, naSirkuPapiru: Boolean = false) {
    val bitmapa = remember(logo) { bitmapaLoga(logo) }
    val meritko = RozmeryPdf.MERITKO_LOGA * MaterialTheme.typography.bodyLarge.fontSize.value / RozmeryPdf.PISMO
    BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val (sirka, vyska) = rozmerLogaNahledu(logo, maxWidth.value, naSirkuPapiru, meritko)
        Image(
            bitmap = bitmapa,
            contentDescription = null,
            modifier = Modifier.size(sirka.dp, vyska.dp),
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.None,
        )
    }
}

/**
 * Rozměr loga v náhledu v dp (šířka, výška), vždy se zachovaným poměrem stran a nikdy širší než [dostupna]:
 * na 58 mm papíře ([naSirkuPapiru]) díl šířky `sirka / 384` jako na tisku, jinak [meritko] dp na bod loga.
 */
internal fun rozmerLogaNahledu(
    logo: LogoUctenky,
    dostupna: Float,
    naSirkuPapiru: Boolean,
    meritko: Float,
): Pair<Float, Float> {
    val sirka = if (naSirkuPapiru) {
        dostupna * logo.sirka / LogoUctenky.MAX_SIRKA
    } else {
        minOf(logo.sirka * meritko, dostupna)
    }
    return sirka to sirka * logo.vyska / logo.sirka
}

/** Bitmapa z bitů loga (černé body na bílé); kreslí se po vodorovných úsecích černých bodů. */
internal fun bitmapaLoga(logo: LogoUctenky): ImageBitmap {
    val bitmapa = ImageBitmap(logo.sirka, logo.vyska)
    val platno = GrafikaCanvas(bitmapa)
    val bila = Paint().apply { color = Color.White }
    val cerna = Paint().apply { color = Color.Black }
    platno.drawRect(0f, 0f, logo.sirka.toFloat(), logo.vyska.toFloat(), bila)
    for (y in 0 until logo.vyska) {
        var x = 0
        while (x < logo.sirka) {
            if (!logo.cerny(x, y)) {
                x++
                continue
            }
            val od = x
            while (x < logo.sirka && logo.cerny(x, y)) x++
            platno.drawRect(od.toFloat(), y.toFloat(), x.toFloat(), y + 1f, cerna)
        }
    }
    return bitmapa
}

@Composable
private fun RadekNahledu(r: RadekVystupu, velikost: ((StylRadku) -> TextUnit)? = null) {
    when (r) {
        is RadekVystupu.Text -> Text(
            text = r.text,
            style = styl(r.styl, velikost),
            softWrap = velikost == null,
            color = INKOUST,
            textAlign = when (r.zarovnani) {
                Zarovnani.VLEVO -> TextAlign.Start
                Zarovnani.STRED -> TextAlign.Center
                Zarovnani.VPRAVO -> TextAlign.End
            },
            modifier = Modifier.fillMaxWidth(),
        )

        is RadekVystupu.Dvojice -> DvojiceRadek(
            vlevo = { Text(text = r.vlevo, style = styl(r.styl, velikost), color = INKOUST) },
            vpravo = {
                Text(text = r.vpravo, style = styl(r.styl, velikost), color = INKOUST, textAlign = TextAlign.End)
            },
        )

        is RadekVystupu.Obrazek -> LogoNahled(r.logo, naSirkuPapiru = velikost != null)

        is RadekVystupu.Cara -> Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HorizontalDivider(color = INKOUST, thickness = if (r.dvojita) 2.dp else 1.dp)
            if (r.dvojita) HorizontalDivider(color = INKOUST, thickness = 2.dp)
        }
    }
}
