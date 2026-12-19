package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.log.ADRESAR_LOGU
import cz.ok3nko.pokladna.log.ADRESAR_LOGU_ZKOUSKY
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.pozadi.NotifikaceEvidence
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.PlanovacWorkManager
import cz.ok3nko.pokladna.pozadi.StavPoprediAndroid
import cz.ok3nko.pokladna.pozadi.StavPoprediZkousky
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import cz.ok3nko.pokladna.prostredi.vyzadujHlavniProces
import cz.ok3nko.pokladna.zkouska.ZkusebniProces
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * Start procesu na Androidu – volá PokladnaApplication.onCreate. Pojistka prostředí → logování → Koin
 * (`provedStart`, docs/27); při blokaci vznikne jen minimální graf s chybovou obrazovkou.
 *
 * [dodatecneModuly] (debug-only náhrady z `androidApp`, docs/32 kap. 8a.2) se přidají **jen při `Povoleno`**,
 * nikdy do grafu `Zablokovano`. Při `Povoleno` se po startu grafu spustí plánování v popředí.
 *
 * Vrací stav startu, nebo `null` v procesu, který není ani hlavní, ani zkušební (nic se nespustí; docs/45 kap. 3.1).
 * Ve zkušebním procesu se ručně inicializují knihovny, které se samy inicializují jen v hlavním.
 */
fun startPokladnaDi(app: Application, dodatecneModuly: List<Module> = emptyList()): StavStartu? {
    val vstupy = vstupyPojistky(app)
    if (vstupy.druhProcesu == DruhProcesu.JINY) return null
    if (vstupy.druhProcesu == DruhProcesu.ZKOUSKA) ZkusebniProces.inicializujKnihovny(app)
    val stav = provedStart(
        vstupy = vstupy,
        initLogu = { ladici, typ ->
            val adresar = if (vstupy.druhProcesu == DruhProcesu.ZKOUSKA) ADRESAR_LOGU_ZKOUSKY else ADRESAR_LOGU
            inicializujLogovani(app, ladiciBuild = ladici, typBinarky = typ, adresarLogu = adresar)
        },
        platformniModul = { stav, logovani ->
            module {
                single<Context> { app }
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
                // platforma (observer popředí) vzniká jen při Povoleno
                if (stav is StavStartu.Povoleno) {
                    val moduly = listOf(modulNastaveniCasu()) + dodatecneModuly
                    includes(
                        platformniModulPovoleno(
                            stav,
                            platformaPozadi(app, stav.overene.provoz, logovani?.logger),
                            moduly,
                        ),
                    )
                }
            }
        },
    )
    if (stav is StavStartu.Povoleno) spustPlanovani(KoinPlatform.getKoin())
    return stav
}

/**
 * Platformní vstupy podle [provoz] (docs/45 kap. 3.2); lambdy se volají až při otevření DB (bez I/O při startu).
 * Zkouška: vlastní adresář DB, `NepodporovanyTrezor`, plánovač bez práce, stav popředí z Activity.
 */
internal fun platformaPozadi(app: Application, provoz: Provoz, logger: Logger? = null): PlatformaPozadi {
    val hodiny = systemoveHodiny()
    val volba = volbaPlatformy(provoz)
    return PlatformaPozadi(
        ulozisteDb = {
            when (volba.adresarDb) {
                AdresarDb.POKLADNA -> ulozisteDb(app)

                AdresarDb.ZKOUSKA -> {
                    ZkusebniProces.stavDb.oznacOtevreni()
                    ulozisteDbZkousky(app)
                }
            }
        },
        trezor = {
            when (volba.trezor) {
                VolbaTrezoru.ZARIZENI_V_HLAVNIM_PROCESU -> {
                    // trezor smí otevřít jen hlavní proces (docs/45 kap. 3.1)
                    vyzadujHlavniProces(app)
                    zarizeniTrezor(app)
                }

                VolbaTrezoru.NEPODPOROVANY -> NepodporovanyTrezor
            }
        },
        hodiny = hodiny,
        stavPopredi = when (volba.popredi) {
            VolbaPopredi.PROCESS_LIFECYCLE -> StavPoprediAndroid(app)
            VolbaPopredi.ACTIVITY -> StavPoprediZkousky
        },
        pozadi = when (volba.planovac) {
            VolbaPlanovace.WORK_MANAGER -> PlanovacWorkManager(
                context = app,
                mono = { hodiny.monotonicMs() },
                tedS = { hodiny.ted() },
                logger = logger,
                notifikace = NotifikaceEvidence(app, logger),
            )

            VolbaPlanovace.LOG -> PlanovacPozadiLog(logger)
        },
        verzeAplikace = { verzeAplikace(app) },
        produkcePovolena = volba.produkcePovolena,
    )
}

/** `versionCode` z PackageInfo (minSdk 31 → `longVersionCode`). Hází jen při chybě systému; volá se v `try` relace. */
private fun verzeAplikace(app: Application): Int =
    app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toInt()
