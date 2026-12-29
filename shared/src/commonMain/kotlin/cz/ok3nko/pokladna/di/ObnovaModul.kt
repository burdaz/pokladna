package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.certifikat.KlicCertifikatuViewModel
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohy
import cz.ok3nko.pokladna.obnova.CertifikatPoObnoveViewModel
import cz.ok3nko.pokladna.obnova.DokonceniNaPozadi
import cz.ok3nko.pokladna.obnova.ObnovaPristup
import cz.ok3nko.pokladna.obnova.ObnovaPristupCore
import cz.ok3nko.pokladna.obnova.ObnovaPristupNepodporovana
import cz.ok3nko.pokladna.obnova.ObnovaViewModel
import cz.ok3nko.pokladna.obnova.SpravceObnovy
import cz.ok3nko.pokladna.obnova.ZaplaceneQrViewModel
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Obnova ze zálohy (docs/43, Z3c); skládá se v `pokladnaModuly`. [RelaceDb] a [PlatformaPozadi] dodává
 * `modulProstredi` (stejný graf Povoleno); `ObnovaZalohy` vzniká líně až při prvním použití.
 */
internal fun obnovaModul() = module {
    single<ObnovaPristup> {
        val prostredi = get<RelaceDb>().prostredi
        val platforma = get<PlatformaPozadi>()
        // zkouška (docs/45 kap. 3.7): obnova v ní není a její úklid při startu nesmí sahat na žádné soubory
        if (prostredi == null || get<OvereneProstredi>().jeZkusebni) {
            ObnovaPristupNepodporovana
        } else {
            val obnova = ObnovaZalohy.vytvor(
                uloziste = platforma.ulozisteDb(),
                prostredi = prostredi,
                hodiny = get<Hodiny>(),
                verzeAplikace = platforma.verzeAplikace(),
                logger = getOrNull<Logger>(),
            )
            ObnovaPristupCore(obnova)
        }
    }
    single {
        SpravceObnovy(
            obnova = get(),
            soubory = get(),
            relace = get<RelaceDb>(),
            scope = get(NAZEV_SCOPE_APLIKACE),
            logger = getOrNull<Logger>(),
            dokonceni = getOrNull<DokonceniNaPozadi>() ?: DokonceniNaPozadi.Zadne,
        )
    }
    viewModel { ObnovaViewModel(get(), get()) }
    viewModel { CertifikatPoObnoveViewModel(get(), get()) }
    viewModel { KlicCertifikatuViewModel(get()) }
    viewModel { ZaplaceneQrViewModel(get(), get(), getOrNull<Logger>()) }
}
