package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.EetOdesilac.Companion.MAX_TIMEOUT_MS
import cz.ok3nko.eet.odesilani.EetOdesilac.Companion.MIN_TIMEOUT_MS
import cz.ok3nko.eet.odesilani.Pripravky.CASTKA
import cz.ok3nko.eet.odesilani.Pripravky.EIC
import cz.ok3nko.eet.odesilani.Pripravky.NOW
import cz.ok3nko.eet.odesilani.Pripravky.dataEl
import cz.ok3nko.eet.odesilani.Pripravky.hlavicka
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.eet.transport.SurovaOdpoved
import cz.ok3nko.eet.transport.eetZaklad
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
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
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

/** `KtorEetOdesilac.odesli` (docs/20 kap. 3.2, test 6.2). Interní konstruktor, MockEngine nebo podstrčená výměna. */
class EetOdesilacTest {

    private val pg = EetEnvironment.PLAYGROUND

    private val potvrzeni = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
        "<Odpoved><Hlavicka uuid_zpravy=\"u\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
        "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>"

    private val telo = SurovaOdpoved.Telo(200, "tx1", null, potvrzeni)

    private class Citac {
        @Volatile var volani = 0
    }

    /** Klient pro konstruktor (kontrola pluginů); výměnu dělá [vymena]. */
    private val nevolat = mockKlient { error("MockEngine se nemá volat") }

    private fun odesilac(
        cas: TimeSource.WithComparableMarks = TimeSource.Monotonic,
        citac: Citac = Citac(),
        vymena: suspend (ByteArray) -> SurovaOdpoved,
    ) = KtorEetOdesilac(pg, nevolat, cas) {
        citac.volani++
        vymena(it)
    }

    /** Odesílač a zpráva ve virtuálním čase testu. */
    private fun TestScope.virtualni(citac: Citac = Citac(), vymena: suspend (ByteArray) -> SurovaOdpoved) =
        odesilac(testScheduler.timeSource, citac, vymena) to zprava(cas = testScheduler.timeSource)

    // 6.2/1, 6.2/2
    @Test
    fun stastnaCestaPresMockEngine() = runTest {
        var prijateTelo = ByteArray(0)
        var akce: String? = null
        var typ: String? = null
        var url: Url? = null
        val http = mockKlient { request ->
            prijateTelo = request.body.toByteArray()
            akce = request.headers["SOAPAction"]
            typ = request.body.contentType?.toString()
            url = request.url
            respond(potvrzeni, HttpStatusCode.OK, headersOf("X-Global-Transaction-Id", "abc123"))
        }
        val z = zprava()
        // MockEngine běží na vlastním dispatcheru → reálný čas (jinak by virtuální timeout předběhl odpověď)
        val o = withContext(Dispatchers.Default) { KtorEetOdesilac(pg, http).odesli(z, 10_000) }

        val r = assertIs<EetResult.Prijato>(o.result)
        assertEquals(200, r.httpStatus)
        assertEquals("abc123", r.transactionId)
        assertEquals(EetXml.SOAP_ACTION, akce)
        assertEquals("text/xml; charset=utf-8", typ)
        assertTrue(z.bytes.contentEquals(prijateTelo), "prijateTelo = bajty zprávy")
        assertEquals(z.bytes.size, o.requestBytes)
        assertEquals(Url(pg.endpoint), url)
        assertEquals("pg.trzbyeet.gov.cz", url!!.host)
    }

    @Test
    fun produkcniEndpointZVyctu() {
        val u = Url(EetEnvironment.PRODUKCE.endpoint)
        assertEquals("https", u.protocol.name)
        assertEquals("trzbyeet.gov.cz", u.host)
        assertEquals("/eet/services/EETServiceSOAP/v4", u.encodedPath)
    }

    // 6.2/3
    @Test
    fun jineProstrediJeIae() = runTest {
        val c = Citac()
        val o = odesilac(citac = c) { telo }
        val z = zprava(prostredi = EetEnvironment.PRODUKCE)
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(0, c.volani)
    }

    // 6.2/4
    @Test
    fun mezMezniDoby() = runTest {
        val c = Citac()
        val o = odesilac(citac = c) { telo }
        assertFailsWith<IllegalArgumentException> { o.odesli(zprava(), 1_999) }
        assertFailsWith<IllegalArgumentException> { o.odesli(zprava(), 20_001) }
        assertEquals(0, c.volani)
        assertIs<EetResult.Prijato>(o.odesli(zprava(), 2_000).result)
        assertIs<EetResult.Prijato>(o.odesli(zprava(), 20_000).result)
        assertEquals(2, c.volani)
    }

