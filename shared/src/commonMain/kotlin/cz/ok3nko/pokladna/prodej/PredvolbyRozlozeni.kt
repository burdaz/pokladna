package cz.ok3nko.pokladna.prodej

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** Umístění položky: [x] v px od levého okraje, [radek] od 0. */
internal data class PoziceZlomu(val x: Int, val radek: Int)

/**
 * Výsledek rozdělení předvoleb do řad: [pocetViditelnych] předvoleb s [pozice]; je-li menší než jejich počet,
 * za nimi následuje tlačítko „Další“ na pozici [dalsi] (jinak `null`).
 */
internal data class RozdeleniPredvoleb(
    val pocetViditelnych: Int,
    val pozice: List<PoziceZlomu>,
    val dalsi: PoziceZlomu?,
)

/**
 * Čistá funkce nad šířkami v px (vlastní zlom řádků, protože `FlowRowOverflow` je v Compose 1.11 deprecated):
 * vejdou-li se všechny předvolby do [maxRad] řad, ukážou se všechny. Jinak se ukáže nejvyšší počet předvoleb,
 * za nimiž se ještě vejde tlačítko „Další“ ([sirkaDalsi]) – také do [maxRad] řad.
 */
@Suppress("ReturnCount") // postupné zkoušení počtu viditelných předvoleb je čitelnější s brzkým návratem
internal fun rozdelPredvolby(
    sirky: List<Int>,
    sirkaDalsi: Int,
    maxSirka: Int,
    mezera: Int,
    maxRad: Int,
): RozdeleniPredvoleb {
    fun uloz(polozky: List<Int>): List<PoziceZlomu>? {
        val vysledek = ArrayList<PoziceZlomu>(polozky.size)
        var konec = 0
        var radek = 0
        var prazdna = true
        for (w in polozky) {
            var start = if (prazdna) 0 else konec + mezera
            if (!prazdna && start + w > maxSirka) {
                radek++
                start = 0
            }
            if (radek >= maxRad) return null
            vysledek += PoziceZlomu(start, radek)
            konec = start + w
            prazdna = false
        }
        return vysledek
    }

    uloz(sirky)?.let { return RozdeleniPredvoleb(sirky.size, it, null) }
    for (k in sirky.size - 1 downTo 0) {
        val sDalsi = uloz(sirky.take(k) + sirkaDalsi)
        if (sDalsi != null) return RozdeleniPredvoleb(k, sDalsi.take(k), sDalsi.last())
    }
    return RozdeleniPredvoleb(0, emptyList(), PoziceZlomu(0, 0))
}

/**
 * Řady předvoleb: posledním dítětem je tlačítko „Další“, předchozí jsou předvolby. Vlastní `Layout` změří všechny,
 * vejde je do [maxRad] řad (viz [rozdelPredvolby]) a nevešlé neumístí (neumístěné děti se nekreslí a nepřijímají
 * dotyky); „Další“ je vidět jen při přetečení.
 */
@Composable
internal fun RadyPredvoleb(maxRad: Int, mezeraDp: Dp, modifier: Modifier = Modifier, obsah: @Composable () -> Unit) {
    Layout(content = obsah, modifier = modifier) { measurables, constraints ->
        val mezera = mezeraDp.roundToPx()
        val deti: List<Placeable> = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val predvolby = deti.dropLast(1)
        val dalsi = deti.last()
        val r = rozdelPredvolby(predvolby.map { it.width }, dalsi.width, constraints.maxWidth, mezera, maxRad)
        val polozky = predvolby.take(r.pocetViditelnych) + listOfNotNull(dalsi.takeIf { r.dalsi != null })
        val pozice = r.pozice + listOfNotNull(r.dalsi)
        val radku = (pozice.maxOfOrNull { it.radek } ?: -1) + 1
        val vysky = IntArray(radku) { i -> polozky.filterIndexed { j, _ -> pozice[j].radek == i }.maxOf { it.height } }
        val ofsety = IntArray(radku) { i -> (0 until i).sumOf { vysky[it] + mezera } }
        val vyska = if (radku == 0) 0 else ofsety[radku - 1] + vysky[radku - 1]
        layout(constraints.maxWidth, vyska) {
            polozky.forEachIndexed { j, p -> p.placeRelative(pozice[j].x, ofsety[pozice[j].radek]) }
        }
    }
}
