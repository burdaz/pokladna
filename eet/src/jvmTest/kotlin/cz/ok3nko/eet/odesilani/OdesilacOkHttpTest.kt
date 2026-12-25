@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.transport.LokalniServer
import cz.ok3nko.eet.transport.MAX_TELO_BAJTU
import cz.ok3nko.eet.transport.SurovaOdpoved
import cz.ok3nko.eet.transport.eetOkHttp
import cz.ok3nko.eet.transport.eetZaklad
import cz.ok3nko.eet.transport.posliSoapNa
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.ConnectionSpec
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Test 6.3: odesílač nad skutečným OkHttp (produkční `eetOkHttp()` + v testu `CLEARTEXT`) a lokálním serverem,
 * bez interceptoru. Ověřuje pojistku O-5 a vnější zrušení na skutečném enginu.
 */
class OdesilacOkHttpTest {

    private fun klient() = HttpClient(OkHttp) {
        eetZaklad()
        engine {
            config {
                eetOkHttp()
                // jen test: http na 127.0.0.1
                connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT))
            }
        }
    }

    private fun url(server: LokalniServer) = Url("http://127.0.0.1:${server.port}/eet/services/EETServiceSOAP/v4")

    private fun odesilac(http: HttpClient, server: LokalniServer) = KtorEetOdesilac(EetEnvironment.PLAYGROUND, http) {
        http.posliSoapNa(url(server), it, MAX_TELO_BAJTU)
    }

    @Test
    fun serverMlciJeTimeout() = runBlocking<Unit> {
        val drz = CountDownLatch(1)
        LokalniServer { _, _, _, _ -> drz.await(20, TimeUnit.SECONDS) }.use { server ->
            klient().use { http ->
                val v = withTimeout(15.seconds) { odesilac(http, server).odesli(zprava(), 2_000) }
                drz.countDown()
                val r = assertIs<EetResult.Nedoruceno>(v.result)
                assertEquals(DuvodNedoruceni.TIMEOUT, r.duvod, r.popis)
                assertTrue(v.durationMillis in 1_500L..2_500L, "${v.durationMillis} ms")
                assertEquals(1, server.spojeni.get())
            }
        }
    }

    @Test
    fun resetSpojeniJeSitBezOpakovani() = runBlocking<Unit> {
        LokalniServer { _, socket, _, _ ->
            socket.setSoLinger(true, 0) // RST místo FIN
            socket.close()
        }.use { server ->
            klient().use { http ->
                val v = withTimeout(15.seconds) { odesilac(http, server).odesli(zprava(), 5_000) }
                val r = assertIs<EetResult.Nedoruceno>(v.result)
                assertEquals(DuvodNedoruceni.SIT, r.duvod, r.popis)
                Thread.sleep(300) // případný opakovaný pokus enginu
                assertEquals(1, server.spojeni.get(), "spojení")
                assertEquals(1, server.pozadavky.size, "požadavky")
                println("reset spojení → ${r.popis}")
            }
        }
    }

    /**
     * Useknuté tělo odpovědi (server zavře spojení před koncem těla): chyba přenosu → `SIT` (opakovat),
     * nikdy `Telo` s částí textu. Hlídá čtení kanálu OkHttp enginu Ktoru (přepsané v Ktor 3.6, KTOR-6905).
     */
    @Test
    fun useknuteTeloJeSit() = runBlocking<Unit> {
        val cast = "<soap:Envelope><soap:Body><eet:Odpoved>čás".toByteArray()
        val pripady = listOf(
            Triple("délka, FIN", "HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\n".toByteArray() + cast, false),
            Triple("délka, RST", "HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\n".toByteArray() + cast, true),
            Triple(
                "chunked bez ukončení, FIN",
                "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n${cast.size.toString(16)}\r\n".toByteArray() +
                    cast + "\r\n".toByteArray(),
                false,
            ),
        )
        for ((nazev, odpoved, rst) in pripady) {
            LokalniServer { _, socket, _, out ->
                out.write(odpoved)
                out.flush()
                if (rst) socket.setSoLinger(true, 0)
                socket.close()
            }.use { server ->
                klient().use { http ->
                    val v = withTimeout(15.seconds) { odesilac(http, server).odesli(zprava(), 5_000) }
                    val r = assertIs<EetResult.Nedoruceno>(v.result, nazev)
                    assertEquals(DuvodNedoruceni.SIT, r.duvod, "$nazev: ${r.popis}")
                    assertEquals(1, server.pozadavky.size, "$nazev: požadavky")
                    println("useknuté tělo ($nazev) → ${r.popis}")
                }
            }
        }
    }

    @Test
    fun vnejsiZruseniPropadne() = runBlocking<Unit> {
        val drz = CountDownLatch(1)
        LokalniServer { _, _, _, _ -> drz.await(20, TimeUnit.SECONDS) }.use { server ->
            klient().use { http ->
                val o = odesilac(http, server)
                val z = zprava()
                val beh = async(Dispatchers.Default) { o.odesli(z, 10_000) }
                delay(500)
                beh.cancel()
                assertFailsWith<CancellationException> { beh.await() }
                assertTrue(beh.isCancelled)
                drz.countDown()
            }
        }
    }

    /**
     * F10 (docs/20 kap. 0.0d): IAE až PO odeslání požadavku na drát (server má celé tělo, odpověď drží) → `SIT`,
     * ne výjimka. Právě tady by propuštěná IAE vedla `core` k chybnému `prvni_zaslani=true` (R24).
     */
    @Test
    fun iaePoOdeslaniPozadavkuJeSit() = runBlocking<Unit> {
        val drz = CountDownLatch(1)
        LokalniServer { _, _, _, _ -> drz.await(20, TimeUnit.SECONDS) }.use { server ->
            klient().use { http ->
                val o = KtorEetOdesilac(EetEnvironment.PLAYGROUND, http) { telo ->
                    coroutineScope {
                        launch { http.posliSoapNa(url(server), telo, MAX_TELO_BAJTU) }
                        while (server.pozadavky.isEmpty()) delay(10)
                        throw IllegalArgumentException("po odeslání ${Pripravky.EIC}")
                    }
                }
                val z = zprava()
                val v = try {
                    withTimeout(15.seconds) { o.odesli(z, 10_000) }
                } finally {
                    drz.countDown() // uvolnit vlákno serveru i při selhání
                }
                val r = assertIs<EetResult.Nedoruceno>(v.result)
                assertEquals(DuvodNedoruceni.SIT, r.duvod, r.popis)
                // přes hranici korutin obnoví kotlinx (stack trace recovery) kopii s originálem jako příčinou
                assertTrue(r.popis.startsWith("IllegalArgumentException"), r.popis)
                assertFalse(r.popis.contains(Pripravky.EIC), r.popis)
                Thread.sleep(300) // případný opakovaný pokus enginu
                assertEquals(1, server.pozadavky.size, "požadavky")
                assertTrue(z.bytes.contentEquals(server.pozadavky.single().telo), "server dostal celou zprávu")
                assertTrue(z.odeslana.load())
                assertFailsWith<IllegalArgumentException> { o.odesli(z, 10_000) }
                assertEquals(1, server.pozadavky.size, "jednorázovost: znovu se neposlalo")
            }
        }
    }

    /** IAE po celé výměně (server odpověděl 200) → `SIT`, ne `Prijato` ani výjimka; odpověď se zahodí. */
    @Test
    fun iaePoOdpovediServeruJeSit() = runBlocking<Unit> {
        LokalniServer { _, _, _, vystup ->
            vystup.write(LokalniServer.odpoved("200 OK", "<a/>".encodeToByteArray(), "Content-Type: text/xml"))
        }.use { server ->
            klient().use { http ->
                val o = KtorEetOdesilac(EetEnvironment.PLAYGROUND, http) { telo ->
                    assertIs<SurovaOdpoved.Telo>(http.posliSoapNa(url(server), telo, MAX_TELO_BAJTU))
                    throw IllegalArgumentException("po odpovědi")
                }
                val v = withTimeout(15.seconds) { o.odesli(zprava(), 5_000) }
                val r = assertIs<EetResult.Nedoruceno>(v.result)
                assertEquals(DuvodNedoruceni.SIT, r.duvod, r.popis)
                assertNull(r.httpStatus, "odpověď se nepřebírá")
                assertEquals(1, server.pozadavky.size)
            }
        }
    }

    /**
     * Dokumentuje cenu F10: `require` v `posliSoapNa` běží uvnitř výměny, chybný vstup proto skončí `SIT`
     * (ne chybou programu) – proto jsou vstupy jen konstanty (6.2/18). Nic se neodeslalo.
     */
    @Test
    fun requireVPosliSoapNaJeSitBezSpojeni() = runBlocking<Unit> {
        LokalniServer { _, _, _, _ -> error("nevolat") }.use { server ->
            klient().use { http ->
                val o = KtorEetOdesilac(EetEnvironment.PLAYGROUND, http) { http.posliSoapNa(url(server), it, 0) }
                val v = withTimeout(15.seconds) { o.odesli(zprava(), 5_000) }
                val r = assertIs<EetResult.Nedoruceno>(v.result)
                assertEquals(DuvodNedoruceni.SIT, r.duvod, r.popis)
                assertEquals("IllegalArgumentException", r.popis)
                assertFalse(r.popis.contains("maxBajtu"), r.popis)
                assertEquals(0, server.spojeni.get())
            }
        }
    }
}