    // 6.2/5
    @Test
    fun timeoutVirtualnihoCasu() = runTest {
        val (o, z) = virtualni {
            delay(30_000)
            telo
        }
        val v = o.odesli(z, 2_000)
        val r = assertIs<EetResult.Nedoruceno>(v.result)
        assertEquals(DuvodNedoruceni.TIMEOUT, r.duvod)
        assertNull(r.httpStatus)
        assertNull(r.transactionId)
        assertTrue(r.popis.contains("2000"), r.popis)
        assertEquals(2_000L, v.durationMillis)
        assertEquals(z.velikostB, v.requestBytes)
    }

    // 6.2/6 – jen pojistka O-5, ne chování skutečného enginu
    @Test
    fun ioExceptionPoZruseniJeTimeout() = runTest {
        val (o, z) = virtualni {
            try {
                awaitCancellation()
            } catch (@Suppress("SwallowedException") _: CancellationException) {
                // test: zrušení se záměrně mění na IOException
                throw IOException("Canceled")
            }
        }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.TIMEOUT, r.duvod)
    }

    // 6.2/7
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun vnejsiZruseniPropadne() = runTest {
        val (o, z) = virtualni { awaitCancellation() }
        var vysledek: OdeslaniVysledek? = null
        val job = launch { vysledek = o.odesli(z, 10_000) }
        advanceTimeBy(1_000)
        runCurrent()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertNull(vysledek)
    }

    @Test
    fun vnejsiWithTimeoutPropadne() = runTest {
        val (o, z) = virtualni { awaitCancellation() }
        assertFailsWith<TimeoutCancellationException> {
            withTimeout(2_500) { o.odesli(z, 10_000) }
        }
    }

    // 6.2/8
    @Test
    fun zbloudilaCancellationJeSit() = runTest {
        val (o, z) = virtualni { throw CancellationException("zbloudilá") }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertNull(r.httpStatus)
        assertTrue(currentCoroutineContext().isActive, "volající scope zůstane aktivní")
    }

    @Test
    fun ioExceptionSeTextemPozadavkuBezDat() = runTest {
        val (o, z) = virtualni { b -> throw IOException("selhalo: " + b.decodeToString()) }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertFalse(r.popis.contains(EIC), r.popis)
        assertFalse(r.popis.contains(CASTKA), r.popis)
        assertFalse(r.popis.contains("eic_popl"), r.popis)
        assertEquals("IOException", r.popis)
    }

    @Test
    fun povolenaZpravaSiteSeHostem() = runTest {
        class UnknownHostException(m: String) : IOException(m)
        val (o, z) = virtualni { throw IOException("obal", UnknownHostException("pg.trzbyeet.gov.cz")) }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals("IOException<UnknownHostException: pg.trzbyeet.gov.cz", r.popis)
    }

    // 6.2/8 obráceno (F10, docs/20 kap. 0.0d): IAE z výměny už nepropadne – POST mohl začít, výsledek je SIT
    @Test
    fun illegalArgumentZVymenyJeSit() = runTest {
        val c = Citac()
        val (o, z) = virtualni(c) { throw IllegalArgumentException("chyba programu $EIC") }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertNull(r.httpStatus)
        assertNull(r.transactionId)
        assertEquals("IllegalArgumentException", r.popis) // zpráva výjimky se nepřebírá (není na povoleném seznamu)
        assertTrue(currentCoroutineContext().isActive, "volající scope zůstane aktivní")
        assertEquals(1, c.volani)
        // zpráva je spotřebovaná: druhé odesli = IAE z jednorázovosti, výměna se znovu nezavolá
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(1, c.volani)
    }

    /**
     * F10: IAE/ISE smí z `odesli` jen z kontrol před I/O – výměna se nezavolá a odmítnutá zpráva zůstane
     * nespotřebovaná (`compareAndSet` až za kontrolami: po návratu hodin projde). Brána B-2 v `odesli` (otevřená
     * fází 5) je v `BranaB2OdesliJvmTest`.
     */
    @Test
    fun kontrolyPredIoPropadnouBezVymeny() = runTest {
        val cas = TestTimeSource()
        var realne = NOW
        val c = Citac()
        val o = odesilac(cas, c) { telo }
        val z = zprava(cas = cas, realnyCas = { realne })

        assertFailsWith<IllegalArgumentException>("prostředí") {
            o.odesli(zprava(prostredi = EetEnvironment.PRODUKCE, cas = cas), 2_000)
        }
        assertFailsWith<IllegalArgumentException>("mez dole") { o.odesli(z, MIN_TIMEOUT_MS - 1) }
        assertFailsWith<IllegalArgumentException>("mez nahoře") { o.odesli(z, MAX_TIMEOUT_MS + 1) }
        realne = NOW - TOLERANCE_ZPET.inWholeSeconds - 1
        assertFailsWith<IllegalArgumentException>("reálné hodiny dozadu") { o.odesli(z, 2_000) }
        realne = NOW + MAX_STARI.inWholeSeconds + 1
        assertFailsWith<IllegalArgumentException>("stáří podle reálných hodin") { o.odesli(z, 2_000) }
        assertEquals(0, c.volani, "žádná kontrola před I/O nesmí zavolat výměnu")

        // odmítnutá z zůstala nespotřebovaná: po návratu reálných hodin projde, pak už jen jednou
        realne = NOW
        assertIs<EetResult.Prijato>(o.odesli(z, 2_000).result)
        assertFailsWith<IllegalArgumentException>("jednorázovost") { o.odesli(z, 2_000) }
        assertEquals(1, c.volani)

        val stara = zprava(cas = cas)
        cas += MAX_STARI + 1.milliseconds
        assertFailsWith<IllegalArgumentException>("stáří podle monotónních hodin") { o.odesli(stara, 2_000) }
        assertEquals(1, c.volani, "kontrola monotónního stáří nesmí zavolat výměnu")
    }

    @Test
    fun illegalStateZVymenyJeSit() = runTest {
        val (o, z) = virtualni { throw IllegalStateException("closed") }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertEquals("IllegalStateException", r.popis)
        assertTrue(currentCoroutineContext().isActive, "volající scope zůstane aktivní")
    }

    // 6.2/9
    @Test
    fun surovaOdpovedBezParseru() = runTest {
        val velke = odesilac { SurovaOdpoved.PrilisVelke(200, "tx", null) }.odesli(zprava(), 2_000).result
        val v = assertIs<EetResult.Nedoruceno>(velke)
        assertEquals(DuvodNedoruceni.TELO_PRILIS_VELKE, v.duvod)
        assertEquals(200, v.httpStatus)
        assertEquals("tx", v.transactionId)

        val kod = odesilac { SurovaOdpoved.NeplatneKodovani(502, null, null) }.odesli(zprava(), 2_000).result
        val k = assertIs<EetResult.Nedoruceno>(kod)
        assertEquals(DuvodNedoruceni.NENI_XML, k.duvod)
        assertEquals(502, k.httpStatus)
        assertNull(k.transactionId)

        val tx = "a\r\nb" + "x".repeat(100)
        val t = assertIs<EetResult.Nedoruceno>(
            odesilac { SurovaOdpoved.PrilisVelke(200, tx, null) }.odesli(zprava(), 2_000).result,
        )
        val id = t.transactionId!!
        assertEquals(64, id.length)
        assertFalse(id.contains('\r') || id.contains('\n'), id)
        assertTrue(id.startsWith("a??b"), id)
    }

    // 6.2/10 – O-8: výměna doběhla (nezrušitelně), timeout předběhl návrat bloku → výsledek z odpovědi
    @Test
    fun odpovedPoTimeoutuSeNezahodi() = runTest {
        val scope = this
        val (o, z) = virtualni {
            suspendCoroutine { c ->
                scope.launch {
                    delay(3_000)
                    c.resume(telo)
                }
            }
        }
        val v = o.odesli(z, 2_000)
        assertIs<EetResult.Prijato>(v.result)
        assertEquals(3_000L, v.durationMillis)
    }

    // 6.2/11
    @Test
    fun zakazanyPluginNeboHttpVKonstruktoru() {
        val sTimeoutem = HttpClient(MockEngine { error("nevolat") }) {
            eetZaklad()
            install(HttpTimeout)
        }
        assertFailsWith<IllegalArgumentException> { KtorEetOdesilac(pg, sTimeoutem) }
        val sPresmerovanim = HttpClient(MockEngine { error("nevolat") }) // výchozí HttpRedirect
        assertFailsWith<IllegalArgumentException> { KtorEetOdesilac(pg, sPresmerovanim) }
        assertFalse(jeHttps("http://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4"))
        assertFalse(jeHttps("HTTPS://pg.trzbyeet.gov.cz"))
        EetEnvironment.entries.forEach { assertTrue(jeHttps(it.endpoint), it.name) }
    }

    // 6.2/12
    @Test
    fun druheOdesliJeIae() = runTest {
        val c = Citac()
        val o = odesilac(citac = c) { telo }
        val z = zprava()
        o.odesli(z, 2_000)
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(1, c.volani)
    }

    @Test
    fun dveSoubeznaOdesliProjdeJedno() = runTest {
        withContext(Dispatchers.Default) {
            repeat(20) {
                val c = Citac()
                val o = odesilac(citac = c) {
                    delay(20)
                    telo
                }
                val z = zprava()
                val pokusy = List(2) {
                    async(Dispatchers.Default) { runCatching { o.odesli(z, 10_000) } }
                }.map { it.await() }
                assertEquals(1, pokusy.count { it.isSuccess })
                assertIs<IllegalArgumentException>(pokusy.single { it.isFailure }.exceptionOrNull())
                assertEquals(1, c.volani)
            }
        }
    }

    // 6.2/13
    @Test
    fun staraZpravaJeIae() = runTest {
        val cas = TestTimeSource()
        val c = Citac()
        val o = odesilac(cas, c) { telo }
        val z = zprava(cas = cas)
        cas += 60.seconds + 1.milliseconds
        assertFalse(z.jeCerstva())
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(0, c.volani)

        val z2 = zprava(cas = cas)
        cas += 60.seconds
        assertFalse(z2.jeCerstva()) // core by ji neodeslal (50 s)
        assertIs<EetResult.Prijato>(o.odesli(z2, 2_000).result) // pojistka v odesli až nad 60 s
    }

    // Hystereze stáří: co core uzná za čerstvé, nespadne v odesli na IAE ani po uspání mezi voláními.
    @Test
    fun cerstvaZpravaProjdeOdesliIPoUspani() = runTest {
        assertTrue(MAX_STARI - MAX_STARI_CERSTVA >= 10.seconds, "rezerva na uspání")
        val cas = TestTimeSource()
        val c = Citac()
        val o = odesilac(cas, c) { telo }
        val z = zprava(cas = cas)
        cas += 50.seconds
        assertTrue(z.jeCerstva())
        cas += 9.seconds // uspání mezi jeCerstva a odesli
        assertIs<EetResult.Prijato>(o.odesli(z, 2_000).result)
        assertEquals(1, c.volani)

        val z2 = zprava(cas = cas)
        cas += 50.seconds + 1.milliseconds
        assertFalse(z2.jeCerstva(), "nad 50 s už core neodesílá")
    }

    // 6.2/14
    @Test
    fun factoryNepovoleneProstredi() {
        val e = assertFailsWith<IllegalArgumentException> {
            ktorEetOdesilacFactory(setOf(pg)).vytvor(EetEnvironment.PRODUKCE)
        }
        assertTrue(e.message!!.contains("nepovolené prostředí"), e.message)
        val prazdna = assertFailsWith<IllegalArgumentException> { ktorEetOdesilacFactory(emptySet()).vytvor(pg) }
        assertTrue(prazdna.message!!.contains("nepovolené prostředí"), prazdna.message)
    }

    // 6.2/15 – kritérium přijetí 3b (docs/20 kap. 7.2); brána B-2 otevřená fází 5 (docs/37 kap. 13)
    @Test
    fun branaB2OtevrenaPropustiProdukci() {
        assertTrue(OVERENI_PODPISU_ODPOVEDI, "fáze 5: brána B-2 otevřená")
        val f = ktorEetOdesilacFactory(setOf(EetEnvironment.PRODUKCE)).vytvor(EetEnvironment.PRODUKCE)
        assertEquals(EetEnvironment.PRODUKCE, f.prostredi)
        assertEquals(EetEnvironment.PRODUKCE, KtorEetOdesilac(EetEnvironment.PRODUKCE, nevolat).prostredi)
        // povolená množina z buildu platí dál: debug (bez PRODUKCE) produkční odesílač nedostane (R22)
        val e = assertFailsWith<IllegalArgumentException> {
            ktorEetOdesilacFactory(setOf(pg)).vytvor(EetEnvironment.PRODUKCE)
        }
        assertTrue(e.message!!.contains("nepovolené prostředí"), e.message)
    }

    @Test
    fun factoryVytvoriPovolenyPlayground() {
        val o = ktorEetOdesilacFactory(setOf(pg, EetEnvironment.PRODUKCE)).vytvor(pg)
        assertEquals(pg, o.prostredi)
        assertIs<Priprava.Ok>(o.priprav(FakeSigner(), hlavicka(), dataEl))
    }

    // 6.2/16
    @Test
    fun presmerovaniJeRedirect() = runTest {
        val r = odesilac { SurovaOdpoved.Telo(302, "r1", null, "") }.odesli(zprava(), 2_000).result
        val n = assertIs<EetResult.Nedoruceno>(r)
        assertEquals(DuvodNedoruceni.REDIRECT, n.duvod)
        assertEquals(302, n.httpStatus)
        assertEquals("r1", n.transactionId)
    }

    @Test
    fun virtualniCasNepotrebujeRealnyBeh() = runTest {
        // kontrola přípravku: výměna s delay ve virtuálním čase doběhne bez čekání
        val (o, z) = virtualni {
            delay(1_500)
            telo
        }
        val v = o.odesli(z, 2_000)
        assertIs<EetResult.Prijato>(v.result)
        assertEquals(1_500L, v.durationMillis)
    }
}
