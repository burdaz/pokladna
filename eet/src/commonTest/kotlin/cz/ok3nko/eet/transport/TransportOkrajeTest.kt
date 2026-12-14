package cz.ok3nko.eet.transport

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.WriterJob
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Okrajové případy `posliSoapNa` nad MockEngine (doplněk k T1–T9, docs/19 kap. 3.4); JVM i iOS simulátor. */
@OptIn(DelicateCoroutinesApi::class)
class TransportOkrajeTest {

    private val url = Url("https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4")
    private val zprava = "<soap:Envelope/>".encodeToByteArray()

    private class Citac {
        @Volatile var volani = 0

        @Volatile var zapsano = 0L
    }

    private fun test(blok: suspend CoroutineScope.() -> Unit) = runTest {
        withContext(Dispatchers.Default) { blok() }
    }

    private fun klient(
        citac: Citac = Citac(),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) = HttpClient(
        MockEngine { request ->
            citac.volani++
            handler(request)
        },
    ) { eetZaklad() }

    private fun MockRequestHandleScope.odpoved(
        telo: ByteArray,
        status: HttpStatusCode = HttpStatusCode.OK,
        vararg h: Pair<String, String>,
    ) = respond(ByteReadChannel(telo), status, headersOf(*h.map { it.first to listOf(it.second) }.toTypedArray()))

    private fun nekonecneTelo(citac: Citac): WriterJob = GlobalScope.writer(Dispatchers.Default) {
        val blok = ByteArray(8192) { 'a'.code.toByte() }
        while (true) {
            channel.writeFully(blok)
            channel.flush()
            citac.zapsano += blok.size
        }
    }

