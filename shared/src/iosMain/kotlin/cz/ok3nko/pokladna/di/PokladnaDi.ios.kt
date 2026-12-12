package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.SestaveniInfo
import cz.ok3nko.pokladna.log.inicializujLogovani
import org.koin.dsl.module
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

/** Start DI na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()); nejdřív logování. */
@OptIn(ExperimentalNativeApi::class)
fun startPokladnaDi() {
    // Logování jako první (před Koinem), ať nic nejde do výchozího globálního Kermitu
    val logovani = inicializujLogovani()
    // Typ Kotlin binárky (debug/release framework), ne konfigurace Xcode; fail-closed
    val sestaveni = SestaveniInfo(jeLadici = runCatching { Platform.isDebugBinary }.getOrDefault(false))
    spustitPokladnaDi(
        module {
            single { sestaveni }
            single { logovani }
            single { logovani.logger }
        },
    )
}
