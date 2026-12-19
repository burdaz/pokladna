package cz.ok3nko.pokladna.di

import org.koin.core.context.startKoin
import org.koin.core.logger.EmptyLogger
import org.koin.core.module.Module

/**
 * Společné moduly aplikace – jen pro graf `Povoleno` (skládá je `modulyGrafu` v `prostredi/Start.kt`,
 * docs/27); ověřené prostředí, SestaveniInfo a platformní modul přidává start.
 */
internal val pokladnaModuly: List<Module> = listOf(appModule, uzaverkaModul, exportModul, obnovaModul)

/**
 * Společné jádro startu Koinu – jednou za proces (Android Application.onCreate, iOS App.init), volá ho
 * jen `provedStart`. Logger vypnutý (EmptyLogger), žádná telemetrie.
 */
internal fun spustitPokladnaDi(moduly: List<Module>) {
    startKoin {
        logger(EmptyLogger())
        modules(moduly)
    }
}
