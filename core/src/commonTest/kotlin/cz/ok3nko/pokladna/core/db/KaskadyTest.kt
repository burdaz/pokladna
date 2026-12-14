package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Kaskády (návrh PR 2 kap. 10, 11; D2, N11, O8). Simulace fáze 4: v testovací DB se zruší
 * `trzba_nemazat` (jako budoucí roční mazání); potomci pak jdou smazat jen kaskádou.
 */
class KaskadyTest {

    private class Strom(val trzba: Long)

    /** Potvrzená tržba s položkami, pokusy (LOKALNI_CHYBA, PRERUSENO, PRIJATO) a varováním. */
    private fun strom(t: TestDb, porad: String = t.cislo()): Strom {
        val id = t.trzba(porad = porad)
        t.polozka(id, 1)
        t.polozka(id, 2)
        t.lokalniChyba(t.pokus(id), DuvodPokusu.PODPIS)
        t.prerus(t.pokus(id))
        t.potvrd(id)
        t.varovani(t.maxId("pokus_odeslani"), 1)
        t.varovani(t.maxId("pokus_odeslani"), 2)
        return Strom(id)
    }

    private fun TestDb.potomku(trzba: Long) = listOf(
        pocet("polozka", "trzba_id = $trzba"),
        pocet("pokus_odeslani", "trzba_id = $trzba"),
        pocet("varovani", "pokus_id IN (SELECT id FROM pokus_odeslani WHERE trzba_id = $trzba)"),
    )

    @Test
    fun produkcniSchemaNicNesmaze() = sDb { t ->
        val a = strom(t)
        t.odmitneSql(
            "trzbu nelze smazat",
            "DELETE FROM trzba WHERE id = ${a.trzba}",
            "trzba",
            "polozka",
            "pokus_odeslani",
            "varovani",
        )
        assertEquals(listOf(2L, 3L, 2L), t.potomku(a.trzba))
    }

    @Test
    fun kaskadaPriSimulaciFaze4() = sDb { t ->
        val a = strom(t)
        val b = strom(t)
        assertEquals(listOf(2L, 3L, 2L), t.potomku(a.trzba))
        t.sql("DROP TRIGGER trzba_nemazat")

        // přímé mazání potomků dál selže (rodič existuje)
        val vse = arrayOf("trzba", "polozka", "pokus_odeslani", "varovani")
        t.odmitneSql("polozku nelze smazat", "DELETE FROM polozka WHERE trzba_id = ${a.trzba}", *vse)
        t.odmitneSql("pokus nelze smazat", "DELETE FROM pokus_odeslani WHERE trzba_id = ${a.trzba}", *vse)
        t.odmitneSql("varovani nelze smazat", "DELETE FROM varovani", *vse)

        val snimekB = {
            listOf(
                t.radek("trzba", "id = ${b.trzba}"),
                t.radek("polozka", "trzba_id = ${b.trzba}"),
                t.radek("pokus_odeslani", "trzba_id = ${b.trzba}"),
                t.radek("varovani", "pokus_id IN (SELECT id FROM pokus_odeslani WHERE trzba_id = ${b.trzba})"),
            )
        }
        val predB = snimekB()
        t.sql("DELETE FROM trzba WHERE id = ${a.trzba}")
        assertEquals(listOf(0L, 0L, 0L), t.potomku(a.trzba))
        assertEquals(0L, t.pocet("trzba", "id = ${a.trzba}"))
        assertEquals(predB, snimekB())
        assertEquals(listOf(2L, 3L, 2L), t.potomku(b.trzba))
        assertEquals(emptyList(), t.d.pragma("PRAGMA foreign_key_check", 4))
    }

    @Test
    fun prodejSeStornemVJednomDelete() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        t.polozka(prodej)
        val storno = t.storno(prodej, -100)
        t.sql("DROP TRIGGER trzba_nemazat")
        // samotný prodej: storno na něj odkazuje (NO ACTION)
        t.odmitneSql("FOREIGN KEY constraint failed", "DELETE FROM trzba WHERE id = $prodej", "trzba", "polozka")
        t.sql("DELETE FROM trzba WHERE id IN ($prodej, $storno)")
        assertEquals(0L, t.pocet("trzba"))
        assertEquals(0L, t.pocet("polozka"))
        assertEquals(emptyList(), t.d.pragma("PRAGMA foreign_key_check", 4))
    }

    /** N11/O8: storno z roku 2027 k prodeji z 2026 zablokuje smazání samotného roku 2026 (FK NO ACTION). */
    @Test
    fun stornoPresRokBlokujeMazaniStarsihoRoku() = sDb { t ->
        val prodej2026 = t.trzba(celkem = 100, porad = t.cislo(rok = STARSI))
        t.storno(prodej2026, -100, rok = ROK)
        t.sql("DROP TRIGGER trzba_nemazat")
        val starsi = "porad_cis IN (SELECT porad_cis FROM cislo_dokladu WHERE rok = $STARSI)"
        t.odmitneSql("FOREIGN KEY constraint failed", "DELETE FROM trzba WHERE $starsi", "trzba")
        assertEquals(2L, t.pocet("trzba"))
    }
}
