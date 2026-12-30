package cz.ok3nko.pokladna.di

import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.export.BeziciExporty
import cz.ok3nko.pokladna.export.ExportViewModel
import cz.ok3nko.pokladna.export.NabidkaZalohyViewModel
import cz.ok3nko.pokladna.export.OperaceExportu
import cz.ok3nko.pokladna.export.OperaceExportuCore
import cz.ok3nko.pokladna.export.PripominkaExportuViewModel
import cz.ok3nko.pokladna.mazani.BeziciMazani
import cz.ok3nko.pokladna.mazani.MazaniViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Export dat (docs/40 kap. 6.2); skládá se v `pokladnaModuly`. `SouboryExportu` dodává platformní modul (Android;
 * iOS stub). Parametry ViewModelu: rok (0 = bez roku); `SavedStateHandle` doplní Koin z extras.
 */
internal fun exportModul() = module {
    single<OperaceExportu> { OperaceExportuCore(get(), getOrNull<Logger>()) }
    // běžící zápisy a ověření (jedna operace téhož příkazu na proces; přežije zánik obrazovky)
    single { BeziciExporty() }
    // běžící roční mazání (docs/48): jedno na proces, přežije zánik obrazovky
    single { BeziciMazani() }
    viewModel { params ->
        MazaniViewModel(
            rok = params.get<Int>(),
            zdroj = get(),
            operace = get(),
            soubory = get(),
            aplikace = get(named("aplikace")),
            handle = params.get<SavedStateHandle>(),
            bezici = get(),
            beziciMazani = get(),
            logger = getOrNull<Logger>(),
        )
    }
    viewModel { PripominkaExportuViewModel(get(), get(), getOrNull<Logger>()) }
    viewModel { params ->
        NabidkaZalohyViewModel(
            nova = params.get<Boolean>(),
            zdroj = get(),
            operace = get(),
            soubory = get(),
            aplikace = get(named("aplikace")),
            handle = params.get<SavedStateHandle>(),
            logger = getOrNull<Logger>(),
            bezici = get(),
        )
    }
    viewModel { params ->
        ExportViewModel(
            rokVstup = params.get<Int>().takeIf { it > 0 },
            zdroj = get(),
            operace = get(),
            soubory = get(),
            aplikace = get(named("aplikace")),
            handle = params.get<SavedStateHandle>(),
            logger = getOrNull<Logger>(),
            bezici = get(),
        )
    }
}
