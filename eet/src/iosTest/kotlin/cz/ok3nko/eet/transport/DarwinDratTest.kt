package cz.ok3nko.eet.transport

import cz.ok3nko.eet.defaultHttpClient
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import platform.Foundation.NSURLErrorCancelled
import platform.zlib.ZLIB_VERSION
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.deflate
import platform.zlib.deflateBound
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2_
import platform.zlib.z_stream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Transport EET nad skutečným Darwin enginem (`defaultHttpClient()` z Platform.ios.kt) a lokálním
 * POSIX serverem na 127.0.0.1 (doplněk T14–T15, docs/19 kap. 3.3–3.4, 7). Ověřuje na drátě
 * `Content-Length` místo chunked, nenásledování 3xx, žádný druhý POST a zrušení tasku.
 */
class DarwinDratTest {

    private companion object {
        /**
         * Mez „skončí rychle“: výrazně pod pojistkou enginu (30 s), aby test zachytil čekání na ni,
         * s rezervou pro vytížený simulátor a CI.
         */
        val LIMIT_RYCHLE = 6.seconds
    }

    private val zprava = "<soap:Envelope>…podepsaná zpráva ěščř…</soap:Envelope>".encodeToByteArray()

    private fun PosixServer.url() = Url("http://127.0.0.1:$port/eet/services/EETServiceSOAP/v4")

    private fun odpoved(status: String, telo: String = "<a/>", vararg hlavicky: String) = buildString {
        append("HTTP/1.1 $status\r\n")
        hlavicky.forEach { append(it).append("\r\n") }
        append("Content-Length: ${telo.encodeToByteArray().size}\r\n\r\n")
        append(telo)
    }

    private fun <T> beh(blok: suspend () -> T): T = runBlocking { withContext(Dispatchers.Default) { blok() } }

    /** Chvíli počká, zda server neuvidí další (opakovaný) požadavek. */
    private fun pockej() = beh { delay(300) }

