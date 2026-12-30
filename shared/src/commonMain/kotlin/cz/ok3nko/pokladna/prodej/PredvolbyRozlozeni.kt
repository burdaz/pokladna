package cz.ok3nko.pokladna.prodej

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Šířky viditelných předvoleb jedné řady z jejich přirozených šířek ([prirozene]); je-li jich méně, následuje
 * „Další“ ([sirkaDalsi]). Předvolba má aspoň [minSirka] a nejvýš polovinu místa vedle „Další“, aby byly vidět aspoň
 * dvě; s „Další“ se zbylá šířka rozdělí rovnoměrně. Vše v px.
 */
internal fun sirkyPredvoleb(
    prirozene: List<Int>,
    sirkaDalsi: Int,
    maxSirka: Int,
    mezera: Int,
    minSirka: Int,
): List<Int> {
    val strop = maxOf(0, (maxSirka - sirkaDalsi - 2 * mezera) / 2)
    val sirky = prirozene.map { it.coerceIn(minOf(minSirka, strop), strop) }
    if (sirky.sum() + mezera * (sirky.size - 1) <= maxSirka) return sirky
    var obsazeno = sirkaDalsi
    val vejdouSe = sirky.takeWhile {
        obsazeno += it + mezera
        obsazeno <= maxSirka
    }
    val pocet = vejdouSe.size
    val zbyva = maxSirka - vejdouSe.sum() - sirkaDalsi - pocet * mezera
    // zbytek po dělení dostanou první
    return vejdouSe.mapIndexed { i, s -> s + zbyva / pocet + if (i < zbyva % pocet) 1 else 0 }
}

private val MIN_SIRKA_PREDVOLBY = 72.dp

/**
 * Jedna řada předvoleb (šířky [sirkyPredvoleb]): posledním dítětem je „Další“, vidět jen při přetečení. Nevešlé se
 * neumístí.
 */
@Composable
internal fun RadaPredvoleb(mezeraDp: Dp, vyskaDp: Dp, modifier: Modifier = Modifier, obsah: @Composable () -> Unit) {
    Layout(content = obsah, modifier = modifier) { measurables, constraints ->
        val mezera = mezeraDp.roundToPx()
        val vyska = vyskaDp.roundToPx()
        val max = constraints.maxWidth
        val sirkaDalsi = measurables.last().maxIntrinsicWidth(vyska)
        val prirozene = measurables.dropLast(1).map { it.maxIntrinsicWidth(vyska) }
        val sirky = sirkyPredvoleb(prirozene, sirkaDalsi, max, mezera, MIN_SIRKA_PREDVOLBY.roundToPx())
        val dalsi = measurables.last().takeIf { sirky.size < prirozene.size }
        val polozky = sirky.mapIndexed { i, s -> measurables[i].measure(Constraints.fixed(s, vyska)) } +
            listOfNotNull(dalsi?.measure(Constraints.fixed(sirkaDalsi, vyska)))
        layout(max, vyska) {
            var x = 0
            polozky.forEach {
                it.placeRelative(x, 0)
                x += it.width + mezera
            }
        }
    }
}
