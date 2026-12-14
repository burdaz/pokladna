package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import org.koin.dsl.module

/**
 * Start procesu na Androidu – volá PokladnaApplication.onCreate. Pojistka prostředí → logování → Koin
 * (`provedStart`, docs/27); při blokaci vznikne jen minimální graf s chybovou obrazovkou.
 */
fun startPokladnaDi(app: Application) {
    provedStart(
        vstupy = vstupyPojistky(app),
        initLogu = { ladici, typ -> inicializujLogovani(app, ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { _, logovani ->
            module {
                single<Context> { app }
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
            }
        },
    )
}