    @Test
    fun verzeJeNaIosNull() = beh {
        val v = HttpClient(MockEngine { respond("<a/>") }) { eetZaklad() }
            .posliSoapNa(Url("https://pg.trzbyeet.gov.cz/x"), zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(v)
        assertNull(v.verze)
    }

    @Test
    fun hlavickyNaDratuBezChunked() {
        PosixServer { _, s ->
            s.posli(odpoved("200 OK", hlavicky = arrayOf("X-Global-Transaction-Id: ios-1")))
        }.use { server ->
            val v = defaultHttpClient().use { k ->
                beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
            }
            assertEquals(SurovaOdpoved.Telo(200, "ios-1", null, "<a/>"), v)
            val p = server.pozadavky.single()
            assertEquals("POST /eet/services/EETServiceSOAP/v4 HTTP/1.1", p.radek)
            assertEquals(EetXml.SOAP_ACTION, p.hlavicka("SOAPAction"))
            assertEquals("text/xml; charset=utf-8", p.hlavicka("Content-Type"))
            assertEquals(zprava.size.toString(), p.hlavicka("Content-Length"))
            assertNull(p.hlavicka("Transfer-Encoding"))
            assertNull(p.hlavicka("Cookie"))
            assertNull(p.hlavicka("Authorization"))
            assertTrue(zprava.contentEquals(p.telo))
        }
    }

    private fun pocetPozadavku(status: String, vararg hlavicky: String): Pair<Result<SurovaOdpoved>, Int> =
        PosixServer { _, s -> s.posli(odpoved(status, "<a/>", *hlavicky)) }.use { server ->
            val v = defaultHttpClient().use { k ->
                runCatching { beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } } }
            }
            pockej()
            v to server.pozadavky.size
        }

    /**
     * 503 + Retry-After: 0, 408, 401 bez výzvy a s `Bearer`, 407, 302 a 307: server vidí přesně 1 požadavek;
     * 3xx bez čtení těla. 401 s výzvou `Basic`/`Digest`/`NTLM`: `handleChallenge` ([eetVyzva]) výzvu
     * zruší → `DarwinHttpRequestException` s `NSURLErrorCancelled` a **žádný druhý POST** (bez něj
     * CFNetwork POST zopakoval, nález testera v PR 3c). `Negotiate` viz [znamaChyba401NegotiatePosilaPostDvakrat].
     */
    @Test
    fun followUpOdpovediSeNeopakuji() {
        val pripady = listOf(
            arrayOf("503 Service Unavailable", "Retry-After: 0"),
            arrayOf("408 Request Timeout"),
            arrayOf("401 Unauthorized"),
            arrayOf("401 Unauthorized", "WWW-Authenticate: Bearer"),
            arrayOf("407 Proxy Authentication Required", "Proxy-Authenticate: Basic realm=\"eet\""),
            arrayOf("302 Found", "Location: /jinam"),
            arrayOf("307 Temporary Redirect", "Location: /jinam"),
        )
        for (p in pripady) {
            val status = p.first()
            val (v, pocet) = pocetPozadavku(status, *p.drop(1).toTypedArray())
            val kod = status.substringBefore(' ').toInt()
            val text = if (kod in 300..399) "" else "<a/>"
            assertEquals(SurovaOdpoved.Telo(kod, null, null, text), v.getOrThrow(), status)
            assertEquals(1, pocet, status)
        }
        for (vyzva in listOf("Basic realm=\"eet\"", "Digest realm=\"eet\", nonce=\"abc\"", "NTLM")) {
            val (v, pocet) = pocetPozadavku("401 Unauthorized", "WWW-Authenticate: $vyzva")
            val chyba = assertFailsWith<DarwinHttpRequestException>(vyzva) { v.getOrThrow() }
            assertEquals(NSURLErrorCancelled, chyba.origin.code, vyzva)
            assertEquals(1, pocet, "$vyzva: CFNetwork POST zopakoval")
        }
    }

    /**
     * ZNÁMÁ CHYBA (nahlášeno, otevřená otázka): na 401 s výzvou `Negotiate` CFNetwork pošle stejný POST
     * podruhé (nové spojení, bez `Authorization`) **bez konzultace delegáta** – `handleChallenge` se nezavolá,
     * takže [eetVyzva] nepomůže. U `Negotiate, Basic` POST zopakuje a teprve pak předá výzvu `Basic`
     * (ta se zruší). Test popisuje současný stav; po opravě selže a má se změnit na 1 požadavek.
     */
    @Test
    fun znamaChyba401NegotiatePosilaPostDvakrat() {
        val (v, pocet) = pocetPozadavku("401 Unauthorized", "WWW-Authenticate: Negotiate")
        assertEquals(SurovaOdpoved.Telo(401, null, null, "<a/>"), v.getOrThrow())
        assertEquals(2, pocet, "Negotiate: CFNetwork POST zopakoval? (po opravě má být 1)")
        val (v2, pocet2) = pocetPozadavku("401 Unauthorized", "WWW-Authenticate: Negotiate, Basic realm=\"eet\"")
        val chyba = assertFailsWith<DarwinHttpRequestException> { v2.getOrThrow() }
        assertEquals(NSURLErrorCancelled, chyba.origin.code)
        assertEquals(2, pocet2, "Negotiate, Basic: CFNetwork POST zopakoval? (po opravě má být 1)")
    }

    /** Server zavře spojení bez odpovědi: výjimka a 1 požadavek (CFNetwork POST na novém spojení neopakuje). */
    @Test
    fun zavreneSpojeniBezOdpovediSeNeopakuje() {
        PosixServer { _, s -> s.zavri() }.use { server ->
            defaultHttpClient().use { k ->
                assertFails { beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } } }
            }
            pockej()
            assertEquals(1, server.pozadavky.size, "spojení ${server.spojeni.value}")
        }
    }

    /**
     * S-test O9 (docs/19 kap. 7): NSURLSession spojení znovu používá; server zavře keep-alive spojení
     * u druhého požadavku bez odpovědi. Zopakuje-li CFNetwork POST na novém spojení, server uvidí 3.
     */
    @Test
    fun zastaraleSpojeniSeNeopakuje() {
        PosixServer { _, s ->
            if (s.cislo == 1) s.posli(odpoved("200 OK")) else s.zavri()
        }.use { server ->
            defaultHttpClient().use { k ->
                beh {
                    withTimeout(10.seconds) {
                        assertIs<SurovaOdpoved.Telo>(k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU))
                        assertFails { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) }
                    }
                }
            }
            pockej()
            assertEquals(2, server.pozadavky.size, "spojení ${server.spojeni.value}")
            assertEquals(1, server.spojeni.value, "druhý POST měl jít po znovu použitém spojení")
        }
    }

    /** 70 KiB a ticho → PrilisVelke rychle; task se zruší a spojení zavře (Channel.UNLIMITED, F17). */
    @Test
    fun velkeTeloATichoSkonciRychle() {
        val kus = ByteArray(70 * 1024) { 'x'.code.toByte() }
        PosixServer { _, s ->
            s.posli("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n${kus.size.toString(16)}\r\n")
            s.posli(kus)
            s.posli("\r\n")
            s.cekejNaZavreni()
        }.use { server ->
            val mark = TimeSource.Monotonic.markNow()
            val v = defaultHttpClient().use { k ->
                beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
            }
            val trvani = mark.elapsedNow()
            assertEquals(SurovaOdpoved.PrilisVelke(200, null, null), v)
            assertTrue(trvani < LIMIT_RYCHLE, "trvání $trvani")
            beh { withTimeout(LIMIT_RYCHLE) { while (server.zavrenoKlientem.value == 0) delay(20) } }
        }
    }

    /** Mezní doba (`withTimeoutOrNull` v 3b) zruší task a zavře spojení: před hlavičkami i uprostřed těla. */
    @Test
    fun mezniDobaZrusiTask() {
        for (hlavicka in listOf(null, "HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\n<a>část")) {
            PosixServer { _, s ->
                if (hlavicka != null) s.posli(hlavicka)
                s.cekejNaZavreni()
            }.use { server ->
                val mark = TimeSource.Monotonic.markNow()
                val v = defaultHttpClient().use { k ->
                    beh { withTimeoutOrNull(1.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                }
                assertNull(v, "$hlavicka")
                assertTrue(mark.elapsedNow() < LIMIT_RYCHLE, "trvání ${mark.elapsedNow()}")
                beh { withTimeout(LIMIT_RYCHLE) { while (server.zavrenoKlientem.value == 0) delay(20) } }
                pockej()
                assertEquals(1, server.pozadavky.size)
            }
        }
    }

    /** Hranice limitu na Darwinu: chunked 65 536 → Telo, 65 537 → PrilisVelke. */
    @Test
    fun hraniceLimituChunked() {
        for ((delka, vejdeSe) in listOf(MAX_TELO_BAJTU to true, MAX_TELO_BAJTU + 1 to false)) {
            val telo = "<a>" + "x".repeat(delka - 7) + "</a>"
            PosixServer { _, s ->
                s.posli(
                    "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n${delka.toString(16)}\r\n$telo\r\n0\r\n\r\n",
                )
            }.use { server ->
                val v = defaultHttpClient().use { k ->
                    beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                }
                if (vejdeSe) {
                    assertIs<SurovaOdpoved.Telo>(v, "$delka")
                    assertEquals(delka, v.text.length)
                } else {
                    assertEquals(SurovaOdpoved.PrilisVelke(200, null, null), v, "$delka")
                }
            }
        }
    }

    /**
     * Gzip bomba (docs/19 kap. 3.4): NSURLSession tělo dekomprimuje sama (Ktor Darwin nemá plugin
     * `ContentEncoding`), limit proto platí pro dekomprimované bajty. ~2 KB komprimovaných, 2 MB po
     * dekompresi, chunked bez ukončení a pak ticho → `PrilisVelke` rychle a task se zruší (server vidí
     * zavření spojení ještě před zavřením klienta).
     */
    @Test
    fun gzipBombaSkonciRychleATaskSeZrusi() {
        val bomba = gzip(ByteArray(2_000_000) { 'x'.code.toByte() }, uroven = 9)
        assertTrue(bomba.size < 16 * 1024, "bomba ${bomba.size} B")
        PosixServer { _, s ->
            s.posli(
                "HTTP/1.1 200 OK\r\nContent-Encoding: gzip\r\nTransfer-Encoding: chunked\r\n\r\n${bomba.size.toString(
                    16,
                )}\r\n",
            )
            s.posli(bomba)
            s.posli("\r\n")
            s.cekejNaZavreni()
        }.use { server ->
            defaultHttpClient().use { k ->
                val mark = TimeSource.Monotonic.markNow()
                val v = beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
                val trvani = mark.elapsedNow()
                assertEquals(SurovaOdpoved.PrilisVelke(200, null, null), v)
                assertTrue(trvani < LIMIT_RYCHLE, "trvání $trvani")
                // klient je ještě otevřený: spojení zavřelo zrušení tasku, ne close() klienta
                beh { withTimeout(LIMIT_RYCHLE) { while (server.zavrenoKlientem.value == 0) delay(20) } }
            }
            val prijima = server.pozadavky.single().hlavicka("Accept-Encoding").orEmpty()
            assertTrue("gzip" in prijima, "Accept-Encoding: $prijima") // NSURLSession ho přidává sama
        }
    }

    /**
     * Zkratka přes `Content-Length` v [posliSoapNa] platí jen bez `Content-Encoding` (nebo `identity`).
     * Ktor Darwin u komprimované odpovědi (NSURLSession ji dekomprimuje) odstraní `Content-Encoding`
     * i `Content-Length` (`dropCompressionHeaders`); kdyby nechal komprimovaný `Content-Length` bez
     * `Content-Encoding`, zkratka by rozhodovala podle špatné délky. Tento test to hlídá:
     *
     * - komprimovaný `Content-Length` < limit, dekomprimované > limit → `PrilisVelke` (čtením);
     * - komprimovaný `Content-Length` > limit (gzip úrovně 0), dekomprimované ≤ limit → `Telo`
     *   (zkratka se nesmí uplatnit).
     */
    @Test
    fun gzipSContentLengthNaDarwinu() {
        val velke = "<a>" + "x".repeat(100_000) + "</a>"
        val maleGz = gzip(velke.encodeToByteArray(), uroven = 9)
        assertTrue(maleGz.size < MAX_TELO_BAJTU)
        val pod = "<a>" + "y".repeat(MAX_TELO_BAJTU - 16 - 7) + "</a>"
        val ulozeneGz = gzip(pod.encodeToByteArray(), uroven = 0)
        assertTrue(ulozeneGz.size > MAX_TELO_BAJTU, "gzip úrovně 0: ${ulozeneGz.size} B")

        assertEquals(SurovaOdpoved.PrilisVelke(200, null, null), gzipOdpoved(maleGz))
        val v = gzipOdpoved(ulozeneGz)
        assertIs<SurovaOdpoved.Telo>(v, "komprimovaný Content-Length ${ulozeneGz.size} > limit")
        assertEquals(pod, v.text)
    }

    /** Ktor Darwin hlásí u gzip odpovědi hlavičky bez `Content-Encoding` i `Content-Length` (podklad zkratky). */
    @Test
    fun gzipHlavickyVKtoruDarwin() {
        val gz = gzip("<a/>".encodeToByteArray(), uroven = 9)
        PosixServer { _, s ->
            s.posli(gzipHlava(gz.size))
            s.posli(gz)
        }.use { server ->
            val hlavicky = defaultHttpClient().use { k ->
                beh {
                    withTimeout(10.seconds) {
                        k.preparePost(server.url().toString()) { setBody("x") }.execute { r ->
                            assertEquals("<a/>", r.bodyAsText())
                            r.headers
                        }
                    }
                }
            }
            assertNull(hlavicky[HttpHeaders.ContentEncoding], "Content-Encoding")
            assertNull(hlavicky[HttpHeaders.ContentLength], "Content-Length")
        }
    }

    private fun gzipHlava(delka: Int) = "HTTP/1.1 200 OK\r\nContent-Encoding: gzip\r\nContent-Length: $delka\r\n\r\n"

    private fun gzipOdpoved(gz: ByteArray): SurovaOdpoved = PosixServer { _, s ->
        s.posli(gzipHlava(gz.size))
        s.posli(gz)
    }.use { server ->
        defaultHttpClient().use { k ->
            beh { withTimeout(10.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
        }
    }

    /** Kontrola, že pomocný server funguje i pro odpověď po krátké pauze (citlivost testů ticha). */
    @Test
    fun odpovedPoPauzeProjde() {
        PosixServer { _, s ->
            runBlocking { delay(200.milliseconds) }
            s.posli(odpoved("200 OK"))
        }.use { server ->
            val v = defaultHttpClient().use { k ->
                beh { withTimeoutOrNull(2.seconds) { k.posliSoapNa(server.url(), zprava, MAX_TELO_BAJTU) } }
            }
            assertEquals(SurovaOdpoved.Telo(200, null, null, "<a/>"), v)
        }
    }
}

/** Gzip přes systémovou zlib (windowBits 31 = obal gzip); úroveň 0 = uložené bloky bez komprese. */
@OptIn(ExperimentalForeignApi::class)
private fun gzip(data: ByteArray, uroven: Int): ByteArray = memScoped {
    val z = alloc<z_stream>()
    val init =
        deflateInit2_(z.ptr, uroven, Z_DEFLATED, 31, 8, Z_DEFAULT_STRATEGY, ZLIB_VERSION, sizeOf<z_stream>().toInt())
    check(init == Z_OK) { "deflateInit2: $init" }
    try {
        val max = deflateBound(z.ptr, data.size.convert()).toInt()
        val out = ByteArray(max)
        data.usePinned { vstup ->
            out.usePinned { vystup ->
                z.next_in = vstup.addressOf(0).reinterpret()
                z.avail_in = data.size.convert()
                z.next_out = vystup.addressOf(0).reinterpret()
                z.avail_out = max.convert()
                val r = deflate(z.ptr, Z_FINISH)
                check(r == Z_STREAM_END) { "deflate: $r" }
            }
        }
        out.copyOf(z.total_out.toInt())
    } finally {
        deflateEnd(z.ptr)
    }
}
