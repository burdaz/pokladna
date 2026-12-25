package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.export.DokonceniNaPozadiIos
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.SouboryExportuIos
import cz.ok3nko.pokladna.export.uklidBezpecne
import cz.ok3nko.pokladna.export.uklidZalohyPoOtevreni
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.obnova.DokonceniNaPozadi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.module

/** Soubory exportu, zálohy a obnovy na iOS (docs/53 kap. 4.1, 2.4): `SouboryExportu` a úloha na pozadí pro obnovu. */
internal fun modulSouboruIos(): Module = module {
    single<SouboryExportu> { SouboryExportuIos(logger = getOrNull<Logger>()) }
    single<DokonceniNaPozadi> { DokonceniNaPozadiIos }
}

/**
 * Úklid při startu (jako Android): kopie exportu a zástupné soubory saveru starší 24 h a zbytek dočasného snímku zálohy
 * po pádu (až po otevření DB). Mimo hlavní vlákno, chyba jde jen do logu.
 */
internal fun uklidSouboruNaPozadi(koin: Koin) {
    val aplikace = koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
    val logger = koin.getOrNull<Logger>()
    val soubory = koin.get<SouboryExportu>()
    aplikace.launch(Dispatchers.Default) { soubory.uklidBezpecne(logger) }
    val zdroj = koin.get<ZdrojJadra>()
    aplikace.launch(Dispatchers.Default) { uklidZalohyPoOtevreni(zdroj, logger) }
}
