@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.Pripravky.CASTKA
import cz.ok3nko.eet.odesilani.Pripravky.EIC
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.transport.SurovaOdpoved
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplňky testera k F10 (docs/20 kap. 0.0d, O-9; docs/28 kap. 4.3): IAE zevnitř výměny je vždy výsledek
 * (`SIT`, při mezní době `TIMEOUT`), nikdy výjimka; zrušení má přednost před IAE; popis nenese text IAE.
 * Hlídá: propuštění IAE z výměny (i podtřídy, i při timeoutu a zrušení), převzetí `message` z IAE do popisu,
 * `Error` maskovaný jako `SIT`. Pozn.: přednost zrušení zajišťuje už `withTimeoutOrNull` (zrušený blok zahodí
 * i normální návrat) – `ensureActive()` v `catch` je pojistka, její odstranění tyto testy neodhalí (ekvivalentní).
 */
class OdesilacF10Test {

    private class Citac {
        @Volatile var volani = 0
    }

    private val potvrzeni = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
        "<Odpoved><Hlavicka uuid_zpravy=\"u\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
        "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>"

    /** Odesílač a zpráva ve virtuálním čase testu; výměna počítá volání. */
    private fun TestScope.virtualni(citac: Citac = Citac(), vymena: suspend (ByteArray) -> SurovaOdpoved) =
        KtorEetOdesilac(
            EetEnvironment.PLAYGROUND,
            mockKlient { error("MockEngine se nemá volat") },
            testScheduler.timeSource,
        ) {
            citac.volani++
            vymena(it)
        } to zprava(cas = testScheduler.timeSource)

    /** Engine na zrušení (náš timeout) odpoví IAE místo `CancellationException` → `TIMEOUT`, ne `SIT` ani výjimka. */
    @Test
    fun iaeMistoZruseniTimeoutemJeTimeout() = runTest {
        val c = Citac()
        val (o, z) = virtualni(c) {
            try {
                awaitCancellation()
            } catch (@Suppress("SwallowedException") _: CancellationException) {
                // test: engine po zrušení hodí IAE (zrušení se záměrně mění)
                throw IllegalArgumentException("zrušeno $EIC")
            }
        }
        val v = o.odesli(z, 2_000)
        val r = assertIs<EetResult.Nedoruceno>(v.result)
        assertEquals(DuvodNedoruceni.TIMEOUT, r.duvod, r.popis)
        assertEquals(2_000L, v.durationMillis)
        assertFalse(r.popis.contains(EIC), r.popis)
        assertTrue(currentCoroutineContext().isActive, "volající scope zůstane aktivní")
        assertEquals(1, c.volani)
        assertTrue(z.odeslana.load(), "výměna začala → zpráva spotřebovaná")
    }

    /** Výměna doběhne nezrušitelně až po mezní době a skončí IAE → `TIMEOUT` (výsledek, žádná výjimka). */
    @Test
    fun iaeNezrusitelnePoMezniDobeJeTimeout() = runTest {
        val (o, z) = virtualni {
            withContext(NonCancellable) { delay(3_000) }
            throw IllegalArgumentException("pozdě")
        }
        val v = o.odesli(z, 2_000)
        val r = assertIs<EetResult.Nedoruceno>(v.result)
        assertEquals(DuvodNedoruceni.TIMEOUT, r.duvod, r.popis)
        assertTrue(v.durationMillis >= 2_000L, "${v.durationMillis} ms")
        assertTrue(currentCoroutineContext().isActive, "volající scope zůstane aktivní")
    }

