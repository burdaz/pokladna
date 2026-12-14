package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import org.koin.dsl.module

/**
 * Start procesu na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()). Pojistka
 * prostředí → logování → Koin (`provedStart`, docs/27); při blokaci jen minimální graf s chybovou obrazovkou.
 */
fun startPokladnaDi() {
    provedStart(
        vstupy = vstupyPojistky(),
        initLogu = { ladici, typ -> inicializujLogovani(ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { _, logovani ->
            module {
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
            }
        },
    )
}
