package cz.ok3nko.pokladna.di

import org.koin.core.context.startKoin
import org.koin.core.logger.EmptyLogger
import org.koin.core.module.Module

/** Společné moduly aplikace; platformní modul (Context, SestaveniInfo) přidává startPokladnaDi. */
internal val pokladnaModuly: List<Module> = listOf(appModule)

/**
 * Společné jádro startu Koinu – jednou za proces (Android Application.onCreate, iOS App.init).
 * Logger vypnutý (EmptyLogger), žádná telemetrie.
 */
internal fun spustitPokladnaDi(platformniModul: Module) {
    startKoin {
        logger(EmptyLogger())
        modules(pokladnaModuly + platformniModul)
    }
}
