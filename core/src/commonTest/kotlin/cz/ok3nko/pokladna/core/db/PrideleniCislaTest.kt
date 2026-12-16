package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.rada.Prideleni
import cz.ok3nko.pokladna.core.rada.PrideleniCisla
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Přidělení čísla (docs/25 kap. 3; test `PrideleniCislaTest`). */
class PrideleniCislaTest {

    /** Formát bez `String.format` = CHECK `printf('%02d%d%07d', …)` v DB. */
    @Test
    fun formatOdpovidaCheckPrintf() = sDb { t ->
        for ((rok, z, n) in listOf(Triple(2026, 0, 1L), Triple(2027, 9, 9_999_999L), Triple(2099, 5, 1234L))) {
            val sql = t.d.dotazString("SELECT printf('%02d%d%07d', $rok % 100, $z, $n)")
            assertEquals(sql, PrideleniCisla.formatPoradCis(rok, z, n))
        }
        assertEquals("2700000001", PrideleniCisla.formatPoradCis(2027, 0, 1))
    }

    @Test
    fun souvislaCislaVPlaygroundu() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val cisla = (1..5).map { assertIs<Prideleni.Ok>(c.pridel()).porad }
        assertEquals((1..5L).map { PrideleniCisla.formatPoradCis(2027, 0, it) }, cisla)
        assertNull(assertIs<Prideleni.Ok>(c.pridel()).stav, "PG: stav řady do trezoru se nezapisuje")
        assertEquals(6L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
        overInvariantRady(c.driver)
    }

    @Test
    fun zVProdukci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE, z = 7)
        val p = assertIs<Prideleni.Ok>(c.pridel(UcelCisla.STORNO))
        assertEquals("2770000001", p.porad)
        assertEquals(cz.ok3nko.pokladna.core.platform.StavRady(2027, 7, 1), p.stav)
        assertEquals(listOf("STORNO|POUZITO"), c.driver.radky("SELECT ucel, stav FROM cislo_dokladu", 2))
    }

    /** QR: číslo REZERVOVANO bez `uzavren`; hotově a storno POUZITO s `uzavren = pridelen`. */
    @Test
    fun ucelAStav() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.pridel(UcelCisla.QR)
        c.pridel(UcelCisla.HOTOVE)
        assertEquals(
            listOf("QR|REZERVOVANO|∅", "HOTOVE|POUZITO|${c.ted()}"),
            c.driver.radky("SELECT ucel, stav, uzavren FROM cislo_dokladu ORDER BY poradi", 3),
        )
    }

    /** Přechod roku v CET (31. 12. 23:59:59 → 1. 1. 0:00) i měsíce letního času: `RR` podle Prahy. */
    @Test
    fun prechodRoku() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = EetFormat.parseDateTime("2027-12-31T23:59:59+01:00")!!
        val c = o.prodejni()
        assertEquals("2700000001", assertIs<Prideleni.Ok>(c.pridel()).porad)
        o.hodiny.cas += 1
        assertEquals("2800000001", assertIs<Prideleni.Ok>(c.pridel()).porad)
        // CEST: 1. 7. 2028 0:30 Praha = 30. 6. 22:30 UTC
        o.hodiny.cas = EetFormat.parseDateTime("2028-07-01T00:30:00+02:00")!!
        assertEquals("2800000002", assertIs<Prideleni.Ok>(c.pridel()).porad)
        overInvariantRady(c.driver)
    }

    @Test
    fun radaVycerpana() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { t ->
            t.rada()
            // jen příprava stavu řady na hranici; trigger se vrátí v původním znění (otisk schématu při otevření)
            val triggerSql = t.d.dotazString("SELECT sql FROM sqlite_master WHERE name = 'rada_po_jedne'")!!
            t.sql("DROP TRIGGER rada_po_jedne")
            t.sql("UPDATE ciselna_rada SET posledni = 9999999")
            t.sql(triggerSql)
        }
        val p = assertIs<Prideleni.Odmitnuto>(c.pridel())
        assertEquals(ProdejVysledek.RadaVycerpana, p.vysledek)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    @Test
    fun nenakonfigurovano() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertEquals(ProdejVysledek.Nenakonfigurovano, assertIs<Prideleni.Odmitnuto>(c.pridel()).vysledek)
    }

    /** `predProdejem` mimo zápisovou transakci je chyba programu. */
    @Test
    fun jenVTransakci() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        assertFailsWith<IllegalStateException> { with(c.prideleniCisla) { c.db.predProdejem() } }
    }
}
