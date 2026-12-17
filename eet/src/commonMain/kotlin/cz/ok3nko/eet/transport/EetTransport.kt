package cz.ok3nko.eet.transport

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable

// Transport EET (docs/19, PR 3c): konfigurace HTTP klienta, jeden POST bez opakování, limit těla odpovědi.

/** Největší tělo odpovědi v bajtech (po dekompresi); parser 3a odmítá > 65 536 znaků (obrana do hloubky). */
internal const val MAX_TELO_BAJTU = 65_536

/** Horní mez mezní doby odezvy (3b `require`, `core`, Nastavení – docs/19 O6). */
const val MAX_MEZNI_DOBA_MS = 20_000L

/** Pojistka enginu (connect, read, write, call / request, resource); vždy > [MAX_MEZNI_DOBA_MS]. */
internal const val POJISTKA_MS = 30_000L

/** Pojistka pro Darwin v sekundách (= [POJISTKA_MS]). */
internal const val POJISTKA_S = 30.0

/** Ořez `X-Global-Transaction-Id` v transportu; očištění a zkrácení na 64 znaků (3a) dělá 3b. */
internal const val MAX_TRANSACTION_ID = 128

/**
 * Brána ostrého provozu B-2 (docs/19 kap. 3.7, docs/37 kap. 13): do produkce jen s ověřením podpisu odpovědi FS
 * (`OvereniOdpovediFs`). Otevřená fází 5 spolu s `PolitikaProstredi.OSTRY_PROVOZ_CORE` v `core`; `false` zavře
 * produkci znovu ve všech třech vrstvách (transport, odesílač, `core`).
 */
const val OVERENI_PODPISU_ODPOVEDI = true

/** Predikát brány B-2 s výslovnou hodnotou konstanty – jen pro [branaB2Otevrena] a testy zavřené brány. */
internal fun branaB2OtevrenaPro(prostredi: EetEnvironment, overeniPodpisu: Boolean): Boolean =
    prostredi != EetEnvironment.PRODUKCE || overeniPodpisu

/** Brána B-2 (transport a odesílač): PLAYGROUND vždy, PRODUKCE jen s [OVERENI_PODPISU_ODPOVEDI]. */
internal fun branaB2Otevrena(prostredi: EetEnvironment): Boolean =
    branaB2OtevrenaPro(prostredi, OVERENI_PODPISU_ODPOVEDI)

private const val HLAVICKA_TRANSACTION_ID = "X-Global-Transaction-Id"
private val TYP_SOAP = ContentType.parse("text/xml; charset=utf-8")
private val BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

/** Společný základ klienta EET pro všechny enginy: bez přesměrování, 4xx/5xx nejsou výjimka, žádné pluginy. */
internal fun HttpClientConfig<*>.eetZaklad() {
    followRedirects = false // odinstaluje HttpRedirect
    expectSuccess = false // 4xx/5xx vyhodnotí parser (docs/18 kap. 3.7)
    // žádné install(...)
}

/** Syrová odpověď jednoho POST; do `EetResult` ji mapuje 3b (docs/19 kap. 3.4). */
internal sealed interface SurovaOdpoved {
    val status: Int

    /** První hodnota `X-Global-Transaction-Id`, oříznutá na [MAX_TRANSACTION_ID]; neočištěná. */
    val transactionId: String?

    /** "HTTP/1.1" / "HTTP/2.0" jen z OkHttp; na iOS null (Ktor Darwin hlásí verzi natvrdo). */
    val verze: String?

    /** Tělo dočtené do konce, platné UTF-8 bez BOM; u 3xx prázdné (tělo se nečte). */
    data class Telo(
        override val status: Int,
        override val transactionId: String?,
        override val verze: String?,
        val text: String,
    ) : SurovaOdpoved {
        // Bez obsahu těla (EIČ, částky): toString se může dostat do logu.
        override fun toString() = "Telo(status=$status, ${text.length} znaků)"
    }

    /** Tělo delší než limit (nebo `Content-Length` nad limitem); čtení ukončeno. */
    data class PrilisVelke(
        override val status: Int,
        override val transactionId: String?,
        override val verze: String?,
    ) : SurovaOdpoved

    /** Tělo není platné UTF-8. */
    data class NeplatneKodovani(
        override val status: Int,
        override val transactionId: String?,
        override val verze: String?,
    ) : SurovaOdpoved
}

/**
 * Jeden POST podepsané zprávy do prostředí [prostredi] bez opakování a bez přesměrování.
 *
 * Brána ostrého provozu ([branaB2Otevrena]): [EetEnvironment.PRODUKCE] by vyhodila [IllegalStateException] před
 * jakýmkoli spojením, kdyby [OVERENI_PODPISU_ODPOVEDI] byla false (3b a `core` ji musí odmítnout už dřív).
 * Výjimky sítě propouští, `CancellationException` beze změny; mezní dobu hlídá volající (`withTimeoutOrNull`).
 *
 * Vstupy [posliSoapNa] jsou v produkci jen konstanty (URL z [EetEnvironment.endpoint], [MAX_TELO_BAJTU],
 * [EetXml.SOAP_ACTION]). Jejich `require`, `Url` a hlavičky běží až uvnitř výměny (stejně jako líné sestavení
 * klienta enginu, např. `eetOkHttp()`), takže selhání by v 3b skončilo jako `SIT` (F10, docs/20 kap. 0.0d) –
 * proto je hlídá test konstant (`TransportTest`) a testy enginů. Totéž platí pro `check` brány B-2 výše:
 * je to 3. vrstva, při zavřené bráně nedosažitelná; kdyby se k ní došlo, skončí `SIT` bez spojení (nic neodejde).
 */
