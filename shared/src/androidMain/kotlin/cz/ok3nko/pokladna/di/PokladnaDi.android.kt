package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import cz.ok3nko.pokladna.SestaveniInfo
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.log.jeLadiciSestaveni
import org.koin.dsl.module

/** Start DI na Androidu – volá PokladnaApplication.onCreate. Logování se inicializuje jako první (před Koinem). */
fun startPokladnaDi(app: Application) {
    val jeLadici = jeLadiciSestaveni(app)
    val logovani = inicializujLogovani(app, ladiciBuild = jeLadici)
    val sestaveni = SestaveniInfo(jeLadici = jeLadici)
    spustitPokladnaDi(
        module {
            single<Context> { app }
            single { sestaveni }
            single { logovani }
            single { logovani.logger }
        },
    )
}
