package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.model.PredvolbaId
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

    @Test
    fun neexistujiciPredvolbaProdejOdmitneANicNezapise() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val v = c.prodej.prodejHotove(listOf(pol("Káva", cena = 4_500).copy(predvolba = PredvolbaId(42))), h(4_500))
        assertIs<ProdejVysledek.Chyba>(v)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM polozka"))
    }
}
