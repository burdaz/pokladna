package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.ui.navigation.NastaveniUctenky
import cz.ok3nko.pokladna.ui.navigation.TRASY_BEZ_ZKOUSKY
import cz.ok3nko.pokladna.ui.navigation.trasaDostupna
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    /** Zkušební DB vlastní text účtenky nemá a výtisk má vždy `ZADNY` (docs/51 kap. 9): trasa ve zkoušce není. */
    @Test
    fun nastaveniUctenkyJeMeziTrasamiBezZkousky() {
        assertTrue(NastaveniUctenky::class in TRASY_BEZ_ZKOUSKY)
        assertFalse(trasaDostupna(NastaveniUctenky::class, zkusebni = true))
        assertTrue(trasaDostupna(NastaveniUctenky::class, zkusebni = false))
        assertTrue("trasa<NastaveniUctenky>(zkusebni)" in zdroj, "v grafu jen přes trasa<…>(zkusebni)")
    }

    @Test
    fun zadnaDostupnaTrasaNevedeNaVypnutou() {
        val primy = Regex("""navigate\((${vypnute.joinToString("|")})\b|naOpravuZTestu\(|naCertifikatPoUdajich\(""")
        val nalezy = dostupneBloky().flatMap { (trasa, blok) ->
            // Start vypíná celou lambdu `onOnboarding` hned na začátku; ostatní mají podmínku na stejném řádku
            if (trasa == "Start") assertTrue(PODMINKA_STARTU in blok, "Start bez podmínky zkoušky")
            val telo = if (trasa == "Start") {
                blok.substringBefore(PODMINKA_STARTU) + "onProdej" + blok.substringAfter("onProdej")
            } else {
                blok
            }
            telo.replace(Regex("""navigate\(\s+"""), "navigate(").lines()
                .filter { primy.containsMatchIn(it) && "if (!zkusebni)" !in it && "if (sestaveni.jeLadici)" !in it }
                .map { "$trasa: ${it.trim()}" }
        }
        assertEquals(emptyList(), nalezy, "použij naTrasu(…, zkusebni)")
    }

    /** Výzva k importu certifikátu po obnově (`ObnovaHostitel`) je mimo graf tras a vede na Certifikat. */
    @Test
    fun hostitelObnovyJeJenMimoZkousku() {
        val vetev = zdroj.substringAfter("fun PokladnaNavHost(").substringBefore("private fun PokladnaGraf(")
        val zkouska = vetev.substringAfter("if (koinInject<SestaveniInfo>().jeZkusebni) {", "")
            .substringBefore("} else {")
        assertTrue("RozhodnutiZarizeniHost()" in zkouska, vetev)
        assertTrue("ObnovaHostitel(" !in zkouska, zkouska)
        // jediná navigace: konec zkoušky → Export („Uložit seznam“)
        val cile = Regex("""navigate\((\w+)""").findAll(zkouska).map { it.groupValues[1] }.toList()
        assertEquals(listOf("Export"), cile)
        assertEquals(1, Regex("ObnovaHostitel\\(").findAll(vetev).count())
        assertTrue("ObnovaHostitel(" in vetev.substringAfter("} else {"), vetev)
    }

    private companion object {
        const val PODMINKA_STARTU = "if (zkusebni) return@StartRoute"
    }
}
