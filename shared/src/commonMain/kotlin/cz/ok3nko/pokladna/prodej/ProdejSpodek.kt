package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.sale_add
import cz.ok3nko.pokladna.resources.sale_cash
import cz.ok3nko.pokladna.resources.sale_cash_rounded
import cz.ok3nko.pokladna.resources.sale_delete_digit
import cz.ok3nko.pokladna.resources.sale_entering
import cz.ok3nko.pokladna.resources.sale_entering_amount
import cz.ok3nko.pokladna.resources.sale_qr
import cz.ok3nko.pokladna.resources.sale_qr_cash
import cz.ok3nko.pokladna.resources.sale_saving
import cz.ok3nko.pokladna.resources.sale_to_pay
import cz.ok3nko.pokladna.ui.components.JedenRadek
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

/** Spodní část Prodeje (docs/57): „K zaplacení“, platby, řádek „Zadáváte“ a klávesnice. */
@Composable
internal fun KZaplaceni(uiState: ProdejUiState, modifier: Modifier = Modifier, zvyrazneni: () -> Float = { 0f }) {
    val barvy = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = K_ZAPLACENI_MIN).semantics(mergeDescendants = true) {},
        color = lerp(barvy.primaryContainer, barvy.secondaryContainer, zvyrazneni()),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = K_ZAPLACENI_ODSAZENI),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE),
        ) {
            // popisky mají omezenou šířku, ať neuberou částce; zmenší se, ale zůstanou celé
            Column(Modifier.nejvysDilSirky(PODIL_POPISKU)) {
                JedenRadek(
                    text = stringResource(Res.string.sale_to_pay),
                    styl = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    nejmensi = MIN_PISMO_CASTKY,
                )
                if (uiState.celkemHotove != uiState.celkem) {
                    JedenRadek(
                        text = stringResource(Res.string.sale_cash_rounded, formatKc(uiState.celkemHotove)),
                        styl = MaterialTheme.typography.labelSmall,
                        nejmensi = MIN_PISMO_CASTKY,
                    )
                }
            }
            JedenRadek(
                text = formatKc(uiState.celkem),
                styl = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                zarovnani = TextAlign.End,
                nejmensi = MIN_PISMO_CASTKY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Šířka nejvýš [dil] z místa, které je k dispozici. */
private fun Modifier.nejvysDilSirky(dil: Float) = layout { obsah, omezeni ->
    val max = (omezeni.maxWidth * dil).toInt()
    val p = obsah.measure(omezeni.copy(minWidth = 0, maxWidth = max))
    layout(p.width, p.height) { p.placeRelative(0, 0) }
}

/** Zleva „QR + Hotově“, QR, Hotově; bez QR jen Hotově přes celou šířku. */
@Composable
internal fun Platby(uiState: ProdejUiState, akce: ProdejAkce) {
    val vyska = with(LocalDensity.current) { vyskaPlateb { it.sp.toDp().value }.dp }
    val hotove: @Composable (Modifier) -> Unit = { m ->
        Button(
            onClick = akce.onHotove,
            enabled = uiState.lzeHotove,
            shape = MaterialTheme.shapes.medium,
            contentPadding = ODSAZENI_PLATBY,
            modifier = m.height(vyska),
        ) {
            val text = if (uiState.probiha) Res.string.sale_saving else Res.string.sale_cash
            JedenRadek(stringResource(text), MaterialTheme.typography.labelLarge, zarovnani = TextAlign.Center)
        }
    }
    if (!uiState.qrZapnuto) {
        hotove(Modifier.fillMaxWidth())
        return
    }
    val popisek = rememberTextMeasurer()
        .measure(stringResource(Res.string.sale_qr_cash), MaterialTheme.typography.labelMedium, softWrap = false)
        .size.width
    val hustota = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val min = ceil(with(hustota) { popisek.toDp() }.value) + REZERVA_POPISKU
        val sirky = sirkyPlateb((maxWidth - MEZERA_PRODEJE * 2).value, min)
        Row(horizontalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE)) {
            CastHotove(uiState, akce.qr, Modifier.width(sirky.kombi.dp).height(vyska))
            OutlinedButton(
                onClick = akce.qr.onQr,
                enabled = uiState.lzeQr,
                shape = MaterialTheme.shapes.medium,
                contentPadding = ODSAZENI_PLATBY,
                modifier = Modifier.width(sirky.qr.dp).height(vyska),
            ) {
                JedenRadek(
                    stringResource(Res.string.sale_qr),
                    MaterialTheme.typography.labelLarge,
                    zarovnani = TextAlign.Center,
                )
            }
            hotove(Modifier.width(sirky.hotove.dp))
        }
    }
}

