package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pouzij
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.vAdresari
import cz.ok3nko.pokladna.core.db.vacuumDoZalohy
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `VACUUM INTO` zachová `rowid` tabulek bez INTEGER PRIMARY KEY i s mezerami po ročním mazání (docs/48 kap. 6.1 a
 * 14 (b)): na `max(rowid)` čísla stojí snímek `idC` a validátor zálohy. SQLite to v dokumentaci nezaručuje, proto se
 * ověřuje na každé platformě (JVM, iOS, Android API 31).
 */
class RowidPoVacuumTest {
    private val bezCelocislenehoKlice =
        listOf("cislo_dokladu", "rezervace_qr", "rezervace_polozka", "ciselna_rada", "varovani", "nastaveni")

    @Test
    fun rowidSMezeramiZustane() = vAdresari { adresar ->
        vAdresari { jinde ->
            val p = parametry()
            val cas = zacatekRoku(2027) + 30 * DEN
            otevriDb(platforma.tovarna(adresar), p).pouzij { d ->
                val t = TestDb(d, p.prostredi)
                t.celyRok(2026)
                t.propadlaQr(2027, 5)
                // čísla roku 2026 i za letošními (hodiny zpět) → po smazání mezera na začátku i uprostřed
                t.propadlaQr(2026, 340)
                t.propadlaQr(2026, 341)
                t.propadlaQr(2027, 6)
                t.prijatyProdej(2027)
                t.varovani(t.maxId("pokus_odeslani"))
                t.exportRoku(2026)
                val nejvyssi = d.dotazLong("SELECT max(rowid) FROM cislo_dokladu")!!
                TokMazani(t, 2026, cas).cele()

                val rowidy = d.radky("SELECT rowid FROM cislo_dokladu ORDER BY rowid", 1).map { it.toLong() }
                assertTrue(rowidy.first() > 1, "chybí mezera na začátku: $rowidy")
                assertTrue(rowidy.zipWithNext().any { (a, b) -> b > a + 1 }, "chybí mezera uprostřed: $rowidy")
                assertEquals(nejvyssi, rowidy.last())

                val pred = bezCelocislenehoKlice.map { t.tabulka(it) }
                val u = platforma.uloziste(adresar)
                vacuumDoZalohy(d, u, p.soubor.snimekZalohy)
                platforma.zapis(
                    cesta(jinde, p.soubor.nazev),
                    platforma.cti(cesta(adresar, p.soubor.snimekZalohy.nazev)),
                )
                otevriDb(platforma.tovarna(jinde), p).pouzij { kopie ->
                    val verze = kopie.radky("SELECT sqlite_version()", 1).single()
                    assertEquals(
                        rowidy,
                        kopie.radky("SELECT rowid FROM cislo_dokladu ORDER BY rowid", 1).map { it.toLong() },
                        "VACUUM INTO přečísloval rowid (SQLite $verze)",
                    )
                    val k = TestDb(kopie, p.prostredi)
                    assertEquals(pred, bezCelocislenehoKlice.map { k.tabulka(it) }, "SQLite $verze")
                    println("RowidPoVacuum ${platforma.nazev}: SQLite $verze, rowid $rowidy zachovány")
                }
            }
        }
    }

    private fun TestDb.propadlaQr(rok: Int, den: Int) {
        val c = zacatekRoku(rok) + den * DEN
        db.ciselnaRadaQueries.propadnout(c + 60, DuvodPropadnuti.ZRUSENO, rezervaceV(rok, c))
    }
}
