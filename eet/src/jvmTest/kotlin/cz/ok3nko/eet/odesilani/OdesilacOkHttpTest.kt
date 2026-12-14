package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.transport.LokalniServer
import cz.ok3nko.eet.transport.MAX_TELO_BAJTU
import cz.ok3nko.eet.transport.eetOkHttp
import cz.ok3nko.eet.transport.eetZaklad
import cz.ok3nko.eet.transport.posliSoapNa
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.ConnectionSpec
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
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

    private fun odesilac(http: HttpClient, server: LokalniServer) = KtorEetOdesilac(EetEnvironment.PLAYGROUND, http) {
        http.posliSoapNa(Url("http://127.0.0.1:${server.port}/eet/services/EETServiceSOAP/v4"), it, MAX_TELO_BAJTU)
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
}