/** Pole s naťukanou částkou a ⌫; od plateb je ⌫ 16 dp, aby se při mazání nezaplatilo. */
@Composable
internal fun RadekZadani(uiState: ProdejUiState, akce: ProdejAkce) {
    val castka = uiState.rozepsana?.celkem
    val barvy = MaterialTheme.colorScheme
    val hodnota = castka?.let { stringResource(Res.string.sale_entering_amount, formatKc(it)) } ?: formatKc(Halere(0))
    // čtečka čte popisek s částkou jako celek i tehdy, když popisek není vidět
    val popis = "${stringResource(Res.string.sale_entering)} $hodnota"
    val smazat = stringResource(Res.string.sale_delete_digit)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = MEZERA_PRODEJE).height(VYSKA_ZADANI),
        horizontalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(VYSKA_ZADANI)
                .border(
                    if (castka == null) BorderStroke(1.dp, barvy.outlineVariant) else BorderStroke(2.dp, barvy.primary),
                    MaterialTheme.shapes.medium,
                )
                .padding(horizontal = 12.dp)
                .clearAndSetSemantics { contentDescription = popis },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE),
        ) {
            if (LocalDensity.current.fontScale <= FONT_POPISEK_ZADANI) {
                Text(
                    text = stringResource(Res.string.sale_entering),
                    style = MaterialTheme.typography.bodyMedium,
                    color = barvy.onSurfaceVariant,
                )
            }
            val styl = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            JedenRadek(
                text = hodnota,
                styl = if (castka == null) styl.copy(color = barvy.onSurfaceVariant) else styl,
                zarovnani = TextAlign.End,
                nejmensi = MIN_PISMO_CASTKY,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedButton(
            onClick = akce.onSmazPosledni,
            enabled = uiState.lzeMenitKosik && castka != null,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.width(SIRKA_SMAZAT).height(VYSKA_ZADANI).semantics { contentDescription = smazat },
        ) {
            Text(text = "⌫", style = stylKlavesy())
        }
    }
}

/** Číslice 7–9, 4–6, 1–3 a řada „00“, „0“, „Přidat“; klávesa má 48 dp při každém písmu. */
@Composable
internal fun Klavesnice(uiState: ProdejUiState, akce: ProdejAkce) {
    Column(
        modifier = Modifier.padding(bottom = OKRAJ_DOLE),
        verticalArrangement = Arrangement.spacedBy(MEZERA_KLAVES),
    ) {
        listOf("789", "456", "123").forEach { radek ->
            Row(horizontalArrangement = Arrangement.spacedBy(MEZERA_KLAVES)) {
                radek.forEach { c ->
                    Klavesa(c.toString(), uiState.lzeMenitKosik, Modifier.weight(1f)) { akce.onCislice(c) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MEZERA_KLAVES)) {
            Klavesa("00", uiState.lzeMenitKosik, Modifier.weight(1f), akce.onDveNuly)
            Klavesa("0", uiState.lzeMenitKosik, Modifier.weight(1f)) { akce.onCislice('0') }
            Pridat(uiState.lzePridat, akce.onPridat, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Klavesa(znak: String, povoleno: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = povoleno,
        contentPadding = ODSAZENI_KLAVESY,
        modifier = modifier.height(PokladnaTheme.rozmery.dotykMin),
    ) {
        Text(text = znak, style = stylKlavesy(), textAlign = TextAlign.Center)
    }
}

/** Obrys a podbarvení odliší „Přidat“ od číslic; zakázané je šedé bez obrysu. */
@Composable
private fun Pridat(povoleno: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val barvy = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = povoleno,
        contentPadding = ODSAZENI_KLAVESY,
        colors = ButtonDefaults.buttonColors(
            containerColor = barvy.primaryContainer,
            contentColor = barvy.onPrimaryContainer,
        ),
        border = if (povoleno) BorderStroke(2.dp, barvy.primary) else null,
        modifier = modifier.height(PokladnaTheme.rozmery.dotykMin),
    ) {
        JedenRadek(
            stringResource(Res.string.sale_add),
            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            zarovnani = TextAlign.Center,
        )
    }
}

/** Písmo číslic roste se systémovým jen do 34 dp, aby se vešlo do klávesy. */
@Composable
private fun stylKlavesy() = with(LocalDensity.current) {
    val velikost = minOf(PISMO_KLAVESY.toDp(), MAX_KLAVESA).toSp()
    MaterialTheme.typography.headlineSmall.copy(fontSize = velikost, lineHeight = velikost * RADKOVANI)
}

private val MIN_PISMO_CASTKY = 8.sp
private val PISMO_KLAVESY = 22.sp
private val MAX_KLAVESA = 34.dp
private const val RADKOVANI = 1.2f

/** Nad tímto písmem popisek „Zadáváte“ ustoupí částce. */
private const val FONT_POPISEK_ZADANI = 1.3f

/** Největší díl řádku „K zaplacení“ pro popisky; zbytek má částka. */
private const val PODIL_POPISKU = 0.45f

/** Odsazení popisku levého tlačítka z obou stran dohromady. */
private const val REZERVA_POPISKU = 10f

internal val VYSKA_RADKU_QR = 48.dp

internal val ODSAZENI_PLATBY = PaddingValues(horizontal = 5.dp, vertical = ODSAZENI_PLATBY_SVISLE)
private val ODSAZENI_KLAVESY = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
