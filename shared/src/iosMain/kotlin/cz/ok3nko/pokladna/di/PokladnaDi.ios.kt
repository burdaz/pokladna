package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.SestaveniInfo
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.log.jeLadiciSestaveni
import org.koin.dsl.module

/** Start DI na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()); nejdřív logování. */
fun startPokladnaDi() {
    // Typ Kotlin binárky (debug/release framework), ne konfigurace Xcode; fail-closed
    val jeLadici = jeLadiciSestaveni()
    // Logování jako první (před Koinem), ať nic nejde do výchozího globálního Kermitu
    val logovani = inicializujLogovani(ladiciBuild = jeLadici)
    val sestaveni = SestaveniInfo(jeLadici = jeLadici)
    spustitPokladnaDi(
        module {
            single { sestaveni }
            single { logovani }
            single { logovani.logger }
        },
    )
}
