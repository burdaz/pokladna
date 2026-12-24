@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.zaloha

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSTimeZone
import platform.Foundation.resetSystemTimeZone
import platform.Foundation.setDefaultTimeZone
import platform.Foundation.systemTimeZone
import platform.Foundation.timeZoneWithName
import platform.posix.getenv
import platform.posix.setenv
import platform.posix.tzset
import platform.posix.unsetenv

// iOS: testy kontejneru běží nad **produkčními** adaptéry (docs/53 kap. 11.1).

internal actual fun kompreseProTest(): KompreseZip = KompreseZlibIos

internal actual fun shaProTest(): ProudovySha256 = Sha256CommonCrypto()

/** Pásmo procesu: proměnná `TZ` (libc) i výchozí pásmo Foundation. */
internal actual fun nastavPasmoProcesu(zona: String?): String? {
    val predchozi = getenv("TZ")?.toKString()
    if (zona == null) unsetenv("TZ") else setenv("TZ", zona, 1)
    tzset()
    NSTimeZone.resetSystemTimeZone()
    val ns = zona?.let { NSTimeZone.timeZoneWithName(it) } ?: NSTimeZone.systemTimeZone
    NSTimeZone.setDefaultTimeZone(ns)
    return predchozi
}
