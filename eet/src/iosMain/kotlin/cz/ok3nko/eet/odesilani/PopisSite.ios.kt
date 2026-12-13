package cz.ok3nko.eet.odesilani

import io.ktor.client.engine.darwin.DarwinHttpRequestException

/**
 * Darwin: jen doména a kód `NSError` (např. `NSURLErrorDomain -999` po zrušené HTTP výzvě 401, 3c),
 * bez `userInfo` a `localizedDescription` (mohou nést URL a text serveru).
 */
internal actual fun popisPlatformniChyby(e: Throwable): String? =
    (e as? DarwinHttpRequestException)?.origin?.let { "${it.domain} ${it.code}" }
