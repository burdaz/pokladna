@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.platnost

import cz.ok3nko.pokladna.prostredi.InstalaceIos
import cz.ok3nko.pokladna.prostredi.PlatnostBuildu
import cz.ok3nko.pokladna.prostredi.jeTestFlight
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSBundle
import platform.Foundation.NSNumber

/** Klíč `Info.plist`: čas sestavení v s od epochy (celé číslo; zapisuje ho Xcode při sestavení Release). */
private const val KLIC_SESTAVENO = "PokladnaSestavenoS"

/** Typy `objCType` čísel, která nejsou celá (bool, float, double): `c`/`B`, `f`, `d`. */
private val NECELE_TYPY = setOf("c", "B", "f", "d")

/**
 * Hodnota klíče `PokladnaSestavenoS` → čas sestavení: jen celé kladné číslo (`NSNumber`), jinak `null` (chybí,
 * řetězec, 0, záporné, bool, necelé číslo, NaN). Kotlin `Long`/`Int` (pro případ, že je most rozbalí) platí stejně.
 */
internal fun sestavenoZHodnoty(hodnota: Any?): Long? {
    val cislo: Long? = when (hodnota) {
        is NSNumber -> {
            val typ = hodnota.objCType?.toKString()
            if (typ == null || typ in NECELE_TYPY) null else hodnota.longLongValue
        }

        is Long -> hodnota

        is Int -> hodnota.toLong()

        else -> null
    }
    return cislo?.takeIf { it > 0 }
}

/**
 * Platnost buildu pro iOS: jen v TestFlightu ([jeTestFlight]) a s platným klíčem sestavení; jinak `null`.
 * Čte `NSBundle.mainBundle` (`appStoreReceiptURL`: jen název v cestě, soubor se nečte).
 */
internal fun zjistiPlatnostBuildu(instalace: InstalaceIos): PlatnostBuildu? =
    zjistiPlatnostBuildu(instalace, ::posledniCastCestyUctenky, ::cteniSestaveno)

internal fun zjistiPlatnostBuildu(
    instalace: InstalaceIos,
    posledniCastCesty: () -> String?,
    sestaveno: () -> Any?,
): PlatnostBuildu? = runCatching {
    if (!jeTestFlight(instalace, posledniCastCesty())) return@runCatching null
    sestavenoZHodnoty(sestaveno())?.let { PlatnostBuildu.zSestaveni(it) }
}.getOrNull()

private fun posledniCastCestyUctenky(): String? = NSBundle.mainBundle.appStoreReceiptURL?.lastPathComponent

private fun cteniSestaveno(): Any? = NSBundle.mainBundle.objectForInfoDictionaryKey(KLIC_SESTAVENO)
