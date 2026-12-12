package cz.ok3nko.eet.transport

import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent

/**
 * Tělo požadavku podle enginu (docs/19 kap. 3.4), vždy se známou délkou (`Content-Length`, ne chunked).
 *
 * OkHttp: jednorázové (`isOneShot`) – OkHttp jinak POST zopakuje při 503 + `Retry-After: 0` (F18).
 * Darwin: `ByteArrayContent` → `NSData` (stream by šel chunked).
 */
internal expect fun jednorazoveTelo(bajty: ByteArray, typ: ContentType): OutgoingContent

/** Verze protokolu odpovědi; null tam, kde ji engine nehlásí spolehlivě (Darwin, F17). */
internal expect fun verzeProtokolu(odpoved: HttpResponse): String?
