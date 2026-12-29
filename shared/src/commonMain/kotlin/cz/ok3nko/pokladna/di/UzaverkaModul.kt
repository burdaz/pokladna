package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.uzaverka.DetailUzaverkyViewModel
import cz.ok3nko.pokladna.uzaverka.UzaverkaViewModel
import cz.ok3nko.pokladna.uzaverka.UzaverkySeznamViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** ViewModely Uzávěrky (docs/40); skládá se v `pokladnaModuly` vedle `appModule`. */
internal fun uzaverkaModul() = module {
    // `uzavri` běží v aplikačním scope (odchod z obrazovky ho nezruší)
    viewModel { UzaverkaViewModel(get(), get(named("aplikace")), getOrNull<Logger>()) }
    viewModel { UzaverkySeznamViewModel(get(), getOrNull<Logger>()) }
    viewModel { params -> DetailUzaverkyViewModel(params.get(), get(), getOrNull<Logger>()) }
}
