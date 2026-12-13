package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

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

    /** `zavri()` počká na doběhnutí kontroly na pozadí (blokující `quick_check` nejde přerušit); pak nová instance. */
    @Test
    fun zavreniBehemKontroly() = sCore { adresar ->
        pripravDb(adresar) // nad právě založenou DB se kontrola nespouští
        val zahajena = CompletableDeferred<Unit>()
        val pustit = CompletableDeferred<Unit>()
        var dobehla = false
        val o = Otevirac(adresar)
        val c = o.ok(
            haky = HakyOtevreni(kontrolaNaPozadi = {
                zahajena.complete(Unit)
                withContext(NonCancellable) { pustit.await() } // jako blokující quick_check
                dobehla = true
            }),
        )
        realne { zahajena.await() }
        val zavreni = async(Dispatchers.Default) { c.zavri() }
        assertNull(realneNeboNull(300.milliseconds) { zavreni.await() }, "zavri() nečekalo na kontrolu")
        assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value) // brána zavřena hned
        pustit.complete(Unit)
        realne { zavreni.await() }
        assertTrue(dobehla)
        assertTrue(o.ok() !== c)
    }

    /** I/O chyba v kontrole na pozadí: zdraví zůstane `OK`, nic se nehlásí (kap. 3.4; tester – nepokryto). */
    @Test
    fun ioVKontroleNaPozadiNechaOk() = sCore { adresar ->
        pripravDb(adresar)
        var volano = false
        val o = Otevirac(adresar)
        val c = o.ok(
            haky = HakyOtevreni(kontrolaNaPozadi = {
                volano = true
                throw SqliteKodException(KodSqlite.IOERR)
            }),
        )
        c.pockejNaKontrolu()
        assertTrue(volano)
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        val odkladani = Odkladani(platforma.uloziste(adresar).upravy, SouborDb(EetEnvironment.PLAYGROUND), { 0 })
        assertEquals(null, odkladani.nactiPriznak())
    }

    /** Kontrolu na pozadí nejde spustit podruhé (op N7). */
    @Test
    fun kontrolaJenJednou() = sCore { adresar ->
        pripravDb(adresar)
        val c = Otevirac(adresar).ok()
        assertFailsWith<IllegalStateException> { c.spustKontroluNaPozadi() }
    }

    /**
     * Zrušení volajícího `otevri` uprostřed otevírání: instance zaregistrovaná po zrušení zůstane v registru
     * a další `otevri` ji dostane (hák drží otevírání, dokud test volajícího nezruší).
     */
    @Test
    fun zruseniVolajiciho() = sCore { adresar ->
        val o = Otevirac(adresar)
        val zahajeno = CompletableDeferred<Unit>()
        val pustit = CompletableDeferred<Unit>()
        var prvni: OtevreniVysledek? = null
        val j = launch(Dispatchers.Default) {
            prvni = o.otevri(
                haky = HakyOtevreni(priOtevirani = {
                    zahajeno.complete(Unit)
                    runBlocking { pustit.await() }
                }),
            )
        }
        realne { zahajeno.await() }
        j.cancel()
        pustit.complete(Unit)
        j.join()
        val vRegistru = assertNotNull(
            RegistrDb.zaznam(o.klicRegistru()).instance,
            "instance po zrušení není v registru",
        )
        val c = o.ok()
        assertSame(vRegistru, c)
        // výsledek volající buď nedostal (zrušení po dokončení), nebo je to tatáž instance
        assertTrue(prvni == null || (prvni as OtevreniVysledek.Ok).core === c, "$prvni")
        c.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
    }
}
