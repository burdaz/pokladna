package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import org.koin.dsl.module

// TODO PR 7: skutečná verze z CFBundleVersion; do té doby konstanta (iOS nemá v grafu trezor ani hodiny → relace
// je v Chyba(BezPlatformy), verze se nepoužije).
private const val VERZE_APLIKACE_IOS = 1

/**
 * Start procesu na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()). Pojistka
 * prostředí → logování → Koin (`provedStart`, docs/27); při blokaci jen minimální graf s chybovou obrazovkou.
 */
fun startPokladnaDi() {
    val platformaDb = PlatformaDb(ulozisteDb = { ulozisteDb() }, verzeAplikace = { VERZE_APLIKACE_IOS })
    provedStart(
        vstupy = vstupyPojistky(),
        initLogu = { ladici, typ -> inicializujLogovani(ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { stav, logovani ->
            module {
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
                includes(platformniModulPovoleno(stav, platformaDb, listOf(modulNastaveniCasu())))
            }
        },
    )
}
