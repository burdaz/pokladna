package cz.ok3nko.pokladna.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Vejde se levá část vedle pravé, aniž by se v ní zlomilo slovo? [nejdelsiSlovo] je nejmenší šířka levé části, při
 * které se text láme jen v mezerách. Vše v px.
 */
internal fun vejdeSeVedle(sirka: Int, mezera: Int, prava: Int, nejdelsiSlovo: Int): Boolean =
    nejdelsiSlovo <= sirka - mezera - prava

/**
 * Dvě části řádku na celou šířku: [prava] má svou přirozenou šířku, [leva] zbytek. Když by se v levé části muselo
 * zlomit slovo nebo číslo (velké písmo, úzký displej), jsou části pod sebou, pravá dole u pravého okraje.
 * Jen v rodiči s omezenou šířkou (ne ve vodorovném posunu).
 */
@Composable
internal fun VedleNeboPodSebou(
    mezera: Dp,
    leva: @Composable () -> Unit,
    prava: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    svisle: Alignment.Vertical = Alignment.CenterVertically,
) {
    Layout(contents = listOf(leva, prava), modifier = modifier) { (leve, prave), constraints ->
        val sirka = constraints.maxWidth
        val mezeraPx = mezera.roundToPx()
        val volne = Constraints(maxWidth = sirka)
        val p = prave.single().measure(volne)
        val l = leve.single()
        val zbytek = sirka - mezeraPx - p.width
        if (vejdeSeVedle(sirka, mezeraPx, p.width, l.minIntrinsicWidth(Constraints.Infinity))) {
            val lp = l.measure(Constraints.fixedWidth(zbytek))
            val vyska = maxOf(lp.height, p.height, constraints.minHeight)
            layout(sirka, vyska) {
                lp.placeRelative(0, svisle.align(lp.height, vyska))
                p.placeRelative(sirka - p.width, svisle.align(p.height, vyska))
            }
        } else {
            val lp = l.measure(volne)
            layout(sirka, maxOf(lp.height + p.height, constraints.minHeight)) {
                lp.placeRelative(0, 0)
                p.placeRelative(sirka - p.width, lp.height)
            }
        }
    }
}
