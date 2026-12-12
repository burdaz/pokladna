package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.crypto.PuvodChyby
import cz.ok3nko.eet.xml.Ocisteni

/**
 * Typy, u kterých se smí převzít `message` (rozhoduje `simpleName`): jejich text nese jen host, adresu
 * nebo druh timeoutu, nikdy obsah požadavku (docs/20 kap. 3.2, B7).
 */
private val POVOLENE_ZPRAVY = setOf(
    "UnknownHostException",
    "ConnectException",
    "NoRouteToHostException",
    "SocketTimeoutException",
)

/**
 * Text chyby sítě pro `Nedoruceno(SIT)` (B7, B11): `simpleName` řetězce příčin (max. 3, maska),
 * `message` jen u typů z [POVOLENE_ZPRAVY], u Darwinu doména a kód `NSError`; vše přes `Ocisteni.text(…, 200)`.
 */
internal fun popisSite(e: Throwable): String {
    val retez = PuvodChyby.retez(e)
    val detail = retez.firstNotNullOfOrNull { popisPlatformniChyby(it) }
        ?: retez.firstOrNull { it::class.simpleName in POVOLENE_ZPRAVY }?.message
    val zaklad = PuvodChyby.z(e)
    return Ocisteni.text(if (detail.isNullOrBlank()) zaklad else "$zaklad: $detail", Ocisteni.LIMIT_POPIS)
}

/** Bezpečný detail platformní výjimky (iOS: doména a kód `NSError` z `DarwinHttpRequestException`), jinak null. */
internal expect fun popisPlatformniChyby(e: Throwable): String?
