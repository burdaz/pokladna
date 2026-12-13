package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Upozornění a obnova po pádu (docs/22 kap. 9, 11 `UpozorneniTest`, `ObnovaPoPaduTest`). */
class UpozorneniTest {
    /** 2× PROBIHA → PRERUSENO + 2× audit před Ok; další pokus `prvni_zaslani = 0`. */
    @Test
    fun obnovaPoPadu() = sCore { adresar ->
        var porad = ""
        pripravDb(adresar) { t ->
            val t1 = t.trzba()
            val t2 = t.trzba()
            t.pokus(t1)
            t.pokus(t2)
            porad = t.rezervace(castkaQr = 5_000, celkem = 7_000)
        }
        val o = Otevirac(adresar)
        val c = o.ok()
        val ocekavana = listOf(
            UpozorneniPriOtevreni.NedokoncenaQr(porad, 1_800_000_000L, 5_000, 7_000),
            UpozorneniPriOtevreni.PrerusenePokusy(2),
        )
        assertEquals(ocekavana.map { it::class }, c.upozorneni.value.map { it::class })
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM pokus_odeslani WHERE stav = 'PROBIHA'"))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'PRERUSENY_POKUS'"))
        val trzba = c.driver.dotazLong("SELECT min(id) FROM trzba")!!
        val t = TestDb(c.driver, c.prostredi)
        assertEquals(false, t.prvniOcekavane(trzba))
        // jednorázové drží do potvrd i pro dalšího volajícího (BG úloha), trvalé se odvozují znovu
        assertSame(c, o.ok())
        assertEquals(2, c.upozorneni.value.size)
        c.potvrd(UpozorneniPriOtevreni.PrerusenePokusy(2))
        c.potvrd(c.upozorneni.value.first())
        assertEquals(listOf(UpozorneniPriOtevreni.NedokoncenaQr::class), c.upozorneni.value.map { it::class })
        assertEquals(1, o.ok().upozorneni.value.size)
        c.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
    }
}
