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
internal fun vstupyPojistky(): VstupyPojistky = vstupy(DruhProcesu.HLAVNI)

/**
 * Vstupy pro zkušební graf vedle ostrého (docs/56 kap. 3.5): totéž čtení, takže vydaná aplikace musí mít i pro zkoušku
 * povolenou instalaci (P9–P12).
 */
internal fun vstupyPojistkyZkousky(): VstupyPojistky = vstupy(DruhProcesu.ZKOUSKA)

private fun vstupy(druhGrafu: DruhProcesu): VstupyPojistky {
    val typ = runCatching { jeLadiciSestaveni() }
    val id = runCatching { NSBundle.mainBundle.bundleIdentifier }
    val chyba = (typ.exceptionOrNull() ?: id.exceptionOrNull())?.let { it::class.simpleName ?: "?" }
    return VstupyPojistky(
        ladiciBinarka = typ.getOrNull(),
        idAplikace = id.getOrNull(),
        chybaCteni = chyba,
        druhProcesu = druhGrafu,
        instalace = zjistiInstalaci(),
        // iOS nemá druhý proces: zkouška je izolovaný graf
        zkouskaVGrafu = true,
    )
}

/** Typ binárky za běhu; jediné místo čtení `isDebugBinary` (hlídá tools/ci/kontrola-prostredi.sh). */
internal fun jeLadiciSestaveni(): Boolean = Platform.isDebugBinary
