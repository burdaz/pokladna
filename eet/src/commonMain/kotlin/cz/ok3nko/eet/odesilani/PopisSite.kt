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
 * `message` jen u typů z [POVOLENE_ZPRAVY] (bez lokální adresy, [bezLokalniAdresy]), u Darwinu doména a kód
 * `NSError`; vše přes `Ocisteni.text(…, 200)`.
 */
internal fun popisSite(e: Throwable): String {
    val retez = PuvodChyby.retez(e)
    val detail = retez.firstNotNullOfOrNull { popisPlatformniChyby(it) }
        ?: retez.firstOrNull { it::class.simpleName in POVOLENE_ZPRAVY }?.message?.let(::bezLokalniAdresy)
    val zaklad = PuvodChyby.z(e)
    return Ocisteni.text(if (detail.isNullOrBlank()) zaklad else "$zaklad: $detail", Ocisteni.LIMIT_POPIS)
}

/** Oddělovač lokální adresy; libovolné bílé znaky a velikost písmen kvůli robustnosti. */
private val OD_LOKALNI = Regex("""\sfrom\s""", RegexOption.IGNORE_CASE)

/**
 * Odřízne text od `" from "` dál. Android (libcore) píše u `ConnectException` / `SocketTimeoutException`
 * `failed to connect to host/1.2.3.4 (port 443) from /192.168.1.5 (port 43210) after 10000ms: …` –
 * za `from` je lokální IP a port zařízení (osobní údaj, B7). Adresa serveru před `from` zůstává.
 * Zvoleno oříznutí místo maskování adres: nezávisí na tvaru IPv4/IPv6 ani na zbytku textu (errno se ztratí,
 * druh chyby nese `simpleName`).
 */
internal fun bezLokalniAdresy(zprava: String): String =
    OD_LOKALNI.find(zprava)?.let { zprava.substring(0, it.range.first) } ?: zprava

/** Bezpečný detail platformní výjimky (iOS: doména a kód `NSError` z `DarwinHttpRequestException`), jinak null. */
internal expect fun popisPlatformniChyby(e: Throwable): String?
