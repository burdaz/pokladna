package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.SouboryExportuAndroid
import cz.ok3nko.pokladna.export.uklidBezpecne
import cz.ok3nko.pokladna.export.uklidZalohyPoOtevreni
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.pozadi.NotifikaceEvidence
import cz.ok3nko.pokladna.pozadi.PlanovacWorkManager
import cz.ok3nko.pokladna.pozadi.StavPoprediAndroid
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * Start procesu na Androidu – volá PokladnaApplication.onCreate. Pojistka prostředí → logování → Koin
 * (`provedStart`, docs/27); při blokaci vznikne jen minimální graf s chybovou obrazovkou.
 *
 * [dodatecneModuly] (debug-only náhrady z `androidApp`, docs/32 kap. 8a.2) se přidají **jen při `Povoleno`**,
 * nikdy do grafu `Zablokovano`. Při `Povoleno` se po startu grafu spustí plánování v popředí.
 */
fun startPokladnaDi(app: Application, dodatecneModuly: List<Module> = emptyList()) {
    val stav = provedStart(
        vstupy = vstupyPojistky(app),
        initLogu = { ladici, typ -> inicializujLogovani(app, ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { stav, logovani ->
            module {
                single<Context> { app }
                single<SouboryExportu> { SouboryExportuAndroid.pro(app, logovani?.logger) }
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
                // platforma (observer popředí) vzniká jen při Povoleno
                if (stav is StavStartu.Povoleno) {
                    val moduly = listOf(modulNastaveniCasu()) + dodatecneModuly
                    includes(platformniModulPovoleno(stav, platformaPozadi(app, logovani?.logger), moduly))
                }
            }
        },
    )
    if (stav is StavStartu.Povoleno) {
        val koin = KoinPlatform.getKoin()
        spustPlanovani(koin)
        uklidExportuNaPozadi(koin)
    }
}

/** Úklid kopií exportu starších 24 h při startu (vedle `logovani.uklidExporty`); mimo hlavní vlákno, chyba do logu. */
private fun uklidExportuNaPozadi(koin: Koin) {
    val aplikace = koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
    val soubory = koin.get<SouboryExportu>()
    val logger = koin.getOrNull<Logger>()
    aplikace.launch(Dispatchers.IO) { soubory.uklidBezpecne(logger) }
    // zbytek dočasného snímku zálohy po pádu: až po otevření DB, pod zámkem zálohy v jádru
    val zdroj = koin.get<ZdrojJadra>()
    aplikace.launch(Dispatchers.IO) { uklidZalohyPoOtevreni(zdroj, logger) }
}

/** Platformní vstupy; lambdy se volají až při otevření DB (bez I/O při startu). */
internal fun platformaPozadi(app: Application, logger: Logger? = null): PlatformaPozadi {
    val hodiny = systemoveHodiny()
    return PlatformaPozadi(
        ulozisteDb = { ulozisteDb(app) },
        trezor = { zarizeniTrezor(app) },
        hodiny = hodiny,
        stavPopredi = StavPoprediAndroid(app),
        pozadi = PlanovacWorkManager(
            context = app,
            mono = { hodiny.monotonicMs() },
            tedS = { hodiny.ted() },
            logger = logger,
            notifikace = NotifikaceEvidence(app, logger),
        ),
        verzeAplikace = { verzeAplikace(app) },
        produkcePovolena = true,
    )
}

/** `versionCode` z PackageInfo (minSdk 31 → `longVersionCode`). Hází jen při chybě systému; volá se v `try` relace. */
private fun verzeAplikace(app: Application): Int =
    app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toInt()
