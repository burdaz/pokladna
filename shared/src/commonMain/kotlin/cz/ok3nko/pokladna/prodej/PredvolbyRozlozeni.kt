package cz.ok3nko.pokladna.prodej

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Počet předvoleb, které se vejdou do jedné řady: všechny, jinak kolik se jich vejde i s tlačítkem „Další“
 * ([sirkaDalsi]). Šířky v px.
 */
internal fun pocetPredvoleb(sirky: List<Int>, sirkaDalsi: Int, maxSirka: Int, mezera: Int): Int {
    if (sirky.sum() + mezera * (sirky.size - 1) <= maxSirka) return sirky.size
    var obsazeno = sirkaDalsi
    return sirky.takeWhile {
        obsazeno += it + mezera
        obsazeno <= maxSirka
    }.size
}

private val MIN_SIRKA_PREDVOLBY = 72.dp

/**
 * Jedna řada předvoleb: posledním dítětem je „Další“, vidět jen při přetečení. Předvolba je nejvýš polovina místa
 * vedle „Další“, aby byly vidět aspoň dvě; s „Další“ se zbylá šířka rozdělí rovnoměrně. Nevešlé se neumístí.
 */
@Composable
internal fun RadaPredvoleb(mezeraDp: Dp, vyskaDp: Dp, modifier: Modifier = Modifier, obsah: @Composable () -> Unit) {
    Layout(content = obsah, modifier = modifier) { measurables, constraints ->
        val mezera = mezeraDp.roundToPx()
        val vyska = vyskaDp.roundToPx()
        val max = constraints.maxWidth
        val sirkaDalsi = measurables.last().maxIntrinsicWidth(vyska)
        val strop = maxOf(0, (max - sirkaDalsi - 2 * mezera) / 2)
        val nejmene = minOf(MIN_SIRKA_PREDVOLBY.roundToPx(), strop)
        val sirky = measurables.dropLast(1).map { it.maxIntrinsicWidth(vyska).coerceIn(nejmene, strop) }
        val pocet = pocetPredvoleb(sirky, sirkaDalsi, max, mezera)
        val pretika = pocet < sirky.size
        val zbyva = if (pretika) max - sirky.take(pocet).sum() - sirkaDalsi - pocet * mezera else 0
        val sirkyViditelnych = sirky.take(pocet).mapIndexed { i, s ->
            // zbytek po dělení dostanou první
            s + if (pocet == 0) 0 else zbyva / pocet + if (i < zbyva % pocet) 1 else 0
        }
        val polozky = sirkyViditelnych.mapIndexed { i, s -> measurables[i].measure(Constraints.fixed(s, vyska)) } +
            listOfNotNull(measurables.last().takeIf { pretika }?.measure(Constraints.fixed(sirkaDalsi, vyska)))
        layout(max, vyska) {
            var x = 0
            polozky.forEach {
                it.placeRelative(x, 0)
                x += it.width + mezera
            }
        }
    }
}
