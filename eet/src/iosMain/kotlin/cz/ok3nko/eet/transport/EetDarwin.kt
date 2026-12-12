package cz.ok3nko.eet.transport

import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.OutgoingContent
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSessionConfiguration
import platform.Security.tls_protocol_version_TLSv12

/**
 * Konfigurace session Darwin pro EET (iOS, docs/19 kap. 3.3). Ktor ji aplikuje jako poslední (F9).
 * Bez `handleChallenge` (systémová validace TLS), bez `usePreconfiguredSession`.
 */
internal fun NSURLSessionConfiguration.eetDarwin() {
    URLCache = null
    requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData
    HTTPCookieStorage = null
    HTTPShouldSetCookies = false
    URLCredentialStorage = null
    timeoutIntervalForRequest = POJISTKA_S
    timeoutIntervalForResource = POJISTKA_S
    waitsForConnectivity = false
    allowsCellularAccess = true
    allowsExpensiveNetworkAccess = true
    allowsConstrainedNetworkAccess = true
    TLSMinimumSupportedProtocolVersion = tls_protocol_version_TLSv12
    HTTPShouldUsePipelining = false
    // HTTPMaximumConnectionsPerHost: výchozí (O9) – 1 by serializovalo první pokus prodeje za dosláním
}

/** `ByteArrayContent` → `NSData` s `Content-Length` (`WriteChannelContent` by šel jako HTTPBodyStream chunked). */
internal actual fun jednorazoveTelo(bajty: ByteArray, typ: ContentType): OutgoingContent = ByteArrayContent(bajty, typ)

/** Ktor Darwin hlásí HTTP/1.1 natvrdo (F17) – verze nic nedokazuje. */
internal actual fun verzeProtokolu(odpoved: HttpResponse): String? = null
