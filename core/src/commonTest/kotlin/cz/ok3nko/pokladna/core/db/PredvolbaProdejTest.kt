package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** `predvolba_id` v prodeji (docs/35 kap. 3.3, 4): vazba se uloží do položky tržby, bez ní je NULL. */
class PredvolbaProdejTest {
    private fun SqlDriver.vazby(): List<String> = radky(
        "SELECT poradi, nazev, coalesce(predvolba_id, 'NULL') FROM polozka ORDER BY trzba_id, poradi",
        3,
    )

    @Test
    fun hotoveUlozVazbuAPolozkaBezPredvolbyMaNull() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { t -> t.predvolba() }
        val t = c.prodej.prodejHotove(
            listOf(pol("Káva", cena = 4_500).copy(predvolba = PredvolbaId(1)), pol("Čaj", cena = 3_000)),
            h(7_500),
        ).ok()
        assertEquals(listOf("1|Káva|1", "2|Čaj|NULL"), c.driver.vazby())
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba WHERE id = ${t.id.hodnota}"))
        overInvariantRady(c.driver)
    }

    @Test
    fun qrPrenesePredvolbuZRezervaceDoTrzby() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { t -> t.predvolba() }
        val r = c.prodej.rezervujQr(listOf(pol("Káva", cena = 4_500).copy(predvolba = PredvolbaId(1))), h(4_500)).ok()
        assertEquals(
            listOf("1|Káva|1"),
            c.driver.radky("SELECT poradi, nazev, coalesce(predvolba_id, 'NULL') FROM rezervace_polozka", 3),
        )
        c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok()
        assertEquals(listOf("1|Káva|1"), c.driver.vazby())
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
    }

    private fun neplatna(id: Long) = listOf(pol("Káva", cena = 4_500).copy(predvolba = PredvolbaId(id)))

    @Test
    fun neexistujiciPredvolbaHotoveOdmitneBezSpotrebyCisla() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val v = c.prodej.prodejHotove(neplatna(42), h(4_500))
        assertEquals(ProdejVysledek.NeplatnyVstup(ChybaVstupu.Polozka(0)), v)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM polozka"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
        overInvariantRady(c.driver)
        // další prodej dostane první číslo řady
        assertEquals("2700000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
    }

    @Test
    fun neexistujiciPredvolbaUDruhePolozkyMaIndexPolozky() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val pol = listOf(pol("Čaj", cena = 3_000), pol("Káva", cena = 4_500).copy(predvolba = PredvolbaId(42)))
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Polozka(1)),
            c.prodej.prodejHotove(pol, h(7_500)),
        )
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    @Test
    fun nekladneIdPredvolbyJeNeplatnaPolozka() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        for (id in listOf(0L, -1L)) {
            assertEquals(
                ProdejVysledek.NeplatnyVstup(ChybaVstupu.Polozka(0)),
                c.prodej.prodejHotove(neplatna(id), h(4_500)),
            )
        }
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    @Test
    fun neexistujiciPredvolbaQrNezalozeRezervaciANeblokujeDalsi() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Polozka(0)),
            c.prodej.rezervujQr(neplatna(42), h(4_500)),
        )
        for (tabulka in listOf("rezervace_qr", "rezervace_polozka", "cislo_dokladu")) {
            assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM $tabulka"), tabulka)
        }
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500))
        assertIs<ProdejVysledek.Ok<*>>(r, "další rezervace nesmí vrátit RezervaceExistuje: $r")
        overInvariantRady(c.driver)
    }

    @Test
    fun neexistujiciPredvolbaStornoOdmitne() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val t = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val polozky = listOf(pol("Káva", m = -1000, cena = 4_500).copy(predvolba = PredvolbaId(42)))
        val v = c.prodej.storno(t.id, h(4_500), ZpusobVraceni.HOTOVE, polozky)
        assertEquals(ProdejVysledek.NeplatnyVstup(ChybaVstupu.Polozka(0)), v)
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }
}