    private fun hex(b: ByteArray) = b.joinToString(" ") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private fun bajty(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    /** Hranice rozsahu 3xx: 299 a 400 se čtou, 300 a 399 ne (nekonečné tělo by jinak dalo PrilisVelke). */
    @Test
    fun hraniceRozsahuPresmerovani() = test {
        for (kod in listOf(300, 304, 399)) {
            val nekonecne = Citac()
            val writer = nekonecneTelo(nekonecne)
            try {
                val citac = Citac()
                val v = klient(citac) {
                    respond(writer.channel, HttpStatusCode.fromValue(kod))
                }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
                assertIs<SurovaOdpoved.Telo>(v, "$kod")
                assertEquals(kod, v.status)
                assertEquals("", v.text, "$kod")
                assertEquals(1, citac.volani)
            } finally {
                writer.job.cancel()
            }
        }
        for (kod in listOf(299, 400)) {
            val v = klient {
                odpoved("<a/>".encodeToByteArray(), HttpStatusCode.fromValue(kod))
            }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertEquals(SurovaOdpoved.Telo(kod, null, v.verze, "<a/>"), v, "$kod")
        }
    }

    /** Neplatné UTF-8 nad rámec T4: useknutá sekvence na konci, nad U+10FFFF, 5bajtová, FF, CESU-8 pár, BOM + chyba. */
    @Test
    fun dalsiNeplatneUtf8() = test {
        val vadne = listOf(
            bajty(0xE2, 0x82), // useknuté € na konci těla
            bajty(0xF0, 0x9F, 0x90), // useknutý 4bajtový znak
            bajty(0xF4, 0x90, 0x80, 0x80), // U+110000
            bajty(0xF8, 0x88, 0x80, 0x80, 0x80), // 5bajtová forma
            bajty(0xFF),
            bajty(0xFE),
            bajty(0xED, 0xB0, 0x80), // osamocený dolní surrogát U+DC00
            bajty(0xED, 0xA0, 0xBD, 0xED, 0xB2, 0xA9), // CESU-8 pár místo 4bajtového znaku
            bajty(0xE0, 0x80, 0xAF), // overlong 3bajtový '/'
            bajty(0xF0, 0x80, 0x80, 0xAF), // overlong 4bajtový '/'
            bajty(0xC1, 0xBF), // overlong
        )
        for (v in vadne) {
            for (telo in listOf(
                "<a>".encodeToByteArray() + v,
                v + "</a>".encodeToByteArray(),
                bajty(0xEF, 0xBB, 0xBF) + v,
            )) {
                val vysledek = klient { odpoved(telo) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
                assertIs<SurovaOdpoved.NeplatneKodovani>(vysledek, hex(telo))
                assertNull(dekodujUtf8(telo), hex(telo))
            }
        }
        // Kontrola citlivosti: hraniční platné znaky projdou.
        val platne =
            bajty(0xF4, 0x8F, 0xBF, 0xBF) + bajty(0xEE, 0x80, 0x80) + bajty(0xED, 0x9F, 0xBF) + bajty(0xC2, 0x80)
        assertEquals("􏿿퟿\u0080", dekodujUtf8(platne))
        val ok = klient { odpoved(platne) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(ok)
    }

    /** Limit se počítá v bajtech, ne ve znacích: 65 536 B z dvoubajtových znaků je Telo s 32 768 znaky, o bajt víc PrilisVelke. */
    @Test
    fun limitVBajtechNeVeZnacich() = test {
        val presne = "č".repeat(MAX_TELO_BAJTU / 2).encodeToByteArray()
        assertEquals(MAX_TELO_BAJTU, presne.size)
        val v = klient { odpoved(presne) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(v)
        assertEquals(MAX_TELO_BAJTU / 2, v.text.length)

        val navic = klient { odpoved(presne + bajty('x'.code)) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.PrilisVelke>(navic)

        // 65 536 B s BOM: BOM se počítá do limitu (čte se max + 1 bajtů syrového těla).
        val sBom = bajty(0xEF, 0xBB, 0xBF) + ByteArray(MAX_TELO_BAJTU - 3) { 'x'.code.toByte() }
        assertIs<SurovaOdpoved.Telo>(klient { odpoved(sBom) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU))
        assertIs<SurovaOdpoved.PrilisVelke>(
            klient {
                odpoved(sBom + bajty('x'.code))
            }.posliSoapNa(url, zprava, MAX_TELO_BAJTU),
        )
    }

    /**
     * Tělo nad limitem a pak ticho bez zavření spojení → `PrilisVelke`, ne čekání na mezní dobu či pojistku.
     * Zaseknutí Ktor `readRemaining(max + 1)` deterministicky vyvolá jen délka limit + 1 jedním `flush()`
     * (limit na hranici bloku → čekal na další data, MockEngine nemá pojistku, visel by donekonečna);
     * limit + 2 a 70 KiB jsou regresní pokrytí. Timeout 5 s jen kvůli studené JVM a vytíženému CI.
     * Hranici (přesně limit a konec proudu → `Telo`) kontroluje [limitVBajtechNeVeZnacich].
     */
    @Test
    fun nadLimitemATichoVratiPrilisVelkeHned() = test {
        for (delka in listOf(MAX_TELO_BAJTU + 1, MAX_TELO_BAJTU + 2, 70 * 1024)) {
            val kanal = ByteChannel()
            kanal.writeFully(ByteArray(delka) { 'x'.code.toByte() })
            kanal.flush() // kanál se nezavírá: server mlčí a spojení drží
            try {
                val v = withTimeoutOrNull(5.seconds) {
                    klient { respond(kanal, HttpStatusCode.OK) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
                }
                assertIs<SurovaOdpoved.PrilisVelke>(v, "délka $delka")
                assertEquals(SurovaOdpoved.PrilisVelke(200, null, v.verze), v, "délka $delka")
            } finally {
                kanal.cancel(null)
            }
        }
    }

    /**
     * Spojení přerušené uprostřed těla (kanál zavřený s chybou) → výjimka sítě, ne useknuté `Telo`.
     * Přes MockEngine závisí na souběhu kopie v `DefaultTransform`, proto i přímo nad [prectiNejvys]:
     * `readAvailable` u kanálu s `closedCause` vrátí -1 bez výjimky (nález bezpecaka a oponenta).
     */
    @Test
    fun preruseniUprostredTelaVyhodiVyjimku() = test {
        for (primo in listOf(true, false)) {
            val kanal = ByteChannel()
            kanal.writeFully("<a>část".encodeToByteArray())
            kanal.flush()
            kanal.cancel(PreruseneSpojeni())
            val chyba = assertFailsWith<Throwable>("přímo=$primo") {
                if (primo) {
                    kanal.prectiNejvys(MAX_TELO_BAJTU + 1)
                } else {
                    klient { respond(kanal, HttpStatusCode.OK) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
                }
            }
            assertTrue(generateSequence(chyba) { it.cause }.any { it is PreruseneSpojeni }, "přímo=$primo: $chyba")
        }
    }

    private class PreruseneSpojeni : Exception("přerušené spojení")

    /** Prázdné tělo, neplatný a záporný `Content-Length`: čte se tělo, nespadne. */
    @Test
    fun prazdneTeloANeplatnaDelka() = test {
        val prazdne = klient { odpoved(ByteArray(0)) }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertEquals(SurovaOdpoved.Telo(200, null, prazdne.verze, ""), prazdne)
        for (delka in listOf("abc", "-1", "", "99999999999999999999999")) {
            val v = klient {
                odpoved("<a/>".encodeToByteArray(), HttpStatusCode.OK, HttpHeaders.ContentLength to delka)
            }
                .posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertIs<SurovaOdpoved.Telo>(v, "Content-Length: $delka")
            assertEquals("<a/>", v.text)
        }
        // Content-Length přesně na limitu se čte (zkratka jen při > limit).
        val hranice = klient {
            odpoved(
                "<a/>".encodeToByteArray(),
                HttpStatusCode.OK,
                HttpHeaders.ContentLength to MAX_TELO_BAJTU.toString(),
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.Telo>(hranice)
        // Kódování jiné než identity (i velkými písmeny IDENTITY = bez komprese) .
        val velka = klient {
            odpoved(
                "<a/>".encodeToByteArray(),
                HttpStatusCode.OK,
                HttpHeaders.ContentLength to "70000",
                HttpHeaders.ContentEncoding to "IDENTITY",
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.PrilisVelke>(velka)
    }

    /** `transactionId`: 128 znaků beze změny, 129 → 128, více hodnot → první, chybějící → null; PrilisVelke ho nese také. */
    @Test
    fun transactionIdHranice() = test {
        for ((hodnota, ocekavano) in listOf("A".repeat(128) to "A".repeat(128), "B".repeat(129) to "B".repeat(128))) {
            val v = klient {
                odpoved("<a/>".encodeToByteArray(), HttpStatusCode.OK, "X-Global-Transaction-Id" to hodnota)
            }
                .posliSoapNa(url, zprava, MAX_TELO_BAJTU)
            assertEquals(ocekavano, v.transactionId)
        }
        val vice = klient {
            respond(
                ByteReadChannel("<a/>"),
                HttpStatusCode.OK,
                headersOf("X-Global-Transaction-Id", listOf("prvni", "druhe")),
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertEquals("prvni", vice.transactionId)

        val velke = klient {
            odpoved(
                ByteArray(MAX_TELO_BAJTU + 1) { 'x'.code.toByte() },
                HttpStatusCode.BadGateway,
                "x-global-transaction-id" to "id-1",
            )
        }.posliSoapNa(url, zprava, MAX_TELO_BAJTU)
        assertIs<SurovaOdpoved.PrilisVelke>(velke)
        assertEquals(502, velke.status)
        assertEquals("id-1", velke.transactionId) // hlavičky HTTP jsou bez ohledu na velikost písmen
    }

    /**
     * Mezní doba (3b: `withTimeoutOrNull` kolem `posliSoap`): zrušení projde ven jako null, interní
     * ukončení (`Ukonceno`) ho nesmí spolknout. (a) engine neodpoví, (b) tělo se zasekne pod limitem.
     */
    @Test
    fun mezniDobaVratiNull() = test {
        val bezOdpovedi = klient { awaitCancellation() }
        val mark = TimeSource.Monotonic.markNow()
        assertNull(withTimeoutOrNull(300.milliseconds) { bezOdpovedi.posliSoapNa(url, zprava, MAX_TELO_BAJTU) })
        assertTrue(mark.elapsedNow() < 2.seconds)

        val zaseknute = GlobalScope.writer(Dispatchers.Default) {
            channel.writeFully("<a>část".encodeToByteArray())
            channel.flush()
            awaitCancellation()
        }
        try {
            val k = klient { respond(zaseknute.channel, HttpStatusCode.OK) }
            val mark2 = TimeSource.Monotonic.markNow()
            assertNull(withTimeoutOrNull(300.milliseconds) { k.posliSoapNa(url, zprava, MAX_TELO_BAJTU) })
            assertTrue(mark2.elapsedNow() < 2.seconds)
        } finally {
            zaseknute.job.cancel()
        }
    }

    /** `maxBajtu` mimo rozsah je chyba programátora, ne síťová chyba (před jakýmkoli spojením). */
    @Test
    fun maxBajtuMimoRozsah() = test {
        val citac = Citac()
        val k = klient(citac) { odpoved("<a/>".encodeToByteArray()) }
        for (max in listOf(0, -1, Int.MAX_VALUE)) {
            assertFailsWith<IllegalArgumentException>("max=$max") { k.posliSoapNa(url, zprava, max) }
        }
        assertEquals(0, citac.volani)
        // Malý vlastní limit platí stejně (hranice max / max + 1).
        assertIs<SurovaOdpoved.Telo>(klient { odpoved("<a/>".encodeToByteArray()) }.posliSoapNa(url, zprava, 4))
        assertIs<SurovaOdpoved.PrilisVelke>(klient { odpoved("<ab/>".encodeToByteArray()) }.posliSoapNa(url, zprava, 4))
    }

    /** `toString` žádné varianty neobsahuje tělo; `PrilisVelke` a `NeplatneKodovani` tělo vůbec nenesou. */
    @Test
    fun toStringBezTela() {
        val t = SurovaOdpoved.Telo(200, "id", "HTTP/1.1", "<eic>CZ00000019</eic><celk>34113.00</celk>")
        val s = t.toString()
        assertTrue("CZ00000019" !in s && "34113" !in s && "eic" !in s, s)
        assertTrue("200" in s, s) // status v logu zůstává
    }
}
