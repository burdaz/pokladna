package cz.ok3nko.eet.transport

import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import okhttp3.Authenticator
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.util.concurrent.TimeUnit

/**
 * Konfigurace OkHttp pro EET (Android a JVM, docs/19 kap. 3.3). Volá se v `engine { config { } }`,
 * které Ktor řetězí za své výchozí nastavení (F1); `preconfigured` se nepoužívá (F2).
 *
 * NIKDY: vlastní továrna TLS socketů, ověřovač jména hostitele, pinning, vlastní DNS, interceptory
 * (hlídá tools/ci/kontrola-site.sh, S3).
 */
internal fun OkHttpClient.Builder.eetOkHttp(): OkHttpClient.Builder = apply {
    followRedirects(false)
    followSslRedirects(false)
    retryOnConnectionFailure(false) // F1; 408 a obnova spojení
    authenticator(Authenticator.NONE) // 401 bez follow-up (F18)
    proxyAuthenticator(Authenticator.NONE) // 407 bez follow-up
    protocols(listOf(Protocol.HTTP_1_1))
    connectionSpecs(listOf(ConnectionSpec.MODERN_TLS)) // TLS 1.2+, bez cleartext
    connectTimeout(POJISTKA_MS, TimeUnit.MILLISECONDS)
    readTimeout(POJISTKA_MS, TimeUnit.MILLISECONDS)
    writeTimeout(POJISTKA_MS, TimeUnit.MILLISECONDS)
    callTimeout(POJISTKA_MS, TimeUnit.MILLISECONDS)
    connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS)) // bez reuse: nové spojení, nový DNS dotaz (O4)
    fastFallback(true) // víc IP z DNS (výchozí, výslovně)
    cache(null)
    cookieJar(CookieJar.NO_COOKIES)
}

/** `WriteChannelContent` se známou délkou → Ktor `StreamRequestBody` (`isOneShot = true`) s `Content-Length`. */
internal actual fun jednorazoveTelo(bajty: ByteArray, typ: ContentType): OutgoingContent =
    object : OutgoingContent.WriteChannelContent() {
        override val contentType: ContentType = typ
        override val contentLength: Long = bajty.size.toLong()
        override suspend fun writeTo(channel: ByteWriteChannel) {
            channel.writeFully(bajty)
        }
    }

internal actual fun verzeProtokolu(odpoved: HttpResponse): String? = odpoved.version.toString()
