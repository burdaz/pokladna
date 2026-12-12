package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.ui.domu.DomuViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

// Tajemství (hesla, klíče) nikdy do grafu přes parametersOf ani single.
internal val appModule = module {
    viewModelOf(::DomuViewModel)
}
