package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.db.CteciDb
import cz.ok3nko.pokladna.core.db.HakyOtevreni
import cz.ok3nko.pokladna.core.db.OTISKY
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.OtiskSchematu
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.VERZE_KODU
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.userVersion
import cz.ok3nko.pokladna.core.db.userVersionZHlavicky
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Skutečná migrace vydané v1 přes `PokladnaCore.otevri` (docs/48 kap. 15): data shodná, pád, málo místa. */
class MigraceV2Test {
    private val p = parametry()
    private val tabulky = listOf(
        "ciselna_rada", "cislo_dokladu", "rezervace_qr", "rezervace_polozka", "trzba", "polozka", "pokus_odeslani",
        "varovani", "certifikat", "db_info", "vydana_uctenka", "uzaverka", "export_dat", "predvolba", "pokladna",
    )

    private fun obsah(t: TestDb) = tabulky.map { it to t.tabulka(it) }

    private fun zaloz(adresar: String): List<Pair<String, String>> {
        var o = emptyList<Pair<String, String>>()
        zalozV1(adresar, p) { t ->
            t.dvaRoky()
            o = obsah(t)
        }
        return o
    }

    private fun soubor(adresar: String) = cesta(adresar, p.soubor.nazev)

    @Test
    fun vydanaV1SeOtevreASmaze() = sCore { a ->
        val pred = zaloz(a)
        val o = Otevirac(a, FakeHodiny(CAS_MAZANI))
        val c = o.ok()
        assertEquals(2L, c.driver.userVersion())
        assertNull(OtiskSchematu.over(c.driver, 2, OTISKY))
        assertEquals(pred, obsah(TestDb(c.driver, p.prostredi)))
        val snimek = p.soubor.snimek(1, 1)
        assertTrue(UpozorneniPriOtevreni.Migrace(1, 2, snimek.nazev) in c.upozorneni.value, "${c.upozorneni.value}")
        CteciDb(platforma.uloziste(a).otevriJenProCteni(snimek)).use { assertEquals(1L, it.userVersion()) }
        c.smazRok(2026)
        o.hodiny.posun(60)
        assertIs<ProdejVysledek.Ok<*>>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        c.zavri()
        // druhé otevření už nemigruje
        val c2 = o.ok()
        assertTrue(c2.upozorneni.value.none { it is UpozorneniPriOtevreni.Migrace })
        assertEquals(1, c2.mazani.smazane().ok().size)
    }

    /** Pád po skutečném `1.sqm`: zůstane v1 se stejnými daty, další otevření projde. */
    @Test
    fun padMigrace() = sCore { a ->
        val pred = zaloz(a)
        val haky = HakyOtevreni(VERZE_KODU, migrace = { d, z, na ->
            PokladnaDb.Schema.migrate(d, z, na).value
            error("pád po migraci")
        })
        val o = Otevirac(a, FakeHodiny(CAS_MAZANI))
        assertEquals(OtevreniVysledek.MigraceSelhala(1, 2), o.otevri(haky = haky))
        assertEquals(1L, userVersionZHlavicky(platforma.cti(soubor(a))))
        val c = o.ok()
        assertEquals(2L, c.driver.userVersion())
        assertEquals(pred, obsah(TestDb(c.driver, p.prostredi)))
    }

    @Test
    fun maloMista() = sCore { a ->
        zaloz(a)
        val pred = platforma.cti(soubor(a))
        val o = Otevirac(a, FakeHodiny(CAS_MAZANI), upravy = { u ->
            object : UpravySouboruDb by u {
                override fun volneMisto() = 1024L
            }
        })
        assertEquals(OtevreniVysledek.ChybaIo(13), o.otevri())
        assertContentEquals(pred, platforma.cti(soubor(a)))
        assertTrue(platforma.vypis(a).none { "pred-migraci" in it })
        o.upravy = { it }
        assertEquals(2L, o.ok().driver.userVersion())
    }
}
