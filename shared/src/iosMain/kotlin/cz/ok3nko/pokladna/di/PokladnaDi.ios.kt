package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.log.logovaniProcesu
import cz.ok3nko.pokladna.oznameni.PoPovoleniOznameni
import cz.ok3nko.pokladna.platnost.TAG_PLATNOST
import cz.ok3nko.pokladna.platnost.UNCentrumOznameniBuildu
import cz.ok3nko.pokladna.platnost.naplanujOznameniBuildu
import cz.ok3nko.pokladna.platnost.zjistiPlatnostBuildu
import cz.ok3nko.pokladna.pozadi.spustPraciNaPozadiIos
import cz.ok3nko.pokladna.pozadi.zaregistrujUlohyPozadi
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.PlatnostBuildu
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.TAG_PROSTREDI
import cz.ok3nko.pokladna.prostredi.ZdrojPlatnostiBuildu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import cz.ok3nko.pokladna.prostredi.vstupyPojistkyZkousky
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.zkouska.ZkusebniBeh
import cz.ok3nko.pokladna.zkouska.loggerZkousky
import cz.ok3nko.pokladna.zkouska.sledujZnackuIos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * Start procesu na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()). Pojistka
 * prostředí → logování → Koin (`provedStart`, docs/27); při blokaci jen minimální graf s chybovou obrazovkou.
 * PRODUKCE běží jen v instalaci z TestFlightu nebo App Storu (docs/54 kap. 4.3).
 */
fun startPokladnaDi() {
    // BGTaskScheduler: registrace úloh musí skončit do konce didFinishLaunching, vždy a jednou (docs/52 kap. 4.4)
    zaregistrujUlohyPozadi()
    val vstupy = vstupyPojistky()
    // TestFlight a klíč sestavení se zjišťují jednou (docs/54 kap. 5.4); mimo TestFlight `null`
    val platnost = zjistiPlatnostBuildu(vstupy.instalace)
    val stav = provedStart(
        vstupy = vstupy,
        initLogu = { ladici, typ -> inicializujLogovani(ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { stav, logovani ->
            module {
                includes(zakladniModulIos(logovani))
                single<ZdrojPlatnostiBuildu> { ZdrojPlatnostiBuildu { platnost } }
                single { PoPovoleniOznameni { planujOznameniBuildu(KoinPlatform.getKoin(), platnost) } }
                if (stav is StavStartu.Povoleno) {
                    val zkouska = if (ZKOUSKA_POVOLENA_IOS) ::zkusebniBeh else null
                    includes(
                        platformniModulPovoleno(
                            stav,
                            platformaPozadi(stav.overene.povoleneDb(), zkouska),
                            listOf(modulNastaveniCasu(), modulTiskuIos()),
                        ),
                    )
                }
            }
        },
    )
    if (stav is StavStartu.Povoleno) {
        val koin = KoinPlatform.getKoin()
        sledujZnackuIos(koin.get(), koin.getOrNull())
        spustPlanovani(koin)
        spustPraciNaPozadiIos(koin)
        // PDF účtenek starší 24 h (docs/34 kap. 8); mimo hlavní vlákno, `uklid` je best-effort
        val uctenky = koin.get<PdfUctenky>()
        koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).launch(Dispatchers.Default) { uctenky.uklid() }
        uklidSouboruNaPozadi(koin)
        planujOznameniBuildu(koin, platnost)
    }
}

/**
 * Zkušební graf vedle ostrého (docs/56 kap. 3): vlastní pojistka prostředí, základ stejný jako u ostrého grafu,
 * logování procesu s označenými řádky. Nevolá `inicializujLogovani` ani `zaznamenejProstredi` (patří ostrému grafu).
 */
private fun zkusebniBeh(sdilene: SdileneSluzbyIos): ZkusebniBeh? {
    val logovani = logovaniProcesu()
    return ZkusebniBeh.vytvor(
        stav = OvereneProstredi.vyhodnot(vstupyPojistkyZkousky()),
        platforma = platformaPozadiZkousky(sdilene),
        zaklad = zakladniModulIos(logovani, logovani?.let(::loggerZkousky)),
        dodatecne = listOf(modulNastaveniCasu(), modulTiskuIos()),
        ostreUloziste = ulozisteDb(),
    )
}

/** Log a plán oznámení o konci platnosti buildu (start, povolení oznámení), mimo hlavní vlákno; chyba jen do logu. */
private fun planujOznameniBuildu(koin: Koin, platnost: PlatnostBuildu?) {
    val logger = koin.getOrNull<Logger>()
    logger?.i(tag = TAG_PROSTREDI) {
        "platnost buildu: testflight=${platnost != null} konec=${platnost?.konecS ?: "zadna"}"
    }
    koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).launch(Dispatchers.Default) {
        try {
            naplanujOznameniBuildu(platnost, epochSecondsNow(), UNCentrumOznameniBuildu(logger))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_PLATNOST) { "oznameni buildu: ${e::class.simpleName}" }
        }
    }
}
