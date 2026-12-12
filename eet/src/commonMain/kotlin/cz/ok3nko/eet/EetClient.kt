package cz.ok3nko.eet

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.Ocisteni
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

/** Záznam jednoho pokusu – ukládá se k tržbě (entita PokusOdeslani v zadání). */
data class Pokus(
    val uuidZpravy: String,
    val prvniZaslani: Boolean,
    val result: EetResult,
    val requestBytes: Int,
    val durationMillis: Long,
)

/**
 * Klient EET 2.0: podepíše a odešle jednu zprávu a vyhodnotí odpověď.
 *
 * Mezní doba odezvy (§ 19 ZoET) ≥ 2 s; pokladna ji nastavuje, výchozí 3 s.
 * Logika fronty a opakování (nové UUID, prvni_zaslani=false, 48 h) je nad tímto klientem.
 */
class EetClient(
    private val environment: EetEnvironment,
    signer: EetSigner,
    private val httpClient: HttpClient = defaultHttpClient(),
    private val timeoutMillis: Long = 3_000,
) {
    init {
        require(timeoutMillis >= 2_000) { "Mezní doba odezvy musí být nejméně 2 s (§ 19 ZoET)" }
    }

    private val builder = EetMessageBuilder(signer)
    private val contentType = ContentType.parse("text/xml; charset=utf-8")

    /** Odeslání tržby, jejíž `<v4:Data>` je už uložený (opakované zaslání ho nesmí měnit). */
    suspend fun odeslat(hlavicka: TrzbaHlavicka, dataElement: String): Pokus {
        val mark = TimeSource.Monotonic.markNow()
        val message = builder.build(EetXml.hlavickaAttributes(hlavicka), dataElement)
        val result: EetResult = try {
            withTimeout(timeoutMillis) {
                val response = httpClient.post(environment.endpoint) {
                    header("SOAPAction", EetXml.SOAP_ACTION)
                    setBody(TextContent(message.xml, contentType))
                }
                EetResponseParser.parse(
                    status = response.status.value,
                    body = response.bodyAsText(),
                    transactionId = response.headers["X-Global-Transaction-Id"],
                )
            }
        } catch (e: TimeoutCancellationException) {
            EetResult.Nedoruceno(
                duvod = DuvodNedoruceni.TIMEOUT,
                popis = "Překročena mezní doba odezvy $timeoutMillis ms",
                httpStatus = null,
                transactionId = null,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // EetResponseParser.parse výjimku nevyhodí – sem patří jen chyby sítě a transportu.
            EetResult.Nedoruceno(
                duvod = DuvodNedoruceni.SIT,
                popis = Ocisteni.text("${e::class.simpleName}: ${e.message.orEmpty()}", Ocisteni.LIMIT_POPIS),
                httpStatus = null,
                transactionId = null,
            )
        }
        return Pokus(
            uuidZpravy = message.uuidZpravy,
            prvniZaslani = hlavicka.prvniZaslani,
            result = result,
            requestBytes = message.bytes.size,
            durationMillis = mark.elapsedNow().inWholeMilliseconds,
        )
    }

    suspend fun odeslat(hlavicka: TrzbaHlavicka, data: TrzbaData): Pokus =
        odeslat(hlavicka, EetXml.dataElement(EetXml.dataAttributes(data)))
}

/** HTTP klient s platformním enginem (OkHttp na Androidu/JVM, Darwin na iOS). */
expect fun defaultHttpClient(): HttpClient

/** Aktuální čas v sekundách od epochy. */
expect fun epochSecondsNow(): Long
