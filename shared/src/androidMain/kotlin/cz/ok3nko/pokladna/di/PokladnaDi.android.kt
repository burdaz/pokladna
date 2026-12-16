package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Start procesu na Androidu – volá PokladnaApplication.onCreate. Pojistka prostředí → logování → Koin
 * (`provedStart`, docs/27); při blokaci vznikne jen minimální graf s chybovou obrazovkou.
 *
 * [dodatecneModuly] (vývojové náhrady platformních služeb z `androidApp`, docs/32 kap. 8a.2) se přidají
 * **jen při `Povoleno`**, nikdy do grafu `Zablokovano`.
 */
fun startPokladnaDi(app: Application, dodatecneModuly: List<Module> = emptyList()) {
    val platformaDb = PlatformaDb(ulozisteDb = { ulozisteDb(app) }, verzeAplikace = { verzeAplikace(app) })
    provedStart(
        vstupy = vstupyPojistky(app),
        initLogu = { ladici, typ -> inicializujLogovani(app, ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { stav, logovani ->
            module {
                single<Context> { app }
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
                includes(platformniModulPovoleno(stav, platformaDb, listOf(modulNastaveniCasu()) + dodatecneModuly))
            }
        },
    )
}

/** `versionCode` z PackageInfo (minSdk 31 → `longVersionCode`). Hází jen při chybě systému; volá se v `try` relace. */
private fun verzeAplikace(app: Application): Int =
    app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toInt()
