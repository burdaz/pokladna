package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Zavírání (docs/22 kap. 5.3, 11 `ZavreniTest`). */
class ZavreniTest {
    /** `zavri()` během zápisu: zápis doběhne celý (nebo vůbec nezačne), driver se nezavře pod běžícím dotazem. */
    @Test
    fun zavreniBehemZapisu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        val zapis = async {
            runCatching {
                c.zapis.zapis { repeat(2000) { udalostQueries.zapsat(it.toLong(), TypUdalosti.MIGRACE, null) } }
            }
        }
        yield()
        c.zavri()
        val r = zapis.await()
        assertTrue(r.isSuccess || r.exceptionOrNull() is DbZavrenaException, "${r.exceptionOrNull()}")
        assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
        val pocet = o.ok().driver.dotazLong("SELECT count(*) FROM udalost")
        assertEquals(if (r.isSuccess) 2000L else 0L, pocet)
    }

    /** `zavri()` počká na kontrolu na pozadí (cancelAndJoin); pak nová instance. */
    @Test
    fun zavreniBehemKontroly() = sCore { adresar ->
        pripravDb(adresar) { t -> repeat(300) { t.udalost() } }
        val o = Otevirac(adresar)
        val c = o.ok()
        c.spustKontroluNaPozadi()
        c.zavri()
        assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
        assertTrue(o.ok() !== c)
    }

    /** Zrušení volajícího `otevri`: instance zaregistrovaná po zrušení zůstane v registru a další `otevri` ji dostane. */
    @Test
    fun zruseniVolajiciho() = sCore { adresar ->
        val o = Otevirac(adresar)
        var prvni: OtevreniVysledek? = null
        val j = launch { prvni = o.otevri() }
        j.cancel()
        j.join()
        val c = o.ok()
        prvni?.let {
            assertIs<OtevreniVysledek.Ok>(it)
            assertTrue(it.core === c)
        }
        c.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
    }
}
