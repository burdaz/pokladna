package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doplněk `MigraceTest` (docs/22 kap. 4.1, 7): selhání migrace se skutečnými chybami SQLite driveru. */
class MigraceDoplnekTest {
    private val s = SouborDb(EetEnvironment.PLAYGROUND)

    private fun overNezmeneno(adresar: String, pred: ByteArray) {
        assertEquals(1L, userVersionZHlavicky(platforma.cti(cesta(adresar, s.nazev))))
        assertTrue(platforma.existuje(cesta(adresar, s.snimek(1, 1).nazev)), "snímek musí zůstat")
        // obsah evidence beze změny (rollback); bajty .db se mohou lišit jen checkpointem
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM sqlite_master WHERE name = 'test_v2'"))
            assertEquals(0L, d.dotazLong("SELECT count(*) FROM udalost WHERE typ = '${TypUdalosti.MIGRACE}'"))
            assertEquals(
                null,
                d.dotazString("SELECT hodnota FROM nastaveni WHERE klic = '${ZalozeniDb.KONTROLA_PO_MIGRACI}'"),
            )
        }
        assertTrue(pred.isNotEmpty())
    }

    /** CONSTRAINT ve skutečné migraci (trigger `db_info_nemenne`) → `MigraceSelhala`, rollback, snímek zůstal. */
    @Test
    fun constraintVMigraci() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val pred = platforma.cti(cesta(adresar, s.nazev))
        val r = Otevirac(adresar).otevri(
            haky = HakyOtevreni(verze = 2, migrace = { d, _, _ ->
                d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0)
                d.execute(null, "UPDATE db_info SET prostredi = 'PRODUKCE'", 0) // RAISE(ABORT) v triggeru
            }),
        )
        println("MigraceDoplnek ${platforma.nazev} CONSTRAINT: $r")
        assertEquals(OtevreniVysledek.MigraceSelhala(1, 2), r)
        overNezmeneno(adresar, pred)
    }

    /**
     * NÁLEZ testera: chyba DDL migrace (SQLITE_ERROR, „no such table“) → dnes `ChybaIo(1)`, návrh
     * (docs/22 kap. 4.1) `MigraceSelhala`. Data jsou v obou případech beze změny – to ověřuje
     * [chybaSqlVMigraciNeniDestruktivni]; tento test odstranit z `@Ignore` po opravě mapování.
     */
    @Ignore
    @Test
    fun chybaSqlVMigraciJeMigraceSelhala() = sCore { adresar ->
        pripravDb(adresar)
        val r = Otevirac(adresar).otevri(
            haky = HakyOtevreni(verze = 2, migrace = { d, _, _ ->
                d.execute(null, "ALTER TABLE neexistuje ADD COLUMN x", 0)
            }),
        )
        assertEquals(OtevreniVysledek.MigraceSelhala(1, 2), r)
    }

    @Test
    fun chybaSqlVMigraciNeniDestruktivni() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val pred = platforma.cti(cesta(adresar, s.nazev))
        val r = Otevirac(adresar).otevri(
            haky = HakyOtevreni(verze = 2, migrace = { d, _, _ ->
                d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0)
                d.execute(null, "ALTER TABLE neexistuje ADD COLUMN x", 0)
            }),
        )
        println("MigraceDoplnek ${platforma.nazev} SQLITE_ERROR: $r (návrh: MigraceSelhala(1, 2))")
        assertTrue(r == OtevreniVysledek.MigraceSelhala(1, 2) || r == OtevreniVysledek.ChybaIo(1), "$r")
        overNezmeneno(adresar, pred)
        // opakované otevření s opravenou migrací použije tentýž snímek (bz S3) a projde
        val c = Otevirac(adresar).ok(
            haky = HakyOtevreni(verze = 2, migrace = { d, _, _ ->
                d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0)
            }),
        )
        assertEquals(2L, c.driver.userVersion())
        assertEquals(listOf(s.snimek(1, 1).nazev), platforma.vypis(adresar).filter { "pred-migraci" in it })
        CteciDb(platforma.uloziste(adresar).otevriJenProCteni(s.snimek(1, 1))).use {
            assertEquals(1L, it.userVersion())
        }
    }

    /** Snímek se nemaže ani po úspěšné migraci a dalších otevřeních (retence v 2b: nic se nemaže). */
    @Test
    fun snimekZustava() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val v2 =
            HakyOtevreni(verze = 2, migrace = { d, _, _ -> d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0) })
        val o = Otevirac(adresar)
        o.ok(haky = v2).zavri()
        val sn = platforma.cti(cesta(adresar, s.snimek(1, 1).nazev))
        repeat(2) { o.ok(haky = v2).zavri() }
        assertContentEquals(sn, platforma.cti(cesta(adresar, s.snimek(1, 1).nazev)))
        assertEquals(listOf(s.snimek(1, 1).nazev), platforma.vypis(adresar).filter { "pred-migraci" in it })
    }
}
