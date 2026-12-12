package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import cz.ok3nko.pokladna.SestaveniInfo
import org.koin.dsl.module

/** Start DI na Androidu – volá PokladnaApplication.onCreate. */
fun startPokladnaDi(app: Application) {
    val sestaveni = SestaveniInfo(jeLadici = jeLadiciSestaveni(app))
    spustitPokladnaDi(
        module {
            single<Context> { app }
            single { sestaveni }
        },
    )
}

/** Fail-closed: při jakékoli nejistotě release. */
private fun jeLadiciSestaveni(app: Application): Boolean =
    runCatching { (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 }
        .getOrDefault(false)
