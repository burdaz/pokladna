package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.ui.navigation.TRASY_BEZ_ZKOUSKY
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Žádná obrazovka dostupná ve zkoušce nesmí bez podmínky vést na trasu, která v jejím grafu není: aplikace by spadla
 * (docs/45 kap. 3.3). Kontroluje se zdroj `PokladnaNavHost.kt`, graf tras se na hostiteli spustit nedá.
 */
class TrasyZkouskyTest {
    private val zdroj = File("src/commonMain/kotlin/cz/ok3nko/pokladna/ui/navigation/PokladnaNavHost.kt").readText()
    private val vypnute = TRASY_BEZ_ZKOUSKY.map { checkNotNull(it.simpleName) }

    /** Bloky tras přidaných do grafu i ve zkoušce: název trasy → zdroj. */
    private fun dostupneBloky(): Map<String, String> {
        val nalezy = Regex("""(?m)^ {8,12}(composable|trasa)<(\w+)>""").findAll(zdroj).toList()
        return nalezy.mapIndexedNotNull { i, m ->
            val konec = nalezy.getOrNull(i + 1)?.range?.first ?: zdroj.length
            // Diagnostika má vlastní podmínku `jeLadici`, kterou zkouška nikdy nesplní
            val dostupna = m.groupValues[1] == "composable" && m.groupValues[2] != "Diagnostika"
            (m.groupValues[2] to zdroj.substring(m.range.first, konec)).takeIf { dostupna }
        }.toMap()
    }

    @Test
    fun vypnuteTrasySeDoGrafuPridavajiPodminene() {
        val bloky = dostupneBloky()
        assertTrue(bloky.keys.containsAll(listOf("Start", "Prodej", "Export", "Nastaveni", "Uctenka")), "${bloky.keys}")
        assertEquals(emptySet(), bloky.keys intersect vypnute.toSet())
    }

    @Test
    fun zadnaDostupnaTrasaNevedeNaVypnutou() {
        val primy = Regex("""navigate\((${vypnute.joinToString("|")})\b|naOpravuZTestu\(|naCertifikatPoUdajich\(""")
        val nalezy = dostupneBloky().flatMap { (trasa, blok) ->
            // Start vypíná celé volání hned na začátku; ostatní mají podmínku na stejném řádku
            if (trasa == "Start") assertTrue(PODMINKA_STARTU in blok, "Start bez podmínky zkoušky")
            val telo = if (trasa == "Start") blok.substringBefore(PODMINKA_STARTU) else blok
            telo.lines()
                .filter { primy.containsMatchIn(it) && "if (!zkusebni)" !in it && "if (sestaveni.jeLadici)" !in it }
                .map { "$trasa: ${it.trim()}" }
        }
        assertEquals(emptyList(), nalezy, "použij naTrasu(…, zkusebni)")
    }

    private companion object {
        const val PODMINKA_STARTU = "if (zkusebni) return@StartRoute"
    }
}
