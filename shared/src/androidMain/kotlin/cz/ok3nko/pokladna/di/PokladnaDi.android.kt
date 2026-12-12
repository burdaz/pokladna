package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import cz.ok3nko.pokladna.SestaveniInfo
import cz.ok3nko.pokladna.log.inicializujLogovani
import org.koin.dsl.module

/** Start DI na Androidu – volá PokladnaApplication.onCreate. Logování se inicializuje jako první (před Koinem). */
fun startPokladnaDi(app: Application) {
    val logovani = inicializujLogovani(app)
    val sestaveni = SestaveniInfo(jeLadici = jeLadiciSestaveni(app))
    spustitPokladnaDi(
        module {
            single<Context> { app }
            single { sestaveni }
            single { logovani }
            single { logovani.logger }
        },
    )
}

/** Fail-closed: při jakékoli nejistotě release. */
private fun jeLadiciSestaveni(app: Application): Boolean =
    runCatching { (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 }
        .getOrDefault(false)
