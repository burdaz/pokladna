package cz.ok3nko.eet.transport

import io.ktor.client.engine.darwin.ChallengeHandler
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.OutgoingContent
import platform.Foundation.NSURLAuthenticationMethodClientCertificate
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSessionAuthChallengeCancelAuthenticationChallenge
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionConfiguration
import platform.Security.tls_protocol_version_TLSv12

/**
 * Konfigurace session Darwin pro EET (iOS, docs/19 kap. 3.3). Ktor ji aplikuje jako poslední (F9).
 * Výzvy autentizace řeší [eetVyzva] (`handleChallenge`), bez `usePreconfiguredSession`.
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

/**
 * Rozhodnutí o výzvě autentizace NSURLSession (docs/19 kap. 3.3, invariant „transport neopakuje POST“,
 * docs/17 kap. 2).
 *
 * - Výzvy vrstvy TLS → `PerformDefaultHandling`. Přicházejí při navazování spojení, kdy POST ještě
 *   neodešel, takže nemohou vést k jeho opakování:
 *   - `NSURLAuthenticationMethodServerTrust`: systémové ověření řetězce a jména serveru beze změny
 *     (žádný pinning, žádné vlastní vyhodnocení `SecTrust`, nic se nepovoluje navíc);
 *   - `NSURLAuthenticationMethodClientCertificate` (server žádá klientský certifikát TLS): pokračuje se
 *     bez něj (EET klientský certifikát TLS nepoužívá, zpráva je podepsaná v XML), validace serveru
 *     se tím nemění. Zrušení by spojení zbytečně shodilo (rozhodnutí autora, review PR 3c).
 * - Výzvy vrstvy HTTP (Basic, Digest, NTLM, Negotiate, HTMLForm, Default), neznámé metody a `null`
 *   → `CancelAuthenticationChallenge`: task skončí chybou `NSURLErrorCancelled` (-999,
 *   `DarwinHttpRequestException`), 3b z ní udělá `Nedoruceno(SIT)`.
 *
 * Důvod zrušení HTTP výzev: při `PerformDefaultHandling` (Ktor bez `handleChallenge`) CFNetwork na 401
 * s výzvou `Basic`, `Digest` nebo `Negotiate` pošle **stejný podepsaný POST podruhé** (nové spojení,
 * bez `Authorization`) a teprve pak vrátí 401. Nepomůže `URLCredentialStorage = null` ani
 * `RejectProtectionSpace`. Server EET autentizaci HTTP nepoužívá, takže zrušení nic legitimního nerozbije.
 *
 * Omezení: na samotnou výzvu `Negotiate` CFNetwork POST zopakuje **bez konzultace delegáta** – sem se
 * nedostane (test `znamaChyba401NegotiatePosilaPostDvakrat`, otevřená otázka PR 3c).
 */
internal fun rozhodniVyzvu(metoda: String?): NSURLSessionAuthChallengeDisposition =
    when (metoda) {
        NSURLAuthenticationMethodServerTrust,
        NSURLAuthenticationMethodClientCertificate,
        -> NSURLSessionAuthChallengePerformDefaultHandling
        else -> NSURLSessionAuthChallengeCancelAuthenticationChallenge
    }

/**
 * `handleChallenge` pro Darwin engine. Ktor 3.5.1 (`KtorNSURLSessionDelegate`) implementuje jen
 * task-level `URLSession:task:didReceiveChallenge:completionHandler:`; session-level výzvy (ServerTrust,
 * ClientCertificate, NTLM, Negotiate) proto NSURLSession předává sem také (Apple: bez session-level metody
 * volá task-level). Credential je vždy `null` – u `PerformDefaultHandling` se ignoruje, u zrušení nemá smysl.
 */
internal val eetVyzva: ChallengeHandler = { _, _, vyzva, dokonci ->
    dokonci(rozhodniVyzvu(vyzva.protectionSpace.authenticationMethod), null)
}

/** `ByteArrayContent` → `NSData` s `Content-Length` (`WriteChannelContent` by šel jako HTTPBodyStream chunked). */
internal actual fun jednorazoveTelo(bajty: ByteArray, typ: ContentType): OutgoingContent = ByteArrayContent(bajty, typ)

/** Ktor Darwin hlásí HTTP/1.1 natvrdo (F17) – verze nic nedokazuje. */
internal actual fun verzeProtokolu(odpoved: HttpResponse): String? = null