internal suspend fun HttpClient.posliSoap(
    prostredi: EetEnvironment,
    telo: ByteArray,
    maxBajtu: Int = MAX_TELO_BAJTU,
): SurovaOdpoved {
    check(branaB2Otevrena(prostredi)) {
        "Produkce je zablokovaná, dokud se neověřuje podpis odpovědi FS (docs/19 kap. 3.7)"
    }
    return posliSoapNa(Url(prostredi.endpoint), telo, maxBajtu) // https a host plynou z enumu
}

/**
 * Jen pro [posliSoap] a testy (lokální server přes http). V produkci jen konstantní vstupy (viz [posliSoap]):
 * `require` i chyba `Url`/hlavičky by v odesílači skončily jako `SIT`, ne jako chyba programu.
 */
internal suspend fun HttpClient.posliSoapNa(url: Url, telo: ByteArray, maxBajtu: Int): SurovaOdpoved {
    require(maxBajtu in 1 until Int.MAX_VALUE) { "maxBajtu mimo rozsah" }
    return try {
        preparePost {
            url(url)
            header("SOAPAction", EetXml.SOAP_ACTION)
            setBody(jednorazoveTelo(telo, TYP_SOAP))
        }.execute { r ->
            val status = r.status.value
            val transactionId = r.headers[HLAVICKA_TRANSACTION_ID]?.take(MAX_TRANSACTION_ID)
            val verze = verzeProtokolu(r)
            // Předčasné ukončení jen výjimkou: zruší call / task (normální návrat by čekal na writer).
            if (status in 300..399) throw Ukonceno(SurovaOdpoved.Telo(status, transactionId, verze, ""))
            val delka = r.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            val kodovani = r.headers[HttpHeaders.ContentEncoding]
            val bezKomprese = kodovani == null || kodovani.equals("identity", ignoreCase = true)
            if (delka != null && delka > maxBajtu && bezKomprese) {
                throw Ukonceno(SurovaOdpoved.PrilisVelke(status, transactionId, verze))
            }
            val bajty = r.bodyAsChannel().prectiNejvys(maxBajtu + 1)
            if (bajty.size > maxBajtu) throw Ukonceno(SurovaOdpoved.PrilisVelke(status, transactionId, verze))
            val text = dekodujUtf8(bajty)
            if (text == null) {
                SurovaOdpoved.NeplatneKodovani(status, transactionId, verze)
            } else {
                SurovaOdpoved.Telo(status, transactionId, verze, text)
            }
        }
    } catch (u: Ukonceno) {
        u.vysledek
    }
}

/**
 * Přečte nejvýš [max] bajtů: skončí koncem proudu, nebo hned po naplnění [max] bajtů (dál už nečeká).
 *
 * Ne Ktor `readRemaining(max)`: padne-li limit na hranici bloku (buffer prázdný), ještě volá `awaitContent()`
 * a čeká na další bajt nebo konec proudu. Server, který po těle mlčí a spojení nezavře, by tak místo rychlého
 * `PrilisVelke` nechal vypršet mezní dobu volajícího nebo pojistku enginu (na Darwinu k tomu nestabilně vede
 * i souběh v getteru `readBuffer`, kvůli kterému `readRemaining` přepočítá zbytek pod nulu).
 * docs/19 kap. 3.4: `PrilisVelke` rychle.
 *
 * Kanál zavřený s chybou (přerušené spojení uprostřed těla) vyhodí její příčinu, nevrátí useknuté tělo:
 * `readAvailable` vrací -1 i při `closedCause` a výjimku sám nevyhodí.
 */
internal suspend fun ByteReadChannel.prectiNejvys(max: Int): ByteArray {
    val pole = ByteArray(max)
    var n = 0
    while (n < max) {
        // -1 = konec proudu; jinak čeká na ≥ 1 bajt (0 při souběhu je neškodné, další volání znovu čeká).
        val precteno = readAvailable(pole, n, max - n)
        if (precteno < 0) {
            closedCause?.let { throw it }
            break
        }
        n += precteno
    }
    return if (n == max) pole else pole.copyOf(n)
}

/** Striktní UTF-8 (neplatná sekvence, osamocený surrogát, overlong → null); úvodní BOM se odstraní. */
internal fun dekodujUtf8(bajty: ByteArray): String? {
    val zacatek = if (bajty.size >= BOM.size && (0 until BOM.size).all { bajty[it] == BOM[it] }) BOM.size else 0
    return try {
        bajty.decodeToString(zacatek, bajty.size, throwOnInvalidSequence = true)
    } catch (@Suppress("SwallowedException") _: CharacterCodingException) {
        // neplatné UTF-8 = null (viz KDoc)
        null
    }
}

/**
 * Pluginy, které klient EET nesmí mít (opakování, přesměrování, timeout, cookies, cache, výchozí požadavek).
 * Nezachytí `Logging`, `ContentEncoding` ani interceptory (docs/19 kap. 3.6); spolehlivá ochrana je API bez `HttpClient`.
 */
internal fun HttpClient.zakazanePluginy(): List<String> = buildList {
    if (pluginOrNull(HttpRequestRetry) != null) add("HttpRequestRetry")
    if (pluginOrNull(HttpRedirect) != null) add("HttpRedirect")
    if (pluginOrNull(HttpTimeout) != null) add("HttpTimeout")
    if (pluginOrNull(HttpCookies) != null) add("HttpCookies")
    if (pluginOrNull(HttpCache) != null) add("HttpCache")
    if (pluginOrNull(DefaultRequest) != null) add("DefaultRequest")
}

/** Interní předčasné ukončení `execute { }` s hotovým výsledkem (docs/19 kap. 3.4, F19). */
private class Ukonceno(val vysledek: SurovaOdpoved) : Exception()
