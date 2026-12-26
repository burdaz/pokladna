@file:OptIn(ExperimentalNativeApi::class)

package cz.ok3nko.pokladna.prostredi

import platform.Foundation.NSBundle
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

/**
 * Adaptér pojistky prostředí (docs/27 kap. 2.3): typ Kotlin binárky (`Platform.isDebugBinary`; KGP ho
 * u frameworku volí nejdřív podle `CONFIGURATION` z Xcode), ID = `NSBundle.mainBundle.bundleIdentifier`
 * (nil → null). Každé čtení zvlášť; výjimka → `null` + název výjimky. Původ instalace ([zjistiInstalaci]) má
 * vlastní `NEZJISTENO` a do `chybaCteni` nejde (zablokoval by i ladicí binárku).
 */
internal fun vstupyPojistky(): VstupyPojistky {
    val typ = runCatching { jeLadiciSestaveni() }
    val id = runCatching { NSBundle.mainBundle.bundleIdentifier }
    val chyba = (typ.exceptionOrNull() ?: id.exceptionOrNull())?.let { it::class.simpleName ?: "?" }
    // iOS nemá druhý proces (docs/45 kap. 3.8): vždy hlavní
    return VstupyPojistky(
        ladiciBinarka = typ.getOrNull(),
        idAplikace = id.getOrNull(),
        chybaCteni = chyba,
        druhProcesu = DruhProcesu.HLAVNI,
        instalace = zjistiInstalaci(),
    )
}

/** Typ binárky za běhu; jediné místo čtení `isDebugBinary` (hlídá tools/ci/kontrola-prostredi.sh). */
internal fun jeLadiciSestaveni(): Boolean = Platform.isDebugBinary