    /** Vnější zrušení, na které výměna odpoví IAE: `odesli` skončí zrušením, ne `SIT` ani IAE. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun iaeMistoVnejsihoZruseniPropadneJakoZruseni() = runTest {
        val (o, z) = virtualni {
            try {
                awaitCancellation()
            } catch (@Suppress("SwallowedException") _: CancellationException) {
                // test: engine po zrušení hodí IAE
                throw IllegalArgumentException("zrušeno")
            }
        }
        var vysledek: OdeslaniVysledek? = null
        val beh = async {
            o.odesli(z, 10_000).also { vysledek = it }
        }
        advanceTimeBy(1_000)
        runCurrent()
        beh.cancel()
        assertFailsWith<CancellationException>("zrušení, ne IAE") { beh.await() }
        assertTrue(beh.isCancelled)
        assertNull(vysledek, "zrušení se nesmí vydat za výsledek SIT")
    }

    /** Totéž přes `launch`: zrušený job nevrátí výsledek a volající scope (test) neselže na IAE. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun iaeMistoVnejsihoZruseniVLaunch() = runTest {
        val (o, z) = virtualni {
            try {
                awaitCancellation()
            } catch (@Suppress("SwallowedException") _: CancellationException) {
                // test: engine po zrušení hodí IAE
                throw IllegalArgumentException("zrušeno")
            }
        }
        var vysledek: OdeslaniVysledek? = null
        val job = launch { vysledek = o.odesli(z, 10_000) }
        advanceTimeBy(500)
        runCurrent()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertNull(vysledek)
    }

    /** IAE jako příčina v obalu i obal s příčinou: vždy `SIT`, popis jen názvy typů, žádný text zprávy. */
    @Test
    fun iaeVRetezciPricinJeSitBezTextu() = runTest {
        suspend fun popis(e: Exception): String {
            val (o, z) = virtualni { throw e }
            val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
            assertEquals(DuvodNedoruceni.SIT, r.duvod, r.popis)
            assertNull(r.httpStatus)
            assertNull(r.transactionId)
            listOf(EIC, CASTKA, "eic_popl", "TAJNE").forEach { assertFalse(r.popis.contains(it), r.popis) }
            return r.popis
        }
        val tajne = "TAJNE eic_popl=\"$EIC\" celk_trzba=\"$CASTKA\""
        assertEquals("IOException<IllegalArgumentException", popis(IOException(tajne, IllegalArgumentException(tajne))))
        assertEquals(
            "IllegalStateException<IllegalArgumentException",
            popis(IllegalStateException(tajne, IllegalArgumentException(tajne))),
        )
        assertEquals("IllegalArgumentException<IOException", popis(IllegalArgumentException(tajne, IOException(tajne))))
        // povolený typ v příčině IAE: převezme se jen jeho zpráva (host), text IAE ne
        class UnknownHostException(m: String) : IOException(m)
        assertEquals(
            "IllegalArgumentException<UnknownHostException: pg.trzbyeet.gov.cz",
            popis(IllegalArgumentException(tajne, UnknownHostException("pg.trzbyeet.gov.cz"))),
        )
    }

    /** IAE s celým tělem požadavku ve zprávě (jako u `IOException`, B7): popis jen typ. */
    @Test
    fun iaeSTelemPozadavkuBezDat() = runTest {
        val (o, z) = virtualni { b -> throw IllegalArgumentException("neplatné: " + b.decodeToString()) }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertEquals("IllegalArgumentException", r.popis)
    }

    /** Podtřída IAE (`NumberFormatException`, např. z parsování hlavičky) → `SIT`, ne výjimka. */
    @Test
    fun podtridaIaeJeSit() = runTest {
        val (o, z) = virtualni { SurovaOdpoved.Telo("x12".toInt(), null, null, potvrzeni) }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertEquals("NumberFormatException", r.popis)
    }

    /**
     * IAE až po části výměny (virtuální čas 1,5 s): `SIT` s měřenou dobou výměny. `core` podle doby ≥ 1 s
     * pozná, že I/O proběhlo (docs/28 kap. 4.3, `MEZ_BEZ_IO_MS`) – po F10 sem ale výjimka vůbec nedojde.
     */
    @Test
    fun iaePoCastiVymenyJeSitSDobou() = runTest {
        val c = Citac()
        val (o, z) = virtualni(c) {
            delay(1_500)
            throw IllegalArgumentException("uprostřed")
        }
        val v = o.odesli(z, 2_000)
        assertEquals(DuvodNedoruceni.SIT, assertIs<EetResult.Nedoruceno>(v.result).duvod)
        assertEquals(1_500L, v.durationMillis)
        assertEquals(z.velikostB, v.requestBytes)
        assertEquals(1, c.volani)
        assertFailsWith<IllegalArgumentException>("jednorázovost i po SIT z IAE") { o.odesli(z, 2_000) }
        assertEquals(1, c.volani)
    }

    private class FatalniError(cause: Throwable) : Error("TAJNE", cause)

    /** `Error` s IAE jako příčinou dál propadne (O-9): příčina IAE z něj nedělá `SIT`. */
    @Test
    fun errorSPricinouIaePropadne() = runTest {
        val (o, z) = virtualni { throw FatalniError(IllegalArgumentException("x")) }
        val e = assertFailsWith<FatalniError> { o.odesli(z, 2_000) }
        assertIs<IllegalArgumentException>(e.cause)
    }
}
